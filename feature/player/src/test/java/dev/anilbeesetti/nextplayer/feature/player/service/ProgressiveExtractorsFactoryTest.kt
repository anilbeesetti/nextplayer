package dev.anilbeesetti.nextplayer.feature.player.service

import android.net.Uri
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.DiscardingTrackOutput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.mkv.MatroskaExtractor
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProgressiveExtractorsFactoryTest {
    @Test
    fun matroskaReadsSequentiallyWhenServerDisablesRanges() {
        assertEquals(
            Extractor.RESULT_END_OF_INPUT,
            firstExtractorAction(
                "https://example.test/download",
                mapOf("accept-ranges" to listOf("None")),
            ),
        )
    }

    @Test
    fun matroskaStillReadsCuesUpFrontWhenRangesAreAvailableOrUnknown() {
        assertEquals(
            Extractor.RESULT_SEEK,
            firstExtractorAction(
                "https://example.test/video.mkv",
                mapOf("Accept-Ranges" to listOf("bytes")),
            ),
        )
        assertEquals(
            Extractor.RESULT_SEEK,
            firstExtractorAction(
                "https://example.test/video.mkv",
                emptyMap(),
            ),
        )
        assertEquals(
            Extractor.RESULT_SEEK,
            firstExtractorAction(
                "file:///video.mkv",
                mapOf("Accept-Ranges" to listOf("none")),
            ),
        )
    }

    @Test
    fun matroskaReadsSequentiallyWhenServerIgnoresTheRangeProbe() {
        assertEquals(
            Extractor.RESULT_END_OF_INPUT,
            firstExtractorAction(
                "https://example.test/download",
                emptyMap(),
                probed = true,
            ),
        )
    }

    @Test
    fun partialResponseKeepsCueSeekingWithoutAcceptRanges() {
        assertEquals(
            Extractor.RESULT_SEEK,
            firstExtractorAction(
                "https://example.test/download",
                mapOf("Content-Range" to listOf("bytes 0-1173/1174")),
                probed = true,
            ),
        )
    }

    private fun firstExtractorAction(
        uri: String,
        headers: Map<String, List<String>>,
        probed: Boolean = false,
    ): Int {
        val extractor = ProgressiveExtractorsFactory { probed }.createExtractors(
            Uri.parse(uri),
            headers,
        ).first { it.underlyingImplementation is MatroskaExtractor }
        val fixture = javaClass.getResourceAsStream("/matroska/cues-at-end.mkv")
        val bytes = checkNotNull(fixture).use { it.readBytes() }
        val source = bytes.inputStream()
        val input = DefaultExtractorInput(
            source::read,
            0,
            bytes.size.toLong(),
        )
        extractor.init(
            object : ExtractorOutput {
                override fun track(id: Int, type: Int) = DiscardingTrackOutput()

                override fun endTracks() = Unit

                override fun seekMap(seekMap: SeekMap) = Unit
            },
        )
        val position = PositionHolder()
        try {
            while (true) {
                val result = extractor.read(
                    input,
                    position,
                )
                if (result != Extractor.RESULT_CONTINUE) return result
            }
        } finally {
            extractor.release()
        }
    }
}
