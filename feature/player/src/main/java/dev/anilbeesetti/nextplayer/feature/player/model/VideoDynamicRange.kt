package dev.anilbeesetti.nextplayer.feature.player.model

import android.view.Display.HdrCapabilities
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil

enum class VideoDynamicRange(private vararg val hdrTypes: Int) {
    SDR,
    PQ(
        HdrCapabilities.HDR_TYPE_HDR10,
        HdrCapabilities.HDR_TYPE_HDR10_PLUS,
    ),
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
internal fun Format.videoDynamicRange(decoderMode: DecoderMode?): VideoDynamicRange {
    if (decoderMode == DecoderMode.FFMPEG) return VideoDynamicRange.SDR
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
