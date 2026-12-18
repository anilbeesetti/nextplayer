package dev.anilbeesetti.nextplayer.feature.player.cast

import android.content.Context
import com.google.protobuf.CodedInputStream
import com.google.protobuf.CodedOutputStream
import dev.anilbeesetti.nextplayer.feature.player.R
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertPathValidator
import java.security.cert.CertificateFactory
import java.security.cert.PKIXParameters
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager
import org.json.JSONObject

internal class CastV2Channel(
    private val context: Context,
    private val address: InetAddress,
    private val port: Int,
) : Closeable {
    private val rawSocket = Socket()
    private val requestId = AtomicInteger()
    private lateinit var input: DataInputStream
    private lateinit var output: DataOutputStream
    private var transportId = PLATFORM
    private var mediaSessionId = 0

    @Volatile
    private var receiverSessionId: String? = null
    private val senderId = "sender-nextplayer-${SecureRandom().nextInt().toUInt()}"
    val localHost: String
        get() = checkNotNull(rawSocket.localAddress.hostAddress).substringBefore('%').let {
            if (':' in it) "[$it]" else it
        }

    fun open() {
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
            message("LAUNCH").put(
                "appId",
                DEFAULT_RECEIVER,
            ),
        )
        val apps = launch.optJSONObject("status")?.optJSONArray("applications")
            ?: throw IOException("Could not launch the Cast receiver")
        val app = (0 until apps.length()).map { apps.getJSONObject(it) }
            .firstOrNull { it.optString("appId") == DEFAULT_RECEIVER }
            ?: throw IOException("The Default Media Receiver did not start")
        receiverSessionId = app.getString("sessionId")
        transportId = app.getString("transportId")
        send(
            CONNECTION,
            transportId,
            message("CONNECT"),
        )
    }

    fun load(
        url: String,
        mimeType: String,
        title: String?,
        position: Long,
        autoplay: Boolean,
    ): JSONObject {
        val media = JSONObject().put(
            "contentId",
            url,
        )
            .put(
                "contentType",
                mimeType,
            )
            .put(
                "streamType",
                "BUFFERED",
            )
            .put(
                "metadata",
                JSONObject().put(
                    "metadataType",
                    0,
                ).put(
                    "title",
                    title,
                ),
            )
        val result = request(
            MEDIA,
            transportId,
            message("LOAD").put(
                "media",
                media,
            ).put(
                "currentTime",
                position / 1000.0,
            )
                .put(
                    "autoplay",
                    autoplay,
                ),
        )
        val status = result.optJSONArray("status")?.optJSONObject(0)
            ?: throw IOException("The TV could not play this video")
        mediaSessionId = status.getInt("mediaSessionId")
        return status
    }

    fun command(type: String, position: Long? = null) {
        val payload = message(type).put(
            "mediaSessionId",
            mediaSessionId,
        )
            .put(
                "requestId",
                requestId.incrementAndGet(),
            )
        position?.let {
            payload.put(
                "currentTime",
                it / 1000.0,
            )
        }
        send(
            MEDIA,
            transportId,
            payload,
        )
    }

    fun ping() = send(
        HEARTBEAT,
        PLATFORM,
        message("PING"),
    )

    fun stopReceiver() {
        val session = receiverSessionId ?: return
        send(
            RECEIVER,
            PLATFORM,
            message("STOP").put(
                "sessionId",
                session,
            ).put(
                "requestId",
                requestId.incrementAndGet(),
            ),
        )
    }

    fun readStatus(): JSONObject? {
        val (namespace, json) = readJson()
        if (namespace == RECEIVER && json.optString("type") == "RECEIVER_STATUS") {
            val apps = json.optJSONObject("status")?.optJSONArray("applications")
            if (apps == null || (0 until apps.length()).none {
                    apps.optJSONObject(it)?.optString("sessionId") == receiverSessionId
                }
            ) {
                throw IOException("Cast receiver stopped")
            }
        }
        return json.takeIf { namespace == MEDIA && it.optString("type") == "MEDIA_STATUS" }
            ?.optJSONArray("status")?.optJSONObject(0)
            ?.takeIf { it.optInt("mediaSessionId") == mediaSessionId }
    }

    override fun close() = rawSocket.close()

    private fun request(namespace: String, destination: String, payload: JSONObject): JSONObject {
        val id = requestId.incrementAndGet()
        send(
            namespace,
            destination,
            payload.put(
                "requestId",
                id,
            ),
        )
        val deadline = System.nanoTime() + TIMEOUT_MS * 1_000_000L
        while (System.nanoTime() < deadline) {
            val (incomingNamespace, json) = readJson()
            if (incomingNamespace == namespace && json.optInt("requestId") == id) return json
        }
        throw IOException("The Cast receiver did not answer")
    }

    private fun readJson(): Pair<String, JSONObject> = readJson(readFrame())

    private fun readJson(frame: Frame): Pair<String, JSONObject> {
        val json = JSONObject(frame.payload.toString(Charsets.UTF_8))
        if (frame.namespace == HEARTBEAT && json.optString("type") == "PING") {
            send(
                HEARTBEAT,
                frame.source,
                message("PONG"),
            )
        }
        if (frame.namespace == CONNECTION && json.optString("type") == "CLOSE") {
            throw IOException("The TV closed the Cast connection")
        }
        return frame.namespace to json
    }

    private fun send(namespace: String, destination: String, json: JSONObject) = sendFrame(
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
                context,
                peer,
                nonce,
                response ?: throw IOException("Cast authentication refused"),
            )
            return
        }
        throw IOException("Timed out authenticating Cast receiver")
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
        private const val MAX_FRAME_BYTES = 1024 * 1024

        private fun message(type: String) = JSONObject().put(
            "type",
            type,
        )
    }
}

