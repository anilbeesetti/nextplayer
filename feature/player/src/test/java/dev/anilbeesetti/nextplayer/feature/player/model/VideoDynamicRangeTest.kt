package dev.anilbeesetti.nextplayer.feature.player.model

import android.view.Display.HdrCapabilities
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoDynamicRangeTest {
    @Test
    fun pqRequiresHdr10OrHdr10Plus() {
        val range = formatWithTransfer(C.COLOR_TRANSFER_ST2084)
            .videoDynamicRange(DecoderMode.HARDWARE)

        assertEquals(
            VideoDynamicRange.PQ,
            range,
        )
        assertTrue(range.isSupportedHdr(intArrayOf(HdrCapabilities.HDR_TYPE_HDR10)))
        assertTrue(range.isSupportedHdr(intArrayOf(HdrCapabilities.HDR_TYPE_HDR10_PLUS)))
        assertFalse(range.isSupportedHdr(intArrayOf(HdrCapabilities.HDR_TYPE_HLG)))
        assertFalse(range.isSupportedHdr(intArrayOf()))
    }

    @Test
    fun hlgAndDolbyVisionRequireTheirOwnDisplaySupport() {
        val hlg = formatWithTransfer(C.COLOR_TRANSFER_HLG).videoDynamicRange(DecoderMode.HARDWARE)
        val dolbyVision = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION)
            .build().videoDynamicRange(DecoderMode.HARDWARE)

        assertTrue(hlg.isSupportedHdr(intArrayOf(HdrCapabilities.HDR_TYPE_HLG)))
        assertFalse(hlg.isSupportedHdr(intArrayOf(HdrCapabilities.HDR_TYPE_HDR10)))
        assertTrue(dolbyVision.isSupportedHdr(intArrayOf(HdrCapabilities.HDR_TYPE_DOLBY_VISION)))
        assertFalse(dolbyVision.isSupportedHdr(intArrayOf(HdrCapabilities.HDR_TYPE_HDR10)))
    }

    @Test
    fun dolbyVisionCanPlayItsHdr10BaseLayer() {
        val range = formatWithTransfer(C.COLOR_TRANSFER_ST2084).buildUpon()
            .setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION)
            .setCodecs("dvhe.08.06")
            .build()
            .videoDynamicRange(DecoderMode.HARDWARE)

        assertTrue(range.isSupportedHdr(intArrayOf(HdrCapabilities.HDR_TYPE_HDR10)))
        assertTrue(range.isSupportedHdr(intArrayOf(HdrCapabilities.HDR_TYPE_DOLBY_VISION)))
        assertFalse(range.isSupportedHdr(intArrayOf(HdrCapabilities.HDR_TYPE_HLG)))
    }

    @Test
    fun sdrAndSoftwareDecodingDoNotExposeHdr() {
        val hdrTypes = intArrayOf(HdrCapabilities.HDR_TYPE_HDR10)

        val sdr = formatWithTransfer(C.COLOR_TRANSFER_SDR).videoDynamicRange(DecoderMode.HARDWARE)
        val software = formatWithTransfer(C.COLOR_TRANSFER_ST2084)
            .videoDynamicRange(DecoderMode.FFMPEG)

        assertFalse(sdr.isSupportedHdr(hdrTypes))
        assertFalse(software.isSupportedHdr(hdrTypes))
    }

    private fun formatWithTransfer(transfer: Int): Format = Format.Builder()
        .setColorInfo(ColorInfo.Builder().setColorTransfer(transfer).build())
        .build()
}
