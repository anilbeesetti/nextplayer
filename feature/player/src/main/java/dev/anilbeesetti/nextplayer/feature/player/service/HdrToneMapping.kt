package dev.anilbeesetti.nextplayer.feature.player.service

import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import dev.anilbeesetti.nextplayer.feature.player.model.VideoDynamicRange
import dev.anilbeesetti.nextplayer.feature.player.model.videoDynamicRange

@UnstableApi
internal class HdrToneMapping(private val onOutputChanged: () -> Unit) {
    private val applicationHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var request = Request(hdrEnabled = true)

    val hdrEnabled: Boolean
        get() = request.hdrEnabled

    fun setHdrEnabled(enabled: Boolean) {
        request = Request(hdrEnabled = enabled)
    }

    val outputRange: VideoDynamicRange?
        get() = request.output?.range

    fun codecFactory(delegate: MediaCodecAdapter.Factory): MediaCodecAdapter.Factory =
        MediaCodecAdapter.Factory { configuration ->
            val currentRequest = request
            val sourceRange = configuration.format.videoDynamicRange()
            if (sourceRange == VideoDynamicRange.SDR) {
                return@Factory delegate.createAdapter(configuration)
            }

            val adapter = if (currentRequest.hdrEnabled || Build.VERSION.SDK_INT < 31) {
                delegate.createAdapter(configuration)
            } else {
                val mediaFormat = configuration.mediaFormat
                mediaFormat.setInteger(
                    MediaFormat.KEY_COLOR_TRANSFER_REQUEST,
                    MediaFormat.COLOR_TRANSFER_SDR_VIDEO,
                )
                try {
                    delegate.createAdapter(configuration)
                } catch (requestError: Exception) {
                    mediaFormat.removeKey(MediaFormat.KEY_COLOR_TRANSFER_REQUEST)
                    try {
                        delegate.createAdapter(configuration)
                    } catch (fallbackError: Exception) {
                        if (fallbackError !==
                            requestError
                        ) {
                            fallbackError.addSuppressed(requestError)
                        }
                        throw fallbackError
                    }
                }
            }

            object : MediaCodecAdapter by adapter {
                private var lastOutput: Output? = null

                override fun getOutputFormat(): MediaFormat {
                    val outputFormat = adapter.outputFormat
                    val transfer = if (outputFormat.containsKey(MediaFormat.KEY_COLOR_TRANSFER)) {
                        outputFormat.getInteger(MediaFormat.KEY_COLOR_TRANSFER)
                    } else {
                        null
                    }
                    val range = when {
                        transfer == MediaFormat.COLOR_TRANSFER_SDR_VIDEO -> VideoDynamicRange.SDR

                        configuration.codecInfo.mimeType == MimeTypes.VIDEO_DOLBY_VISION ->
                            VideoDynamicRange.DOLBY_VISION

                        outputFormat.isHdr10Plus(configuration.codecInfo.mimeType) ->
                            VideoDynamicRange.HDR10_PLUS

                        transfer == MediaFormat.COLOR_TRANSFER_ST2084 -> VideoDynamicRange.PQ

                        transfer == MediaFormat.COLOR_TRANSFER_HLG -> VideoDynamicRange.HLG

                        sourceRange == VideoDynamicRange.DOLBY_VISION_WITH_PQ ->
                            VideoDynamicRange.PQ

                        sourceRange == VideoDynamicRange.DOLBY_VISION_WITH_HLG ->
                            VideoDynamicRange.HLG

                        else -> sourceRange
                    }
                    if (lastOutput?.range != range) {
                        val output = Output(range)
                        lastOutput = output
                        applicationHandler.post {
                            if (request === currentRequest) {
                                currentRequest.output = output
                                onOutputChanged()
                            }
                        }
                    }
                    return outputFormat
                }

                override fun release() {
                    adapter.release()
                    val output = lastOutput ?: return
                    applicationHandler.post {
                        if (request === currentRequest && currentRequest.output === output) {
                            currentRequest.output = null
                            onOutputChanged()
                        }
                    }
                }
            }
        }

    private class Request(val hdrEnabled: Boolean, var output: Output? = null)

    private class Output(val range: VideoDynamicRange)
}

// shortcut: HDR10+ in-band metadata may be absent from the codec format, parse samples if needed.
private fun MediaFormat.isHdr10Plus(mimeType: String?): Boolean {
    if (containsKey(MediaFormat.KEY_HDR10_PLUS_INFO)) return true
    if (!containsKey(MediaFormat.KEY_PROFILE)) return false
    val profile = getInteger(MediaFormat.KEY_PROFILE)
    return when (mimeType) {
        MimeTypes.VIDEO_H265 -> profile == CodecProfileLevel.HEVCProfileMain10HDR10Plus

        MimeTypes.VIDEO_VP9 ->
            profile == CodecProfileLevel.VP9Profile2HDR10Plus ||
                profile == CodecProfileLevel.VP9Profile3HDR10Plus

        MimeTypes.VIDEO_AV1 -> profile == CodecProfileLevel.AV1ProfileMain10HDR10Plus

        else -> false
    }
}
