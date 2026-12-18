package dev.anilbeesetti.cast

import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CastSessionTest {
    @Test
    fun closingUnblocksAnInProgressHandshake() {
        val loopback = InetAddress.getLoopbackAddress()
        ServerSocket(
            0,
            1,
            loopback,
        ).use { server ->
            server.soTimeout = 5_000
            val worker = Executors.newSingleThreadExecutor()
            try {
                CastSession(
                    loopback,
                    server.localPort,
                ).use { session ->
                    val opening = worker.submit<InetAddress> { session.open() }
                    server.accept().use {
                        session.close()
                        val error = assertThrows(ExecutionException::class.java) {
                            opening.get(
                                5,
                                TimeUnit.SECONDS,
                            )
                        }
                        assertTrue(error.cause is IOException)
                    }
                }
            } finally {
                worker.shutdownNow()
            }
        }
    }
}
