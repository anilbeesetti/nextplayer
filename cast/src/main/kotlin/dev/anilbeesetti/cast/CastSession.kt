package dev.anilbeesetti.cast

import com.google.protobuf.CodedInputStream
import com.google.protobuf.CodedOutputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import kotlin.math.roundToInt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * A single connection to a Google Cast Default Media Receiver.
 *
 * Call [open], then [load], then repeatedly call [readStatus] on one I/O thread.
 * Playback commands and [disconnect] can run concurrently with status reads. The
 * owner must always close the session, including after an open or load failure.
 */
class CastSession(private val address: InetAddress, private val port: Int = 8009) : Closeable {
    private val rawSocket = Socket()
    private val requestId = AtomicInteger()
    private lateinit var input: DataInputStream
    private lateinit var output: DataOutputStream
    private var transportId = PLATFORM

    @Volatile
    private var mediaSessionId: Int? = null
    private var mediaFinished = false
    private lateinit var loadedMedia: CastMedia
    private var loadedRecoveryTarget: CastRecoveryTarget? = null
    private val statusReadLock = Any()
    private var closing = false
    private val pendingReplay = AtomicReference<ReplayRequest?>()
    private val pendingTrackEdit = AtomicReference<TrackEdit?>()

    @Volatile
    private var receiverSessionId: String? = null
    private val senderId = "sender-${SecureRandom().nextInt().toUInt()}"

    @Volatile
    var receiverVolume: CastReceiverVolume? = null
        private set
    private var pendingVolume: PendingVolume? = null