/** Cast uses a temporary self-signed TLS leaf, bound to its device certificate before any media is sent. */
private object DeferredCastTrust : X509TrustManager {
    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) =
        chain.first().checkValidity()
}

internal fun verifyCastReceiver(
    context: Context,
    peer: X509Certificate,
    nonce: ByteArray,
    response: ByteArray,
) {
    val factory = CertificateFactory.getInstance("X.509")
    var signature: ByteArray? = null
    var device: X509Certificate? = null
    val intermediates = mutableListOf<X509Certificate>()
    var returnedNonce: ByteArray? = null
    var signatureAlgorithm = 1
    var hashAlgorithm = 0
    parse(response) { tag ->
        when (tag) {
            10 -> signature = readByteArray()

            18 ->
                device =
                    factory.generateCertificate(readByteArray().inputStream()) as X509Certificate

            26 ->
                intermediates +=
                    factory.generateCertificate(readByteArray().inputStream()) as X509Certificate

            32 -> signatureAlgorithm = readEnum()

            42 -> returnedNonce = readByteArray()

            48 -> hashAlgorithm = readEnum()

            else -> skipField(tag)
        }
    }
    if (!nonce.contentEquals(returnedNonce) || signatureAlgorithm != 1 || hashAlgorithm != 1) {
        throw IOException("Invalid Cast authentication challenge response")
    }
    val leaf = device ?: throw IOException("Missing Cast device certificate")
    // Public Cast trust anchors from Chromium Open Screen's cast/common/certificate directory.
    val roots = listOf(
        R.raw.cast_root_ca,
        R.raw.eureka_root_ca,
    ).map { resource ->
        context.resources.openRawResource(resource).use {
            factory.generateCertificate(it) as X509Certificate
        }
    }
    val path = factory.generateCertPath(listOf(leaf) + intermediates.filterNot(roots::contains))
    val parameters = PKIXParameters(
        roots.map {
            TrustAnchor(
                it,
                null,
            )
        }.toSet(),
    ).apply {
        isRevocationEnabled = false
    }
    CertPathValidator.getInstance("PKIX").validate(
        path,
        parameters,
    )
    val valid = Signature.getInstance("SHA256withRSA").run {
        initVerify(leaf)
        update(nonce)
        update(peer.encoded)
        verify(signature ?: throw IOException("Missing Cast device signature"))
    }
    if (!valid) throw IOException("Invalid Cast device signature")
}

private fun protobuf(write: CodedOutputStream.() -> Unit): ByteArray {
    val bytes = ByteArrayOutputStream()
    CodedOutputStream.newInstance(bytes).apply {
        write()
        flush()
    }
    return bytes.toByteArray()
}

private fun parse(bytes: ByteArray, read: CodedInputStream.(Int) -> Unit) {
    val input = CodedInputStream.newInstance(bytes)
    while (!input.isAtEnd) input.read(input.readTag())
}
