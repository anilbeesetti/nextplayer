package dev.anilbeesetti.nextplayer.feature.player.dolbyvision

import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import dev.anilbeesetti.nextplayer.feature.player.service.hasHdr10PlusMetadata
import java.nio.ByteBuffer
import java.util.HexFormat
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
        val conversion = DolbyVisionConversion { detections++ }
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
