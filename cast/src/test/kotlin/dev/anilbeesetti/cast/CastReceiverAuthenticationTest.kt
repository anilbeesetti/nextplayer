package dev.anilbeesetti.cast

import com.google.protobuf.CodedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.cert.CertPathValidatorException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CastReceiverAuthenticationTest {
    private val peer = certificate(fixture()[2])
    private val nonce = ByteArray(16) { it.toByte() }

    @Test
    fun rejectsReplyForDifferentChallenge() {
        val response = authResponse(
            ByteArray(16),
            hash = 1,
        )
        val failure = assertThrows(IOException::class.java) {
            verifyCastReceiver(
                peer,
                nonce,
                response,
                emptyList(),
            )
        }

        assertEquals(
            "Invalid Cast authentication challenge response",
            failure.message,
        )
    }

    @Test
    fun rejectsDowngradedHash() {
        val response = authResponse(
            nonce,
            hash = 0,
        )
        val failure = assertThrows(IOException::class.java) {
            verifyCastReceiver(
                peer,
                nonce,
                response,
                emptyList(),
            )
        }

        assertEquals(
            "Invalid Cast authentication challenge response",
            failure.message,
        )
    }

    @Test
    fun matchingChallengeStillRequiresDeviceCertificate() {
        val response = authResponse(
            nonce,
            hash = 1,
        )
        val failure = assertThrows(IOException::class.java) {
            verifyCastReceiver(
                peer,
                nonce,
                response,
                emptyList(),
            )
        }

        assertEquals(
            "Missing Cast device certificate",
            failure.message,
        )
    }

    @Test
    fun verifiesTrustedDeviceCertificateAndSignature() {
        val (root, device, tls, signature) = fixture()
        verifyCastReceiver(
            certificate(tls),
            nonce,
            authResponse(
                nonce,
                1,
                device,
                signature,
            ),
            listOf(certificate(root)),
        )
    }

    @Test
    fun rejectsAlteredSignature() {
        val (root, device, tls, signature) = fixture()
        signature[0] = (signature[0].toInt() xor 1).toByte()
        assertThrows(IOException::class.java) {
            verifyCastReceiver(
                certificate(tls),
                nonce,
                authResponse(
                    nonce,
                    1,
                    device,
                    signature,
                ),
                listOf(certificate(root)),
            )
        }
    }

    @Test
    fun rejectsUntrustedDeviceCertificate() {
        val (_, device, tls, signature) = fixture()
        assertThrows(CertPathValidatorException::class.java) {
            verifyCastReceiver(
                certificate(tls),
                nonce,
                authResponse(
                    nonce,
                    1,
                    device,
                    signature,
                ),
                listOf(certificate(tls)),
            )
        }
    }

    @Test
    fun bundlesBothCastTrustAnchors() {
        assertEquals(
            2,
            castRoots.size,
        )
    }

    // Test-only public certificates and the device's signature for the nonce and TLS leaf.
    private fun fixture(): List<ByteArray> = checkNotNull(
        javaClass.getResourceAsStream("/cast-auth-fixture.txt"),
    ).bufferedReader().use { reader ->
        reader.readLines().map(Base64.getDecoder()::decode)
    }

    private fun certificate(bytes: ByteArray) = CertificateFactory.getInstance(
        "X.509",
    ).generateCertificate(bytes.inputStream()) as X509Certificate

    private fun authResponse(
        returnedNonce: ByteArray,
        hash: Int,
        device: ByteArray? = null,
        signature: ByteArray? = null,
    ): ByteArray {
        val bytes = ByteArrayOutputStream()
        CodedOutputStream.newInstance(bytes).apply {
            signature?.let {
                writeByteArray(
                    1,
                    it,
                )
            }
            device?.let {
                writeByteArray(
                    2,
                    it,
                )
            }
            writeByteArray(
                5,
                returnedNonce,
            )
            writeEnum(
                6,
                hash,
            )
            flush()
        }
        return bytes.toByteArray()
    }
}
