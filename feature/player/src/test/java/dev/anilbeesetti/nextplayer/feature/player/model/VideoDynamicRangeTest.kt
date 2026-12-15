package dev.anilbeesetti.nextplayer.feature.player.model

import android.view.Display.HdrCapabilities
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import dev.anilbeesetti.nextplayer.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoDynamicRangeTest {
    @Test
    fun pqRequiresHdr10OrHdr10Plus() {
        val range = formatWithTransfer(C.COLOR_TRANSFER_ST2084)
            .videoDynamicRange()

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
        val hlg = formatWithTransfer(C.COLOR_TRANSFER_HLG).videoDynamicRange()
        val dolbyVision = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION)
            .build().videoDynamicRange()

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
            .videoDynamicRange()

        assertTrue(range.isSupportedHdr(intArrayOf(HdrCapabilities.HDR_TYPE_HDR10)))
        assertTrue(range.isSupportedHdr(intArrayOf(HdrCapabilities.HDR_TYPE_DOLBY_VISION)))
        assertFalse(range.isSupportedHdr(intArrayOf(HdrCapabilities.HDR_TYPE_HLG)))
    }

    @Test
    fun nativeSdrHasNoLabelAndHdrPlayedAsSdrHasSdrLabel() {
        val display = intArrayOf(HdrCapabilities.HDR_TYPE_HDR10)
        assertNull(
            VideoDynamicRange.SDR.playbackDynamicRangeLabel(
                null,
                display,
            ),
        )
        assertEquals(
            R.string.sdr,
            VideoDynamicRange.PQ.playbackDynamicRangeLabel(
                VideoDynamicRange.SDR,
                display,
            ),
        )
        assertEquals(
            R.string.sdr,
            VideoDynamicRange.PQ.playbackDynamicRangeLabel(
                null,
                intArrayOf(),
            ),
        )
    }

    @Test
    fun labelsTheHdrOutputAndAccountsForDisplayFallback() {
        val hdr10 = intArrayOf(HdrCapabilities.HDR_TYPE_HDR10)
        val hdr10Plus = hdr10 + HdrCapabilities.HDR_TYPE_HDR10_PLUS
        val dolbyVision = hdr10 + HdrCapabilities.HDR_TYPE_DOLBY_VISION
        val pq = VideoDynamicRange.PQ
        val dolby = VideoDynamicRange.DOLBY_VISION_WITH_PQ

        assertEquals(
            R.string.hdr10_plus,
            pq.playbackDynamicRangeLabel(
                VideoDynamicRange.HDR10_PLUS,
                hdr10Plus,
            ),
        )
        assertEquals(
            R.string.hdr10,
            pq.playbackDynamicRangeLabel(
                VideoDynamicRange.HDR10_PLUS,
                hdr10,
            ),
        )
        assertEquals(
            R.string.hdr10,
            dolby.playbackDynamicRangeLabel(
                pq,
                dolbyVision,
            ),
        )
        assertEquals(
            R.string.dolby_vision,
            dolby.playbackDynamicRangeLabel(
                VideoDynamicRange.DOLBY_VISION,
                dolbyVision,
            ),
        )
        assertEquals(
            R.string.hlg,
            VideoDynamicRange.HLG.playbackDynamicRangeLabel(
                null,
                intArrayOf(HdrCapabilities.HDR_TYPE_HLG),
            ),
        )
    }

    private fun formatWithTransfer(transfer: Int): Format = Format.Builder()
        .setColorInfo(ColorInfo.Builder().setColorTransfer(transfer).build())
        .build()
}
