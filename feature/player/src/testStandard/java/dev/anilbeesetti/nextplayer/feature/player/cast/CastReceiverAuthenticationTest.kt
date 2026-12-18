package dev.anilbeesetti.nextplayer.feature.player.cast

import android.content.Context
import android.content.res.Resources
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
import org.mockito.Mockito.anyInt
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class CastReceiverAuthenticationTest {
    private val context = mock(Context::class.java)
    private val peer = mock(X509Certificate::class.java)
    private val nonce = ByteArray(16) { it.toByte() }

    @Test
    fun rejectsReplyForDifferentChallenge() {
        val response = authResponse(
            ByteArray(16),
            hash = 1,
        )
        val failure = assertThrows(IOException::class.java) {
            verifyCastReceiver(
                context,
                peer,
                nonce,
                response,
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
                context,
                peer,
                nonce,
                response,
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
                context,
                peer,
                nonce,
                response,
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
        trust(root)

        verifyCastReceiver(
            context,
            certificate(tls),
            nonce,
            authResponse(
                nonce,
                1,
                device,
                signature,
            ),
        )
    }

    @Test
    fun rejectsAlteredSignature() {
        val (root, device, tls, signature) = fixture()
        trust(root)
        signature[0] = (signature[0].toInt() xor 1).toByte()

        assertThrows(IOException::class.java) {
            verifyCastReceiver(
                context,
                certificate(tls),
                nonce,
                authResponse(
                    nonce,
                    1,
                    device,
                    signature,
                ),
            )
        }
    }

    @Test
    fun rejectsUntrustedDeviceCertificate() {
        val (_, device, tls, signature) = fixture()
        trust(tls)

        assertThrows(CertPathValidatorException::class.java) {
            verifyCastReceiver(
                context,
                certificate(tls),
                nonce,
                authResponse(
                    nonce,
                    1,
                    device,
                    signature,
                ),
            )
        }
    }

    // Test-only public certificates and the device's signature for the nonce and TLS leaf.
    private fun fixture(): List<ByteArray> = checkNotNull(
        javaClass.getResourceAsStream("/cast-auth-fixture.txt"),
    ).bufferedReader().use { reader ->
        reader.readLines().map(Base64.getDecoder()::decode)
    }

    private fun trust(root: ByteArray) {
        val resources = mock(Resources::class.java)
        `when`(context.resources).thenReturn(resources)
        `when`(resources.openRawResource(anyInt())).thenAnswer { root.inputStream() }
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
