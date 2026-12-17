package dev.anilbeesetti.nextplayer.feature.player.dolbyvision

import android.view.Display.HdrCapabilities
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mp3.Mp3Extractor
import dev.anilbeesetti.nextplayer.feature.player.model.VideoDynamicRange
import dev.anilbeesetti.nextplayer.feature.player.model.videoDynamicRange
import dev.anilbeesetti.nextplayer.feature.player.service.hasHdr10PlusMetadata
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.HexFormat
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DolbyVisionConversionTest {
    private val slice = HexFormat.of().parseHex("0000012601abcd")
    private val enhancement = HexFormat.of().parseHex("0000017e01aabb")
    private val rpuHeader = HexFormat.of().parseHex("0000017c01")

    @Test
    fun convertsProfile7MelFelAndProfile81ToHdr10PlusBeforeTheFirstSlice() {
        for (fixture in listOf(
            "mel_orig.bin",
            "fel_orig.bin",
            "profile8.bin",
        )) {
            val sample = slice + enhancement + rpu(fixture)
            val converted = DolbyVisionSampleConverter().convert(sample)
            assertTrue(
                fixture,
                ByteBuffer.wrap(converted).hasHdr10PlusMetadata(MimeTypes.VIDEO_H265),
            )
            assertArrayEquals(
                slice,
                converted.takeLast(slice.size).toByteArray(),
            )
        }
    }

    @Test
    fun preservesOriginalHdr10PlusAndDoesNotGenerateReplacementMetadata() {
        val native = checkNotNull(
            hdr10PlusSei(
                intArrayOf(
                    20,
                    2900,
                    2200,
                ),
                null,
            ),
        )
        var detections = 0
        val conversion = DolbyVisionConversion { detections++ }.apply { generatesHdr10Plus = true }
        val converter = DolbyVisionSampleConverter(conversion)
        val convertedFormat = format(
            "dvh1.08.06",
            C.COLOR_TRANSFER_ST2084,
        )
            .buildUpon()
            .setCustomData(conversion)
            .build()
        assertFalse(convertedFormat.hasNativeHdr10Plus(hasHdr10PlusInput = true))

        val sample = native + slice + rpu("profile8.bin")
        val converted = converter.convert(sample)
        assertTrue(convertedFormat.hasNativeHdr10Plus(hasHdr10PlusInput = true))
        // A four-byte start code is normalized to its three-byte prefix.
        assertArrayEquals(
            native.drop(1).toByteArray() + slice,
            converted,
        )
        assertArrayEquals(
            slice,
            converter.convert(slice + rpu("profile8.bin")),
        )
        converter.convert(sample)
        assertEquals(
            1,
            detections,
        )
    }

    @Test
    fun clearsSceneMetadataAfterSeeking() {
        val converter = DolbyVisionSampleConverter()
        assertTrue(
            ByteBuffer.wrap(converter.convert(slice + rpu("profile8.bin")))
                .hasHdr10PlusMetadata(MimeTypes.VIDEO_H265),
        )
        converter.resetScene()
        assertArrayEquals(
            slice,
            converter.convert(slice),
        )
    }

    @Test
    fun restrictsConversionToHdr10CompatibleDolbyVisionProfiles() {
        assertTrue(
            format(
                "dvhe.07.06",
                C.COLOR_TRANSFER_ST2084,
            ).canConvertDolbyVisionToHdr10Plus(),
        )
        assertTrue(
            format(
                "dvh1.08.06",
                C.COLOR_TRANSFER_ST2084,
            ).canConvertDolbyVisionToHdr10Plus(),
        )
        assertFalse(
            format(
                "dvhe.05.06",
                C.COLOR_TRANSFER_ST2084,
            ).canConvertDolbyVisionToHdr10Plus(),
        )
        assertFalse(
            format(
                "dvh1.08.06",
                C.COLOR_TRANSFER_HLG,
            ).canConvertDolbyVisionToHdr10Plus(),
        )
        assertFalse(
            format(
                "dvh1.08.06",
                C.COLOR_TRANSFER_SDR,
            ).canConvertDolbyVisionToHdr10Plus(),
        )
    }

    private fun format(codecs: String, transfer: Int): Format = Format.Builder()
        .setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION)
        .setCodecs(codecs)
        .setColorInfo(ColorInfo.Builder().setColorTransfer(transfer).build())
        .build()

    @Test
    fun probesBeforeGeneratingMetadataAndPreservesLateNativeMetadata() {
        val output = RecordingTrack()
        val track = DolbyVisionTrackOutput(
            output,
            convert = true,
            onNativeHdr10PlusDetected = {},
        )
        track.format(
            format(
                "dvh1.08.06",
                C.COLOR_TRANSFER_ST2084,
            ),
        )
        val first = slice + rpu("profile8.bin")
        track.send(first)
        assertTrue(output.samples.isEmpty())
        val native = checkNotNull(
            hdr10PlusSei(
                intArrayOf(
                    20,
                    2900,
                    2200,
                ),
                null,
            ),
        )
        val second = native + slice + rpu("profile8.bin")
        track.send(second)
        assertArrayEquals(
            first,
            output.samples[0],
        )
        assertArrayEquals(
            second,
            output.samples[1],
        )
        assertTrue(checkNotNull(output.videoFormat).hasNativeHdr10Plus(hasHdr10PlusInput = false))
    }

    @Test
    fun discoversUntaggedPqDolbyVisionEvenWhenConversionIsDisabled() {
        val source = format(
            "hvc1.2.4.L123",
            C.COLOR_TRANSFER_ST2084,
        )
            .buildUpon().setSampleMimeType(MimeTypes.VIDEO_H265).build()
        val output = RecordingTrack()
        val track = DolbyVisionTrackOutput(
            output,
            convert = false,
            onNativeHdr10PlusDetected = {},
        )
        track.format(source)
        val sample = slice + rpu("profile8.bin")
        track.send(sample)
        track.finishProbe()
        assertTrue(checkNotNull(output.videoFormat).canConvertDolbyVisionToHdr10Plus())
        assertArrayEquals(
            sample,
            output.samples.single(),
        )
    }

    private fun DolbyVisionTrackOutput.send(sample: ByteArray) {
        sampleData(
            ParsableByteArray(sample),
            sample.size,
        )
        sampleMetadata(
            0,
            C.BUFFER_FLAG_KEY_FRAME,
            sample.size,
            0,
            null,
        )
    }

    @Test
    fun exposesTheUnderlyingMp3Extractor() {
        val mp3 = Mp3Extractor()
        val factory = DolbyVisionExtractorsFactory(
            ExtractorsFactory { arrayOf(mp3) },
            enabled = { false },
            probe = { true },
            onNativeHdr10PlusDetected = {},
        )
        assertSame(
            mp3,
            factory.createExtractors().single().underlyingImplementation,
        )
    }

    @Test
    fun expiredProbePublishesFormatWithoutWaitingForAnotherVideoSample() {
        var now = 100L
        val output = RecordingTrack()
        val track = DolbyVisionTrackOutput(
            output,
            convert = false,
            onNativeHdr10PlusDetected = {},
            elapsedRealtime = { now },
        )
        val source = format(
            "dvhe.08.06",
            C.COLOR_TRANSFER_ST2084,
        )
        track.format(source)
        track.send(slice)
        assertNull(output.videoFormat)

        now += 500
        track.finishExpiredProbe()

        assertEquals(
            source.sampleMimeType,
            output.videoFormat?.sampleMimeType,
        )
        assertArrayEquals(
            slice,
            output.samples.single(),
        )
    }

    @Test
    fun probeOverflowForwardsThePartialSampleAndItsTrailingOffsetUnchanged() {
        val output = RecordingTrack()
        val track = DolbyVisionTrackOutput(
            output,
            convert = true,
            onNativeHdr10PlusDetected = {},
        )
        val source = format(
            "dvhe.08.06",
            C.COLOR_TRANSFER_ST2084,
        )
        track.format(source)
        track.send(slice)
        val prefix = byteArrayOf(
            9,
            8,
        )
        track.sampleData(
            ParsableByteArray(prefix),
            prefix.size,
        )
        val rest = ByteArray(8 * 1024 * 1024) { 7 }
        track.sampleData(
            ParsableByteArray(rest),
            rest.size,
        )
        assertEquals(
            MimeTypes.VIDEO_DOLBY_VISION,
            output.videoFormat?.sampleMimeType,
        )
        track.sampleMetadata(
            0,
            0,
            prefix.size + rest.size - 1,
            1,
            null,
        )
        track.sampleMetadata(
            1,
            0,
            1,
            0,
            null,
        )

        assertArrayEquals(
            slice,
            output.samples[0],
        )
        assertArrayEquals(
            prefix + rest.copyOf(rest.size - 1),
            output.samples[1],
        )
        assertArrayEquals(
            byteArrayOf(7),
            output.samples[2],
        )
    }

    @Test
    fun probeOverflowConvertsWhenEarlierSamplesContainDolbyVisionMetadata() {
        val output = RecordingTrack()
        val track = DolbyVisionTrackOutput(
            output,
            convert = true,
            onNativeHdr10PlusDetected = {},
            elapsedRealtime = { 0 },
        )
        track.format(
            format(
                "dvhe.07.06",
                C.COLOR_TRANSFER_ST2084,
            ),
        )
        val rpu = rpu("fel_orig.bin")
        val largeSlice = slice + ByteArray(4 * 1024 * 1024) { 7 }
        track.send(largeSlice + rpu)

        // The prefix of the next access unit is already buffered when its payload hits the cap.
        track.sampleData(
            ParsableByteArray(slice),
            slice.size,
        )
        val payload = ByteArray(4 * 1024 * 1024) { 8 } + rpu
        track.sampleData(
            ParsableByteArray(payload),
            payload.size,
        )
        track.sampleMetadata(
            1,
            0,
            slice.size + payload.size,
            0,
            null,
        )

        assertEquals(
            MimeTypes.VIDEO_H265,
            output.videoFormat?.sampleMimeType,
        )
        assertEquals(
            2,
            output.samples.size,
        )
        for (sample in output.samples) {
            assertTrue(ByteBuffer.wrap(sample).hasHdr10PlusMetadata(MimeTypes.VIDEO_H265))
        }
    }

    private class RecordingTrack : TrackOutput {
        var videoFormat: Format? = null
        val samples = mutableListOf<ByteArray>()
        private val input = ByteArrayOutputStream()

        override fun format(format: Format) {
            videoFormat = format
        }

        override fun sampleData(
            input: DataReader,
            length: Int,
            allowEndOfInput: Boolean,
            sampleDataPart: Int,
        ): Int = error("The test writes in-memory samples")

        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
            checkNotNull(videoFormat)
            val bytes = ByteArray(length)
            data.readBytes(
                bytes,
                0,
                length,
            )
            input.write(bytes)
        }

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?,
        ) {
            val bytes = input.toByteArray()
            val end = bytes.size - offset
            samples += bytes.copyOfRange(
                end - size,
                end,
            )
            input.reset()
            input.write(
                bytes,
                end,
                offset,
            )
        }
    }

    @Test
    fun probesVideoSampleWhoseBytesStartBeforeTheExtractorPublishesItsFormat() {
        val output = RecordingTrack()
        val track = DolbyVisionTrackOutput(
            output,
            convert = false,
            onNativeHdr10PlusDetected = {},
        )
        val sample = slice + rpu("profile8.bin")
        val prefixSize = slice.size
        track.sampleData(
            ParsableByteArray(
                sample.copyOfRange(
                    0,
                    prefixSize,
                ),
            ),
            prefixSize,
        )
        track.format(
            format(
                "hvc1.2.4.L123",
                C.COLOR_TRANSFER_ST2084,
            )
                .buildUpon().setSampleMimeType(MimeTypes.VIDEO_H265).build(),
        )
        val tail = sample.copyOfRange(
            prefixSize,
            sample.size,
        )
        track.sampleData(
            ParsableByteArray(tail),
            tail.size,
        )
        track.sampleMetadata(
            0,
            C.BUFFER_FLAG_KEY_FRAME,
            sample.size,
            0,
            null,
        )
        track.finishProbe()

        assertTrue(checkNotNull(output.videoFormat).canConvertDolbyVisionToHdr10Plus())
        assertArrayEquals(
            sample,
            output.samples.single(),
        )
    }

    @Test
    fun discoversPqFromInBandSpsWhenTheDolbyVisionContainerOmitsTheTransfer() {
        val pqSps = HexFormat.of().parseHex(
            "00000001420101222000000300900000030000030099a001e02007e1f4d966612924c2e6a1220136c" +
                "2000007d20000bb80c5792cdc0002625a0001312d10",
        )
        val sample = pqSps + slice + rpu("profile8.bin")
        for (convert in listOf(
            false,
            true,
        )) {
            val output = RecordingTrack()
            val track = DolbyVisionTrackOutput(
                output,
                convert = convert,
                onNativeHdr10PlusDetected = {},
            )
            track.format(
                format(
                    "dvhe.08.06",
                    Format.NO_VALUE,
                ),
            )
            track.send(sample)
            track.finishProbe()

            val explored = checkNotNull(output.videoFormat)
            assertTrue(explored.canConvertDolbyVisionToHdr10Plus())
            assertEquals(
                C.COLOR_TRANSFER_ST2084,
                explored.colorInfo?.colorTransfer,
            )
            if (convert) {
                assertEquals(
                    MimeTypes.VIDEO_H265,
                    explored.sampleMimeType,
                )
                assertTrue(
                    ByteBuffer.wrap(
                        output.samples.single(),
                    ).hasHdr10PlusMetadata(MimeTypes.VIDEO_H265),
                )
            } else {
                assertEquals(
                    MimeTypes.VIDEO_DOLBY_VISION,
                    explored.sampleMimeType,
                )
                assertEquals(
                    VideoDynamicRange.DOLBY_VISION_WITH_PQ,
                    explored.videoDynamicRange(),
                )
                assertTrue(
                    explored.videoDynamicRange().isSupportedHdr(
                        intArrayOf(HdrCapabilities.HDR_TYPE_HDR10),
                    ),
                )
                assertArrayEquals(
                    sample,
                    output.samples.single(),
                )
            }
        }
    }

    private fun rpu(fixture: String): ByteArray {
        val bytes = checkNotNull(javaClass.getResourceAsStream("/dolbyvision/$fixture")).use {
            it.readBytes()
        }
        return rpuHeader + bytes.copyOfRange(
            4,
            bytes.size,
        )
    }

    private fun DolbyVisionSampleConverter.convert(bytes: ByteArray): ByteArray {
        val data = convert(
            bytes,
            0,
            bytes.size,
        )
        return data.data.copyOfRange(
            data.position,
            data.limit(),
        )
    }
}
