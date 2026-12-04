package dev.anilbeesetti.nextplayer.feature.player.model

import android.view.Display.HdrCapabilities
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import dev.anilbeesetti.nextplayer.core.ui.R

enum class VideoDynamicRange(private vararg val hdrTypes: Int) {
    SDR,
    PQ(
        HdrCapabilities.HDR_TYPE_HDR10,
        HdrCapabilities.HDR_TYPE_HDR10_PLUS,
    ),
    HDR10_PLUS(HdrCapabilities.HDR_TYPE_HDR10_PLUS),
    HLG(HdrCapabilities.HDR_TYPE_HLG),
    DOLBY_VISION(HdrCapabilities.HDR_TYPE_DOLBY_VISION),
    DOLBY_VISION_WITH_PQ(
        HdrCapabilities.HDR_TYPE_DOLBY_VISION,
        HdrCapabilities.HDR_TYPE_HDR10,
        HdrCapabilities.HDR_TYPE_HDR10_PLUS,
    ),
    DOLBY_VISION_WITH_HLG(
        HdrCapabilities.HDR_TYPE_DOLBY_VISION,
        HdrCapabilities.HDR_TYPE_HLG,
    ),
    ;

    internal fun isSupportedHdr(displayHdrTypes: IntArray): Boolean =
        hdrTypes.any { it in displayHdrTypes }
}

@UnstableApi
internal fun Format.videoDynamicRange(): VideoDynamicRange {
    val transfer = colorInfo?.colorTransfer
    if (sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION) {
        if (MediaCodecUtil.getAlternativeCodecMimeType(this) == null) {
            return VideoDynamicRange.DOLBY_VISION
        }
        return when (transfer) {
            C.COLOR_TRANSFER_ST2084 -> VideoDynamicRange.DOLBY_VISION_WITH_PQ
            C.COLOR_TRANSFER_HLG -> VideoDynamicRange.DOLBY_VISION_WITH_HLG
            else -> VideoDynamicRange.DOLBY_VISION
        }
    }
    return when (transfer) {
        C.COLOR_TRANSFER_ST2084 -> VideoDynamicRange.PQ
        C.COLOR_TRANSFER_HLG -> VideoDynamicRange.HLG
        else -> VideoDynamicRange.SDR
    }
}

internal fun VideoDynamicRange.playbackDynamicRangeLabel(
    outputRange: VideoDynamicRange?,
    displayHdrTypes: IntArray,
): Int? {
    if (this == VideoDynamicRange.SDR) return null
    val range = outputRange ?: this
    val displayRange = when (range) {
        VideoDynamicRange.HDR10_PLUS -> {
            if (range.isSupportedHdr(displayHdrTypes)) range else VideoDynamicRange.PQ
        }

        VideoDynamicRange.DOLBY_VISION_WITH_PQ, VideoDynamicRange.DOLBY_VISION_WITH_HLG -> {
            if (HdrCapabilities.HDR_TYPE_DOLBY_VISION in displayHdrTypes) {
                VideoDynamicRange.DOLBY_VISION
            } else if (range == VideoDynamicRange.DOLBY_VISION_WITH_PQ) {
                VideoDynamicRange.PQ
            } else {
                VideoDynamicRange.HLG
            }
        }

        else -> range
    }
    if (!displayRange.isSupportedHdr(displayHdrTypes)) return R.string.sdr
    return when (displayRange) {
        VideoDynamicRange.PQ -> R.string.hdr10
        VideoDynamicRange.HDR10_PLUS -> R.string.hdr10_plus
        VideoDynamicRange.HLG -> R.string.hlg
        VideoDynamicRange.DOLBY_VISION -> R.string.dolby_vision
        else -> R.string.sdr
    }
}