    private val heartbeat = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(
            task,
            "Cast heartbeat",
        ).apply { isDaemon = true }
    }

    /** Connects and authenticates the receiver, returning the sender's routed local address. */
    fun open(): InetAddress = open(recovery = null)

    /** Opens the previous receiver if it is idle or still has our media. */
    fun openForRecovery(target: CastRecoveryTarget): InetAddress = open(recovery = target)

    /** Returns the ownership information needed after a transport failure. */
    fun recoveryTarget(): CastRecoveryTarget? = loadedRecoveryTarget.takeUnless { mediaFinished }

    private fun open(recovery: CastRecoveryTarget?): InetAddress {
        rawSocket.connect(
            InetSocketAddress(
                address,
                port,
            ),
            TIMEOUT_MS,
        )
        rawSocket.soTimeout = TIMEOUT_MS
        val tls = SSLContext.getInstance("TLS").apply {
            init(
                null,
                arrayOf(DeferredCastTrust),
                null,
            )
        }.socketFactory.createSocket(
            rawSocket,
            address.hostAddress,
            port,
            true,
        ) as SSLSocket
        tls.startHandshake()
        input = DataInputStream(tls.inputStream.buffered())
        output = DataOutputStream(tls.outputStream.buffered())
        authenticate(tls.session.peerCertificates.first() as X509Certificate)
        send(
            CONNECTION,
            PLATFORM,
            message("CONNECT"),
        )
        val previous = recovery?.let(::findRecoveryReceiver)
        val app = previous ?: launchDefaultReceiver()
        val sessionId =
            app.string("sessionId") ?: throw IOException("Missing Cast receiver session ID")
        transportId = app.string("transportId") ?: throw IOException("Missing Cast transport ID")
        send(
            CONNECTION,
            transportId,
            message("CONNECT"),
        )
        if (recovery != null) {
            val status = request(MEDIA, transportId, message("GET_STATUS"))
            if (!status.canRecoverMedia(recovery.mediaUrl)) {
                throw IOException("The TV is playing different media")
            }
        }
        receiverSessionId = sessionId
        return rawSocket.localAddress
    }

    private fun findRecoveryReceiver(target: CastRecoveryTarget): JsonObject? {
        val status = request(RECEIVER, PLATFORM, message("GET_STATUS")).obj("status")
            ?: throw IOException("Missing Cast receiver status")
        updateReceiverVolume(status)
        return status.recoveryReceiver(target.receiverSessionId)
    }

    private fun JsonObject.recoveryReceiver(sessionId: String): JsonObject? {
        if (hasNoReceiverApps()) return null
        val apps = array("applications") ?: throw IOException("Invalid Cast receiver applications")
        return apps.filterIsInstance<JsonObject>().singleOrNull {
            it.string("appId") == DEFAULT_RECEIVER && it.string("sessionId") == sessionId
        } ?: throw IOException("The TV is running a different receiver session")
    }

    private fun launchDefaultReceiver(): JsonObject {
        val launch = request(
            RECEIVER,
            PLATFORM,
            message("LAUNCH") {
                put(
                    "appId",
                    DEFAULT_RECEIVER,
                )
            },
        )
        val status = launch.obj("status")
        updateReceiverVolume(status)
        return status?.array("applications")
            ?.filterIsInstance<JsonObject>()?.firstOrNull { it.string("appId") == DEFAULT_RECEIVER }
            ?: throw IOException("The Default Media Receiver did not start")
    }

    /** Loads the initial media item. The receiver acknowledges it before this method returns. */
    fun load(media: CastMedia, positionMs: Long = 0, autoplay: Boolean = true): CastMediaStatus {
        val sessionId = receiverSessionId
        check(sessionId != null && mediaSessionId == null) {
            "Open the session before loading its initial media"
        }
        val result = request(
            MEDIA,
            transportId,
            loadMessage(media, positionMs, autoplay),
        )
        val status =
            result.firstMediaStatus() ?: throw IOException("The receiver could not play this media")
        loadedMedia = media
        mediaSessionId =
            status.mediaStatusId() ?: throw IOException("Missing Cast media session ID")
        loadedRecoveryTarget = CastRecoveryTarget(sessionId, media.url)
        heartbeat.scheduleWithFixedDelay(
            {
                try {
                    send(
                        HEARTBEAT,
                        PLATFORM,
                        message("PING"),
                    )
                    command("GET_STATUS")
                } catch (_: Exception) {
                    close()
                }
            },
            5,
            5,
            TimeUnit.SECONDS,
        )
        return observeMediaStatus(status, loadedMedia)
    }

    /** Reloads the current media at the requested position. Observe its acknowledgement through [readStatus]. */
    fun replay(positionMs: Long = 0) = replaceMedia(loadedMedia, positionMs, autoplay = true)

    /** Starts a LOAD on the same connection. The reader owns acknowledgement and session changes. */
    @Synchronized
    fun replaceMedia(
        media: CastMedia,
        positionMs: Long,
        autoplay: Boolean,
        onRejected: (() -> Unit)? = null,
    ) {
        check(!closing) { "The Cast session is closing" }
        checkNotNull(mediaSessionId) { "Load media before replaying it" }
        val replay = ReplayRequest(
            requestId.incrementAndGet(),
            System.nanoTime() + RESPONSE_TIMEOUT_MS * 1_000_000L,
            media,
            onRejected,
        )
        if (!pendingReplay.compareAndSet(null, replay)) return
        try {
            val load = loadMessage(media, positionMs, autoplay)
            send(MEDIA, transportId, JsonObject(load + ("requestId" to JsonPrimitive(replay.id))))
        } catch (error: Exception) {
            pendingReplay.compareAndSet(replay, null)
            throw error
        }
    }

    fun play() = command("PLAY")

    fun pause() = command("PAUSE")

    fun seekTo(positionMs: Long) = command(
        "SEEK",
        positionMs,
    )

    fun stop() = command("STOP")

    /** A receiver rejection leaves the active tracks and playback session intact. */
    fun setActiveTracks(ids: Set<Long>, onRejected: () -> Unit = {}) {
        val edit = TrackEdit(requestId.incrementAndGet(), onRejected)
        pendingTrackEdit.set(edit)
        try {
            send(
                MEDIA,
                transportId,
                message("EDIT_TRACKS_INFO") {
                    put("requestId", edit.id)
                    put("mediaSessionId", checkNotNull(mediaSessionId))
                    put("activeTrackIds", JsonArray(ids.map(::JsonPrimitive)))
                },
            )
        } catch (error: Exception) {
            pendingTrackEdit.compareAndSet(edit, null)
            throw error
        }
    }

    @Synchronized
    fun adjustReceiverVolume(delta: Int) {
        val current = receiverVolume ?: return
        // A quick second press should build on the requested level before the receiver replies.
        val level = pendingVolume?.takeIf { System.nanoTime() < it.deadline }?.level
            ?: current.level
        setReceiverVolume(level + delta)
    }

    @Synchronized
    fun setReceiverVolume(level: Int) {
        if (closing || receiverSessionId == null || receiverVolume == null) return
        val target = level.coerceIn(0, 100)
        val id = sendReceiverVolume { put("level", target / 100.0) }
        pendingVolume = PendingVolume(id, target, System.nanoTime() + TIMEOUT_MS * 1_000_000L)
    }

    @Synchronized
    fun setReceiverMuted(muted: Boolean) {
        if (closing || receiverSessionId == null || receiverVolume == null) return
        sendReceiverVolume { put("muted", muted) }
    }

    private fun sendReceiverVolume(volume: JsonObjectBuilder.() -> Unit): Int {
        val id = requestId.incrementAndGet()
        send(
            RECEIVER,
            PLATFORM,
            message("SET_VOLUME") {
                put("requestId", id)
                put("volume", buildJsonObject(volume))
            },
        )
        return id
    }

    private fun updateReceiverVolume(status: JsonObject?) {
        val volume = status?.obj("volume") ?: return
        val level = (volume["level"] as? JsonPrimitive)?.doubleOrNull
        receiverVolume = if (volume.string("controlType") != "fixed" &&
            level != null && level.isFinite()
        ) {
            CastReceiverVolume(
                (level.coerceIn(0.0, 1.0) * 100).roundToInt(),
                (volume["muted"] as? JsonPrimitive)?.booleanOrNull ?: false,
            )
        } else {
            null
        }
    }

    /** Blocks until there is a status for the current media session or the connection fails. */
    fun readStatus(onVolumeChanged: (CastReceiverVolume?) -> Unit = {}): CastMediaStatus =
        synchronized(statusReadLock) {
            val replay = pendingReplay.get()
            try {
                readStatusLocked(onVolumeChanged)
            } catch (error: IOException) {
                (replay ?: pendingReplay.get())?.completed = true
                throw error
            }
        }

    private fun readStatusLocked(
        onVolumeChanged: (CastReceiverVolume?) -> Unit = {
        },
    ): CastMediaStatus {
        checkNotNull(mediaSessionId) { "Load media before reading its status" }
        while (true) {
            val (namespace, json) = readPlaybackStatusFrame()
            if (namespace == MEDIA) {
                val edit = pendingTrackEdit.get()
                if (edit != null && json.int("requestId") == edit.id &&
                    pendingTrackEdit.compareAndSet(edit, null) &&
                    json.string("type") != "MEDIA_STATUS"
                ) {
                    edit.onRejected()
                }
            }
            if (namespace == RECEIVER) {
                val status = if (json.string("type") == "RECEIVER_STATUS") {
                    val receiverStatus = json.obj("status")
                    val apps = receiverStatus?.array("applications")
                    if (apps?.filterIsInstance<JsonObject>()?.any {
                            it.string("sessionId") == receiverSessionId
                        } != true
                    ) {
                        receiverSessionId = null
                        if (mediaFinished && pendingReplay.get() == null) {
                            throw CastReceiverFinishedException()
                        }
                        if (receiverStatus?.hasNoReceiverApps() == true) {
                            throw CastReceiverIdleException()
                        }
                        throw IOException("Cast receiver stopped")
                    }
                    receiverStatus
                } else {
                    null
                }
                val previousVolume = receiverVolume
                synchronized(this) {
                    updateReceiverVolume(status)
                    if (pendingVolume?.id == json.int("requestId")) pendingVolume = null
                }
                if (previousVolume != receiverVolume) onVolumeChanged(receiverVolume)
            }
            val replay = pendingReplay.get()
            if (replay != null) {
                if (namespace == MEDIA && json.int("requestId") == replay.id) {
                    val status = json.firstMediaStatus()
                    if (status == null && replay.onRejected != null &&
                        replay.ownedMediaId == null && !replay.competingMedia
                    ) {
                        // The receiver rejected the replacement before taking ownership of a new item.
                        pendingReplay.compareAndSet(replay, null)
                        replay.rejected = true
                        replay.completed = true
                        replay.onRejected.invoke()
                        continue
                    }
                    try {
                        if (status ==
                            null
                        ) {
                            throw IOException("The receiver could not replay this media")
                        }
                        val id = status.mediaStatusId()
                            ?: throw IOException("Missing Cast media session ID")
                        replay.ownedMediaId = id
                        replay.competingMedia = false
                        mediaSessionId = id
                        loadedMedia = replay.media
                        loadedRecoveryTarget = receiverSessionId?.let {
                            CastRecoveryTarget(it, replay.media.url)
                        }
                        pendingReplay.compareAndSet(replay, null)
                        return observeMediaStatus(status, replay.media)
                    } finally {
                        replay.completed = true
                    }
                }
                if (namespace == MEDIA && json.string("type") == "MEDIA_STATUS") {
                    json.firstMediaStatus()?.let { status ->
                        val id = status.mediaStatusId()
                        if (id != null && id != mediaSessionId) {
                            val contentId = status.statusMedia()?.string("contentId")
                            if (contentId == replay.media.url) {
                                replay.ownedMediaId = id
                                replay.competingMedia = false
                            } else if (contentId != null || id != replay.ownedMediaId) {
                                replay.competingMedia = true
                            }
                        }
                    }
                }
                if (System.nanoTime() >= replay.deadline) {
                    throw IOException("The Cast receiver did not acknowledge replay")
                }
                continue
            }
            if (namespace == MEDIA && json.string("type") == "MEDIA_STATUS") {
                val statuses = json.array("status") ?: continue
                val status = statuses.filterIsInstance<JsonObject>()
                    .firstOrNull { it.mediaStatusId() == mediaSessionId }
                if (status != null && status.string("idleReason") != "INTERRUPTED") {
                    return observeMediaStatus(status)
                }
                // Some receivers clear status after natural completion. Keep the item replayable.
                if (statuses.isEmpty() && mediaFinished) continue

                // The receiver app may still be playing for another sender. Disconnect only this socket.
                relinquishMedia()
                if (mediaFinished) throw CastReceiverFinishedException()
                throw IOException("Cast media was replaced or cleared")
            }
        }
    }

    private fun readPlaybackStatusFrame(): Pair<String, JsonObject> = try {
        readJson(readFrame(playback = true))
    } finally {
        if (pendingReplay.get() != null && rawSocket.isConnected && !rawSocket.isClosed) {
            rawSocket.soTimeout = TIMEOUT_MS
        }
    }

    private fun observeMediaStatus(
        status: JsonObject,
        loaded: CastMedia? = null,
    ): CastMediaStatus {
        val parsed = status.toMediaStatus()
        mediaFinished = parsed.idleReason == CastIdleReason.FINISHED
        return if (loaded == null) {
            parsed
        } else {
            parsed.copy(
                activeTrackIds = parsed.activeTrackIds ?: loaded.activeSubtitleIds,
                loadedMediaUrl = loaded.url,
            )
        }
    }

    private fun relinquishMedia() {
        receiverSessionId = null
        mediaSessionId = null
    }

    /** Requests that the receiver close its app session, then closes the socket. */
    fun disconnect() {
        try {
            val replay = synchronized(this) {
                closing = true
                pendingReplay.get()
            }
            if (replay != null) {
                // Share the reader with normal playback and finish any pending LOAD before
                // closing the socket. Only a media session identified as ours may be stopped.
                val ownedMediaId = synchronized(statusReadLock) {
                    if (!replay.completed) {
                        try {
                            readStatusLocked()
                        } catch (_: IOException) {
                            replay.completed = true
                        }
                    }
                    val owned = replay.ownedMediaId ?: mediaSessionId.takeIf { replay.rejected }
                    owned.takeUnless { replay.competingMedia }
                }
                ownedMediaId?.let { command("STOP", sessionId = it) }
                return
            }
            receiverSessionId?.let { sessionId ->
                send(
                    RECEIVER,
                    PLATFORM,
                    message("STOP") {
                        put(
                            "sessionId",
                            sessionId,
                        )
                        put(
                            "requestId",
                            requestId.incrementAndGet(),
                        )
                    },
                )
            }
        } finally {
            close()
        }
    }

    /** Aborts the connection and unblocks any pending read. */
    override fun close() {
        heartbeat.shutdown()
        rawSocket.close()
    }

    private fun command(
        type: String,
        position: Long? = null,
        sessionId: Int =
            checkNotNull(mediaSessionId) { "Load media before sending playback commands" },
    ) {
        send(
            MEDIA,
            transportId,
            message(type) {
                put(
                    "mediaSessionId",
                    sessionId,
                )
                put(
                    "requestId",
                    requestId.incrementAndGet(),
                )
                position?.let {
                    put(
                        "currentTime",
                        it / 1000.0,
                    )
                }
            },
        )
    }

    private fun request(namespace: String, destination: String, payload: JsonObject): JsonObject {
        val id = requestId.incrementAndGet()
        send(
            namespace,
            destination,
            JsonObject(payload + ("requestId" to JsonPrimitive(id))),
        )
        val deadline = System.nanoTime() + RESPONSE_TIMEOUT_MS * 1_000_000L
        rawSocket.soTimeout = RESPONSE_TIMEOUT_MS
        try {
            while (System.nanoTime() < deadline) {
                val (incomingNamespace, json) = readJson()
                if (incomingNamespace == namespace && json.int("requestId") == id) return json
            }
            throw IOException("The Cast receiver did not answer")
        } finally {
            if (!rawSocket.isClosed) rawSocket.soTimeout = TIMEOUT_MS
        }
    }

    private fun readJson(): Pair<String, JsonObject> = readJson(readFrame())

    private fun readJson(frame: Frame): Pair<String, JsonObject> {
        val json = Json.parseToJsonElement(frame.payload.toString(Charsets.UTF_8)) as? JsonObject
            ?: throw IOException("Invalid Cast message payload")
        if (frame.namespace == HEARTBEAT && json.string("type") == "PING") {
            send(
                HEARTBEAT,
                frame.source,
                message("PONG"),
            )
        }
        if (frame.namespace == CONNECTION && json.string("type") == "CLOSE") {
            receiverSessionId = null
            if (mediaFinished && pendingReplay.get() == null) throw CastReceiverFinishedException()
            throw CastConnectionClosedException()
        }
        return frame.namespace to json
    }

    private fun send(namespace: String, destination: String, json: JsonObject) = sendFrame(
        namespace,
        destination,
        json.toString().toByteArray(),
        binary = false,
    )

    @Synchronized
    private fun sendFrame(
        namespace: String,
        destination: String,
        payload: ByteArray,
        binary: Boolean,
    ) {
        val frame = protobuf {
            writeEnum(
                1,
                0,
            )
            writeString(
                2,
                senderId,
            )
            writeString(
                3,
                destination,
            )
            writeString(
                4,
                namespace,
            )
            writeEnum(
                5,
                if (binary) 1 else 0,
            )
            writeByteArray(
                if (binary) 7 else 6,
                payload,
            )
        }
        output.writeInt(frame.size)
        output.write(frame)
        output.flush()
    }

    private fun readFrame(playback: Boolean = false): Frame {
        val size = if (playback) {
            ByteBuffer.wrap(readPlaybackBytes(Int.SIZE_BYTES)).int
        } else {
            input.readInt()
        }
        if (size !in 1..MAX_FRAME_BYTES) throw IOException("Invalid Cast frame length")
        val bytes = if (playback) {
            readPlaybackBytes(
                size,
            )
        } else {
            ByteArray(size).also(input::readFully)
        }
        var source = PLATFORM
        var namespace = ""
        var payload = ByteArray(0)
        parse(bytes) { tag ->
            when (tag) {
                18 -> source = readStringRequireUtf8()
                34 -> namespace = readStringRequireUtf8()
                50, 58 -> payload = readByteArray()
                else -> skipField(tag)
            }
        }
        return Frame(
            source,
            namespace,
            payload,
        )
    }

    private fun readPlaybackBytes(size: Int): ByteArray {
        val bytes = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val replay = pendingReplay.get()
            if (replay != null) {
                val remainingMs = TimeUnit.NANOSECONDS.toMillis(replay.deadline - System.nanoTime())
                if (remainingMs <=
                    0
                ) {
                    throw IOException("The Cast receiver did not acknowledge replay")
                }
                if (rawSocket.isConnected) rawSocket.soTimeout = remainingMs.toInt()
            }
            val read = try {
                input.read(bytes, offset, size - offset)
            } catch (error: SocketTimeoutException) {
                // Replay can start during an idle read. Keep the bytes already received
                // and continue with the new deadline if that idle read times out first.
                if (replay == null && pendingReplay.get() != null) continue
                throw error
            }
            if (read == -1) throw EOFException("The Cast receiver closed the connection")
            offset += read
        }
        return bytes
    }

    private fun authenticate(peer: X509Certificate) {
        peer.checkValidity()
        val nonce = ByteArray(16).also(SecureRandom()::nextBytes)
        val challenge = protobuf {
            writeEnum(
                1,
                1,
            )
            writeByteArray(
                2,
                nonce,
            )
            writeEnum(
                3,
                1,
            )
        }
        sendFrame(
            AUTH,
            PLATFORM,
            protobuf {
                writeByteArray(
                    1,
                    challenge,
                )
            },
            binary = true,
        )
        val deadline = System.nanoTime() + TIMEOUT_MS * 1_000_000L
        while (System.nanoTime() < deadline) {
            val frame = readFrame()
            if (frame.namespace != AUTH) {
                readJson(frame)
                continue
            }
            var response: ByteArray? = null
            parse(frame.payload) { tag ->
                if (tag == 18) response = readByteArray() else skipField(tag)
            }
            verifyCastReceiver(
                peer,
                nonce,
                response ?: throw IOException("Cast authentication refused"),
                castRoots,
            )
            return
        }
        throw IOException("Timed out authenticating Cast receiver")
    }

    private fun loadMessage(media: CastMedia, positionMs: Long, autoplay: Boolean): JsonObject =
        message("LOAD") {
            put(
                "media",
                buildJsonObject {
                    put(
                        "contentId",
                        media.url,
                    )
                    put(
                        "contentType",
                        media.mimeType,
                    )
                    put(
                        "streamType",
                        "BUFFERED",
                    )
                    if (media.subtitles.isNotEmpty()) {
                        put(
                            "tracks",
                            JsonArray(
                                media.subtitles.map { subtitle ->
                                    buildJsonObject {
                                        put("trackId", subtitle.id)
                                        put("type", "TEXT")
                                        put("subtype", "SUBTITLES")
                                        put("trackContentId", subtitle.url)
                                        put("trackContentType", "text/vtt")
                                        subtitle.name?.let { put("name", it) }
                                        subtitle.language?.let { put("language", it) }
                                    }
                                },
                            ),
                        )
                    }
                    put(
                        "metadata",
                        buildJsonObject {
                            put(
                                "metadataType",
                                0,
                            )
                            media.title?.let {
                                put(
                                    "title",
                                    it,
                                )
                            }
                        },
                    )
                },
            )
            put(
                "currentTime",
                positionMs / 1000.0,
            )
            put(
                "autoplay",
                autoplay,
            )
            if (media.subtitles.isNotEmpty()) {
                put("activeTrackIds", JsonArray(media.activeSubtitleIds.map(::JsonPrimitive)))
            }
        }

    private data class PendingVolume(val id: Int, val level: Int, val deadline: Long)

    private class TrackEdit(val id: Int, val onRejected: () -> Unit)

    private class ReplayRequest(
        val id: Int,
        val deadline: Long,
        val media: CastMedia,
        val onRejected: (() -> Unit)?,
    ) {
        var completed = false
        var rejected = false

        var ownedMediaId: Int? = null

        var competingMedia = false
    }

    private data class Frame(val source: String, val namespace: String, val payload: ByteArray)

    companion object {
        private const val PLATFORM = "receiver-0"
        private const val DEFAULT_RECEIVER = "CC1AD845"
        private const val CONNECTION = "urn:x-cast:com.google.cast.tp.connection"
        private const val HEARTBEAT = "urn:x-cast:com.google.cast.tp.heartbeat"
        private const val AUTH = "urn:x-cast:com.google.cast.tp.deviceauth"
        private const val RECEIVER = "urn:x-cast:com.google.cast.receiver"
        private const val MEDIA = "urn:x-cast:com.google.cast.media"
        private const val TIMEOUT_MS = 15_000
        private const val RESPONSE_TIMEOUT_MS = 30_000
        private const val MAX_FRAME_BYTES = 1024 * 1024

        private fun message(type: String, body: JsonObjectBuilder.() -> Unit = {}) =
            buildJsonObject {
                put(
                    "type",
                    type,
                )
                body()
            }
    }
}

