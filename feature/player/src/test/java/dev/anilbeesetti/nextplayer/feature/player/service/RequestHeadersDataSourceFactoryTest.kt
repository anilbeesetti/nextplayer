package dev.anilbeesetti.nextplayer.feature.player.service

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
@UnstableApi
class RequestHeadersDataSourceFactoryTest {
    @Test
    fun eachVideoSegmentAndSubtitleGetsHeadersWithoutLosingRangeOrRequestHeaders() {
        val opened = mutableListOf<DataSpec>()
        val factory = RequestHeadersDataSourceFactory(
            recordingFactory(opened),
            mapOf("Authorization" to "Bearer test"),
        )
        listOf(
            "https://host/master.m3u8",
            "https://host/segment.ts",
            "https://host/subs.vtt",
        ).forEach { uri ->
            val source = factory.createDataSource()
            source.open(
                DataSpec.Builder().setUri(
                    uri,
                ).setPosition(
                    40,
                ).setLength(80).setHttpRequestHeaders(mapOf("Range" to "custom")).build(),
            )
            source.close()
        }
        assertEquals(
            3,
            opened.size,
        )
        opened.forEach { spec ->
            assertEquals(
                mapOf(
                    "Authorization" to "Bearer test",
                    "Range" to "custom",
                ),
                spec.httpRequestHeaders,
            )
            assertEquals(
                40L,
                spec.position,
            )
            assertEquals(
                80L,
                spec.length,
            )
        }
    }

    @Test
    fun localSourcesAndLaterUnrelatedRequestsNeverReceiveApiHeaders() {
        val opened = mutableListOf<DataSpec>()
        val delegate = recordingFactory(opened)
        RequestHeadersDataSourceFactory(
            delegate,
            mapOf("Authorization" to "Bearer test"),
        )
            .createDataSource().open(DataSpec(Uri.parse("content://host/video")))
        RequestHeadersDataSourceFactory(
            delegate,
            emptyMap(),
        )
            .createDataSource().open(DataSpec(Uri.parse("https://host/other.mp4")))
        assertTrue(opened.all { it.httpRequestHeaders.isEmpty() })
    }

    @Test
    fun exposesServerResponseHeadersToTheExtractor() {
        val responseHeaders = mapOf("Accept-Ranges" to listOf("none"))
        val factory = RequestHeadersDataSourceFactory(
            recordingFactory(
                mutableListOf(),
                responseHeaders,
            ),
            emptyMap(),
        )
        val source = factory.createDataSource()
        source.open(DataSpec(Uri.parse("https://host/video.mkv")))
        assertEquals(
            responseHeaders,
            source.responseHeaders,
        )
        source.close()
    }

    @Test
    fun probesOnlyAnUnboundedInitialRequestToThePrimaryUri() {
        val uri = Uri.parse("https://host/video.mkv")
        val opened = mutableListOf<DataSpec>()
        val factory = RequestHeadersDataSourceFactory(
            recordingFactory(opened),
            emptyMap(),
            rangeProbeUri = uri,
        )
        val source = factory.createDataSource()
        source.open(DataSpec(uri))
        assertEquals(
            "bytes=0-",
            opened.last().httpRequestHeaders["Range"],
        )
        assertTrue(factory.didProbeRanges(uri))
        source.close()

        source.open(DataSpec(Uri.parse("https://host/subtitles.srt")))
        assertTrue(opened.last().httpRequestHeaders.isEmpty())
        assertTrue(factory.didProbeRanges(uri))
        source.close()

        source.open(DataSpec.Builder().setUri(uri).setPosition(40).build())
        assertTrue(opened.last().httpRequestHeaders.isEmpty())
        assertFalse(factory.didProbeRanges(uri))
        source.close()

        source.open(
            DataSpec.Builder().setUri(uri)
                .setHttpRequestHeaders(mapOf("range" to "bytes=0-63")).build(),
        )
        assertEquals(
            mapOf("range" to "bytes=0-63"),
            opened.last().httpRequestHeaders,
        )
        assertFalse(factory.didProbeRanges(uri))
        source.close()
    }

    @Test
    fun rejectedRangeReopensTheOriginalRequest() {
        assertProbeFallsBack(reject = true)
    }

    @Test
    fun cappedPartialResponseReopensTheOriginalRequest() {
        assertProbeFallsBack(reject = false)
    }

    private fun assertProbeFallsBack(reject: Boolean) {
        val uri = Uri.parse("https://host/download")
        val opened = mutableListOf<DataSpec>()
        var closes = 0
        val delegate = DataSource.Factory {
            object : DataSource by recordingFactory(opened).createDataSource() {
                override fun open(dataSpec: DataSpec): Long {
                    opened.add(dataSpec)
                    if ("Range" !in dataSpec.httpRequestHeaders) return 2_000L
                    if (reject) {
                        throw HttpDataSource.InvalidResponseCodeException(
                            416,
                            "Range Not Satisfiable",
                            null,
                            emptyMap(),
                            dataSpec,
                            byteArrayOf(),
                        )
                    }
                    return 1_000L
                }

                override fun getResponseHeaders(): Map<String, List<String>> =
                    mapOf("content-range" to listOf("bytes 0-999/2000"))

                override fun close() {
                    closes++
                }
            }
        }
        val factory = RequestHeadersDataSourceFactory(
            delegate,
            mapOf("Authorization" to "Bearer test"),
            rangeProbeUri = uri,
        )
        val source = factory.createDataSource()
        assertEquals(
            2_000L,
            source.open(DataSpec(uri)),
        )
        assertEquals(
            listOf(
                "bytes=0-",
                null,
            ),
            opened.map { it.httpRequestHeaders["Range"] },
        )
        assertTrue(opened.all { it.httpRequestHeaders["Authorization"] == "Bearer test" })
        assertEquals(
            1,
            closes,
        )
        assertFalse(factory.didProbeRanges(uri))
        source.close()
    }

    private fun recordingFactory(
        opened: MutableList<DataSpec>,
        responseHeaders: Map<String, List<String>> = emptyMap(),
    ) = DataSource.Factory {
        object : DataSource {
            override fun open(dataSpec: DataSpec): Long {
                opened.add(dataSpec)
                return dataSpec.length
            }
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = -1
            override fun getUri(): Uri? = null
            override fun getResponseHeaders(): Map<String, List<String>> = responseHeaders
            override fun close() = Unit
            override fun addTransferListener(transferListener: TransferListener) = Unit
        }
    }
}
