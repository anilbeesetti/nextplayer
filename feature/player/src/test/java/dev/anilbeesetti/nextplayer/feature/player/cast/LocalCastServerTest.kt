package dev.anilbeesetti.nextplayer.feature.player.cast

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import dev.anilbeesetti.nextplayer.feature.player.service.RequestHeadersDataSourceFactory
import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.atomic.AtomicInteger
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
        val sourceCount = AtomicInteger()
        val server = LocalCastServer(
            context = RuntimeEnvironment.getApplication(),
            uri = Uri.parse("file:///video.mp4"),
            mimeType = "video/mp4",
            dataSourceFactory = {
                sourceCount.incrementAndGet()
                ByteArrayDataSource(bytes)
            },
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
            url.request {
                requestMethod = "HEAD"
                assertEquals(
                    200,
                    responseCode,
                )
                assertEquals(
                    "4",
                    getHeaderField("Content-Length"),
                )
            }
            url.request {
                setRequestProperty(
                    "Range",
                    "bytes=-2",
                )
                assertEquals(
                    206,
                    responseCode,
                )
                assertArrayEquals(
                    byteArrayOf(
                        3,
                        4,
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
            assertEquals(
                4,
                sourceCount.get(),
            )
        } finally {
            server.stop()
        }
    }

    @Test
    fun unknownLengthIgnoresRangeAndKeepsItemHeaders() {
        val server = LocalCastServer(
            context = RuntimeEnvironment.getApplication(),
            uri = Uri.parse("https://example.test/video.mp4"),
            mimeType = "video/mp4",
            dataSourceFactory = RequestHeadersDataSourceFactory(
                delegate = {
                    val source = ByteArrayDataSource(
                        byteArrayOf(
                            1,
                            2,
                            3,
                        ),
                    )
                    object : DataSource by source {
                        override fun open(dataSpec: DataSpec): Long {
                            assertEquals(
                                "PlaybackTest",
                                dataSpec.httpRequestHeaders["User-Agent"],
                            )
                            source.open(dataSpec)
                            return C.LENGTH_UNSET.toLong()
                        }
                    }
                },
                headers = mapOf("User-Agent" to "PlaybackTest"),
            ),
        )
        try {
            URI(server.startServing("127.0.0.1")).request {
                setRequestProperty(
                    "Range",
                    "bytes=0-",
                )
                assertEquals(
                    200,
                    responseCode,
                )
                assertEquals(
                    "none",
                    getHeaderField("Accept-Ranges"),
                )
                assertArrayEquals(
                    byteArrayOf(
                        1,
                        2,
                        3,
                    ),
                    inputStream.use { it.readBytes() },
                )
            }
        } finally {
            server.stop()
        }
    }

    @Test
    fun servesConvertedSidecarWithCors() {
        val server = LocalCastServer(
            context = RuntimeEnvironment.getApplication(),
            uri = Uri.parse("file:///video.mp4"),
            mimeType = "video/mp4",
            dataSourceFactory = {
                ByteArrayDataSource("1\n00:00:01,000 --> 00:00:02,000\nCaption\n".toByteArray())
            },
        )
        try {
            val url = server.startServing("127.0.0.1")
            val subtitle = checkNotNull(
                server.addSubtitle(
                    url,
                    100,
                    MediaItem.SubtitleConfiguration.Builder(Uri.parse("file:///video.srt"))
                        .setMimeType(MimeTypes.APPLICATION_SUBRIP).build(),
                ),
            )
            URI(subtitle.url).request {
                assertEquals(
                    200,
                    responseCode,
                )
                assertEquals(
                    "*",
                    getHeaderField("Access-Control-Allow-Origin"),
                )
                assertEquals(
                    "text/vtt; charset=utf-8",
                    contentType,
                )
                assertEquals(
                    "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nCaption\n\n",
                    inputStream.bufferedReader().use { it.readText() },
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
