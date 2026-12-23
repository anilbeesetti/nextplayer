package dev.anilbeesetti.cast

import com.google.protobuf.CodedInputStream
import com.google.protobuf.CodedOutputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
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
    private val pendingReplay = AtomicReference<ReplayRequest?>()

    @Volatile
    private var receiverSessionId: String? = null
    private val senderId = "sender-${SecureRandom().nextInt().toUInt()}"
    private val heartbeat = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(
            task,
            "Cast heartbeat",
        ).apply { isDaemon = true }
    }

    /** Connects and authenticates the receiver, returning the sender's routed local address. */
    fun open(): InetAddress {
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
        val app = launch.obj("status")?.array("applications")
            ?.filterIsInstance<JsonObject>()?.firstOrNull { it.string("appId") == DEFAULT_RECEIVER }
            ?: throw IOException("The Default Media Receiver did not start")
        val sessionId =
            app.string("sessionId") ?: throw IOException("Missing Cast receiver session ID")
        transportId = app.string("transportId") ?: throw IOException("Missing Cast transport ID")
        receiverSessionId = sessionId
        send(
            CONNECTION,
            transportId,
            message("CONNECT"),
        )
        return rawSocket.localAddress
    }

    /** Loads the initial media item. The receiver acknowledges it before this method returns. */
    fun load(media: CastMedia, positionMs: Long = 0, autoplay: Boolean = true): CastMediaStatus {
        check(receiverSessionId != null && mediaSessionId == null) {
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
            status.int("mediaSessionId") ?: throw IOException("Missing Cast media session ID")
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
        return observeMediaStatus(status)
    }

    /** Reloads the current media at the start. Observe its acknowledgement through [readStatus]. */
    fun replay() {
        checkNotNull(mediaSessionId) { "Load media before replaying it" }
        val replay = ReplayRequest(
            requestId.incrementAndGet(),
            System.nanoTime() + TIMEOUT_MS * 1_000_000L,
        )
        if (!pendingReplay.compareAndSet(null, replay)) return
        try {
            val load = loadMessage(loadedMedia, positionMs = 0, autoplay = true)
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

    /** Blocks until there is a status for the current media session or the connection fails. */
    fun readStatus(): CastMediaStatus {
        checkNotNull(mediaSessionId) { "Load media before reading its status" }
        while (true) {
            val (namespace, json) = readJson()
            if (namespace == RECEIVER && json.string("type") == "RECEIVER_STATUS") {
                val apps = json.obj("status")?.array("applications")
                if (apps?.filterIsInstance<JsonObject>()?.none {
                        it.string("sessionId") ==
                            receiverSessionId
                    } !=
                    false
                ) {
                    throw IOException("Cast receiver stopped")
                }
            }
            val replay = pendingReplay.get()
            if (replay != null) {
                if (namespace == MEDIA && json.int("requestId") == replay.id) {
                    val status = json.firstMediaStatus()
                        ?: throw IOException("The receiver could not replay this media")
                    mediaSessionId = status.int("mediaSessionId")
                        ?: throw IOException("Missing Cast media session ID")
                    pendingReplay.compareAndSet(replay, null)
                    return observeMediaStatus(status)
                }
                if (System.nanoTime() >= replay.deadline) {
                    throw IOException("The Cast receiver did not acknowledge replay")
                }
                continue
            }
            if (namespace == MEDIA && json.string("type") == "MEDIA_STATUS") {
                val statuses = json.array("status") ?: continue
                val status = statuses.filterIsInstance<JsonObject>()
                    .firstOrNull { it.int("mediaSessionId") == mediaSessionId }
                if (status != null) return observeMediaStatus(status)
                // Some receivers clear status after natural completion. Keep the item replayable.
                if (statuses.isEmpty() && mediaFinished) continue

                // The receiver app may still be playing for another sender. Disconnect only this socket.
                receiverSessionId = null
                mediaSessionId = null
                throw IOException("Cast media was replaced or cleared")
            }
        }
    }

    private fun observeMediaStatus(status: JsonObject): CastMediaStatus =
        status.toMediaStatus().also { mediaFinished = it.idleReason == CastIdleReason.FINISHED }

    /** Requests that the receiver close its app session, then closes the socket. */
    fun disconnect() {
        try {
            // An unacknowledged replay may already have changed who controls the receiver.
            receiverSessionId?.takeIf { pendingReplay.get() == null }?.let { sessionId ->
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

    private fun command(type: String, position: Long? = null) {
        val sessionId =
            checkNotNull(mediaSessionId) { "Load media before sending playback commands" }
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
        val deadline = System.nanoTime() + TIMEOUT_MS * 1_000_000L
        while (System.nanoTime() < deadline) {
            val (incomingNamespace, json) = readJson()
            if (incomingNamespace == namespace && json.int("requestId") == id) return json
        }
        throw IOException("The Cast receiver did not answer")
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
            throw IOException("The TV closed the Cast connection")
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

    private fun readFrame(): Frame {
        val size = input.readInt()
        if (size !in 1..MAX_FRAME_BYTES) throw IOException("Invalid Cast frame length")
        val bytes = ByteArray(size).also(input::readFully)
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
        }

    private data class ReplayRequest(val id: Int, val deadline: Long)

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

internal fun JsonObject.toMediaStatus() = CastMediaStatus(
    state =
        CastPlaybackState.entries.firstOrNull { it.name == string("playerState") }
            ?: CastPlaybackState.UNKNOWN,
    positionMs = milliseconds("currentTime"),
    durationMs = obj("media")?.milliseconds("duration"),
    idleReason = string("idleReason")?.let { reason ->
        CastIdleReason.entries.firstOrNull { it.name == reason } ?: CastIdleReason.UNKNOWN
    },
)

private fun JsonObject.milliseconds(key: String): Long? = (get(key) as? JsonPrimitive)?.doubleOrNull
    ?.takeIf { it.isFinite() && it >= 0 }?.let { (it * 1000).toLong() }