private fun protobuf(write: CodedOutputStream.() -> Unit): ByteArray {
    val bytes = ByteArrayOutputStream()
    CodedOutputStream.newInstance(bytes).apply {
        write()
        flush()
    }
    return bytes.toByteArray()
}

internal fun parse(bytes: ByteArray, read: CodedInputStream.(Int) -> Unit) {
    val input = CodedInputStream.newInstance(bytes)
    while (!input.isAtEnd) input.read(input.readTag())
}

private fun JsonObject.obj(key: String) = get(key) as? JsonObject

private fun JsonObject.array(key: String) = get(key) as? JsonArray

private fun JsonObject.string(key: String) = (get(key) as? JsonPrimitive)?.takeIf {
    it.isString
}?.content

private fun JsonObject.int(key: String) = (get(key) as? JsonPrimitive)?.intOrNull

private fun JsonObject.firstMediaStatus() = array("status")?.firstOrNull() as? JsonObject

private fun JsonObject.hasNoReceiverApps(): Boolean =
    "applications" !in this || array("applications")?.isEmpty() == true

internal fun JsonObject.canRecoverMedia(url: String): Boolean =
    string("type") == "MEDIA_STATUS" && array("status")?.all {
        (it as? JsonObject)?.statusMedia()?.string("contentId") == url
    } == true

