package dev.anilbeesetti.nextplayer.core.media.network.clients

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import com.sun.net.httpserver.HttpServer
import dev.anilbeesetti.nextplayer.core.media.network.NetworkClientFactory
import dev.anilbeesetti.nextplayer.core.media.network.NetworkConnectionResolver
import dev.anilbeesetti.nextplayer.core.media.network.datasource.NetworkDataSource
import dev.anilbeesetti.nextplayer.core.media.network.datasource.NetworkSessions
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import okhttp3.Credentials
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [35],
    manifest = Config.NONE,
)
class WebDavPlaybackTest {
    @Test
    fun directFilePlaybackDoesNotRequireRootListing() {
        val requests = CopyOnWriteArrayList<String>()
        val server = HttpServer.create(
            InetSocketAddress(
                "127.0.0.1",
                0,
            ),
            0,
        )
        server.createContext("/") { exchange ->
            requests.add("${exchange.requestMethod} ${exchange.requestURI.path}")
            exchange.requestBody.use { it.readBytes() }
            when {
                exchange.requestMethod == "HEAD" -> exchange.sendResponseHeaders(
                    200,
                    -1,
                )

                exchange.requestMethod == "GET" &&
                    exchange.requestURI.path == "/Media/clip.mp4" -> {
                    if (exchange.requestHeaders.getFirst("Authorization") !=
                        Credentials.basic(
                            "viewer",
                            "secret",
                        )
                    ) {
                        exchange.sendResponseHeaders(
                            401,
                            -1,
                        )
                        exchange.close()
                        return@createContext
                    }
                    val range = exchange.requestHeaders.getFirst("Range")
                    val offset = range?.removePrefix("bytes=")?.substringBefore('-')?.toInt() ?: 0
                    val payload = "video payload"
                    val bytes = payload.drop(offset).toByteArray()
                    if (range != null) {
                        exchange.responseHeaders.add(
                            "Content-Range",
                            "bytes $offset-${payload.lastIndex}/${payload.length}",
                        )
                    }
                    exchange.sendResponseHeaders(
                        if (range == null) 200 else 206,
                        bytes.size.toLong(),
                    )
                    exchange.responseBody.use { it.write(bytes) }
                }

                else -> exchange.sendResponseHeaders(
                    403,
                    -1,
                )
            }
            exchange.close()
        }
        server.start()
        try {
            val sessions = NetworkSessions(
                NetworkConnectionResolver { null },
                NetworkClientFactory { WebDavClient(it) },
            )
            val source = NetworkDataSource(sessions)
            val authority = "viewer:secret@127.0.0.1:${server.address.port}"
            val uri = Uri.parse("webdav://$authority/Media/clip.mp4")
            try {
                source.open(
                    DataSpec(uri),
                )
                assertEquals(
                    "video payload",
                    source.readPayload(),
                )
                source.close()
                source.open(
                    DataSpec.Builder()
                        .setUri(uri)
                        .setPosition(6)
                        .build(),
                )
                assertEquals(
                    "payload",
                    source.readPayload(),
                )
                source.close()

                val requestCount = requests.size
                val boundedLength = source.open(
                    DataSpec.Builder()
                        .setUri(uri)
                        .setPosition(6)
                        .setLength(3)
                        .build(),
                )
                assertEquals(
                    3L,
                    boundedLength,
                )
                assertEquals(
                    "pay",
                    source.readPayload(),
                )
                source.close()
                assertEquals(
                    listOf("GET /Media/clip.mp4"),
                    requests.drop(requestCount),
                )

                assertThrows(IOException::class.java) {
                    source.open(
                        DataSpec(
                            Uri.parse(
                                "webdav://127.0.0.1:${server.address.port}/Media/forbidden.mp4",
                            ),
                        ),
                    )
                }
                assertTrue(requests.none { it.endsWith(" /") })
            } finally {
                source.close()
            }
        } finally {
            println("WebDAV playback requests: $requests")
            server.stop(0)
        }
    }

    private fun NetworkDataSource.readPayload(): String {
        val payload = ByteArrayOutputStream()
        val buffer = ByteArray(100)
        while (true) {
            val count = read(
                buffer,
                0,
                buffer.size,
            )
            if (count == C.RESULT_END_OF_INPUT) return payload.toString(Charsets.UTF_8.name())
            assertTrue(
                "Expected data or end of input",
                count > 0,
            )
            payload.write(
                buffer,
                0,
                count,
            )
        }
    }
}
