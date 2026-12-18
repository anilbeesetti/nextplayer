package dev.anilbeesetti.cast

import java.io.IOException
import java.security.Signature
import java.security.cert.CertPathValidator
import java.security.cert.CertificateFactory
import java.security.cert.PKIXParameters
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate
import javax.net.ssl.X509TrustManager

/** Cast uses a temporary self-signed TLS leaf, bound to its device certificate before any media is sent. */
internal object DeferredCastTrust : X509TrustManager {
    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) =
        chain.first().checkValidity()
}

internal fun verifyCastReceiver(
    peer: X509Certificate,
    nonce: ByteArray,
    response: ByteArray,
    roots: List<X509Certificate>,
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

// Public Cast trust anchors from Chromium Open Screen's cast/common/certificate directory.
internal val castRoots: List<X509Certificate> by lazy {
    val factory = CertificateFactory.getInstance("X.509")
    listOf(
        "cast_root_ca.pem",
        "eureka_root_ca.pem",
    ).map { name ->
        val resource = "/dev/anilbeesetti/cast/$name"
        checkNotNull(CastSession::class.java.getResourceAsStream(resource)).use {
            factory.generateCertificate(it) as X509Certificate
        }
    }
}