private fun JsonObject.statusMedia() = obj("extendedStatus")?.obj("media") ?: obj("media")

private fun JsonObject.mediaStatusId() = obj("extendedStatus")?.int("mediaSessionId")
    ?: int("mediaSessionId")

internal fun JsonObject.toMediaStatus() = CastMediaStatus(
    state =
        CastPlaybackState.entries.firstOrNull {
            it.name == (obj("extendedStatus")?.string("playerState") ?: string("playerState"))
        }
            ?: CastPlaybackState.UNKNOWN,
    positionMs = milliseconds("currentTime"),
    durationMs = statusMedia()?.milliseconds("duration"),
    tracks = statusMedia()?.array("tracks")?.filterIsInstance<JsonObject>()?.mapNotNull { track ->
        val id = (track["trackId"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
        val type = CastTrackType.entries.firstOrNull { it.name == track.string("type") }
            ?: return@mapNotNull null
        CastTrack(id, type, track.string("name"), track.string("language"))
    }?.distinctBy(CastTrack::id),
    activeTrackIds = (obj("extendedStatus")?.array("activeTrackIds") ?: array("activeTrackIds"))
        ?.mapNotNull { (it as? JsonPrimitive)?.longOrNull }?.toSet(),
    idleReason = string("idleReason")?.takeUnless {
        obj("extendedStatus")?.string("playerState") == "LOADING"
    }?.let { reason ->
        CastIdleReason.entries.firstOrNull { it.name == reason } ?: CastIdleReason.UNKNOWN
    },
)

private fun JsonObject.milliseconds(key: String): Long? = (get(key) as? JsonPrimitive)?.doubleOrNull
    ?.takeIf { it.isFinite() && it >= 0 }?.let { (it * 1000).toLong() }

/** The receiver closed its app after the video reached the end. */
class CastReceiverFinishedException : IOException("Cast receiver closed after playback finished")
