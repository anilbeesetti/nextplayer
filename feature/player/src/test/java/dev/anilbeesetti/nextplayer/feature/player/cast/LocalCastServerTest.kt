package dev.anilbeesetti.nextplayer.feature.player.cast

import android.net.Uri
import androidx.media3.datasource.ByteArrayDataSource
import java.net.HttpURLConnection
import java.net.URI
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class LocalCastServerTest {
    @Test
    fun servesOnlyTheCastItemAndSupportsByteRanges() {
        val bytes = byteArrayOf(
            1,
            2,
            3,
            4,
        )
        val server = LocalCastServer(
            context = RuntimeEnvironment.getApplication(),
            uri = Uri.parse("file:///video.mp4"),
            mimeType = "video/mp4",
            dataSourceFactory = { ByteArrayDataSource(bytes) },
        )
        try {
            val url = URI(server.startServing("127.0.0.1"))
            url.request {
                assertEquals(
                    200,
                    responseCode,
                )
                assertEquals(
                    "video/mp4",
                    contentType,
                )
                assertArrayEquals(
                    bytes,
                    inputStream.use { it.readBytes() },
                )
            }
            url.request {
                setRequestProperty(
                    "Range",
                    "bytes=1-2",
                )
                assertEquals(
                    206,
                    responseCode,
                )
                assertEquals(
                    "bytes 1-2/4",
                    getHeaderField("Content-Range"),
                )
                assertArrayEquals(
                    byteArrayOf(
                        2,
                        3,
                    ),
                    inputStream.use { it.readBytes() },
                )
            }
            url.resolve("/other").request {
                assertEquals(
                    404,
                    responseCode,
                )
            }
        } finally {
            server.stop()
        }
    }

    private fun URI.request(assertResponse: HttpURLConnection.() -> Unit) {
        val connection = toURL().openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 3_000
            connection.readTimeout = 3_000
            connection.assertResponse()
        } finally {
            connection.disconnect()
        }
    }
}
