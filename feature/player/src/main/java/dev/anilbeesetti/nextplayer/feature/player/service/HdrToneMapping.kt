package dev.anilbeesetti.nextplayer.feature.player.service

import android.media.MediaCodec
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import dev.anilbeesetti.nextplayer.feature.player.model.VideoDynamicRange
import dev.anilbeesetti.nextplayer.feature.player.model.videoDynamicRange
import java.nio.ByteBuffer

@UnstableApi
internal class HdrToneMapping(private val onOutputChanged: () -> Unit) {
    private val applicationHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var request = Request(hdrEnabled = true)

    // Accessed on the playback thread, alongside the codec adapters.
    private var resetSampleDetection: (() -> Unit)? = null

    fun onVideoStreamChanged() {
        resetSampleDetection?.invoke()
    }

    val hdrEnabled: Boolean
        get() = request.hdrEnabled

    fun setHdrEnabled(enabled: Boolean) {
        request = Request(hdrEnabled = enabled)
    }

    val outputRange: VideoDynamicRange?
        get() = request.output?.range

    val hasHdr10PlusInput: Boolean
        get() = request.output?.hasHdr10PlusInput == true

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

            val mimeType: String? = configuration.codecInfo.mimeType
            // HEVC carries HDR10+ in its samples. A decoder can advertise HDR10+ for plain PQ.
            val isHevc = mimeType == MimeTypes.VIDEO_H265
            object : MediaCodecAdapter by adapter {
                private var lastOutput: Output? = null
                private var decoderRange: VideoDynamicRange? = null
                private var hasHdr10PlusSamples = false
                private var inputBuffer: ByteBuffer? = null
                private val resetDetection: () -> Unit = {
                    hasHdr10PlusSamples = false
                    if (decoderRange ==
                        VideoDynamicRange.HDR10_PLUS
                    ) {
                        decoderRange = VideoDynamicRange.PQ
                    }
                    publishOutput()
                }

                init {
                    resetSampleDetection = resetDetection
                }

                override fun getInputBuffer(index: Int): ByteBuffer? =
                    adapter.getInputBuffer(index).also { inputBuffer = it }

                override fun queueInputBuffer(
                    index: Int,
                    offset: Int,
                    size: Int,
                    presentationTimeUs: Long,
                    flags: Int,
                ) {
                    val buffer = inputBuffer
                    inputBuffer = null
                    val detected = !hasHdr10PlusSamples && size > 0 && buffer != null &&
                        (isHevc || mimeType == MimeTypes.VIDEO_AV1) &&
                        buffer.duplicate().apply {
                            limit(offset + size)
                            position(offset)
                        }.hasHdr10PlusMetadata(mimeType)
                    adapter.queueInputBuffer(
                        index,
                        offset,
                        size,
                        presentationTimeUs,
                        flags,
                    )
                    if (detected) recordHdr10Plus()
                }

                override fun setParameters(parameters: Bundle) {
                    adapter.setParameters(parameters)
                    if (!isHevc &&
                        parameters.containsKey(MediaCodec.PARAMETER_KEY_HDR10_PLUS_INFO)
                    ) {
                        recordHdr10Plus()
                    }
                }

                private fun recordHdr10Plus() {
                    if (hasHdr10PlusSamples) return
                    hasHdr10PlusSamples = true
                    publishOutput()
                }

                override fun getOutputFormat(): MediaFormat {
                    val outputFormat = adapter.outputFormat
                    val transfer = if (outputFormat.containsKey(MediaFormat.KEY_COLOR_TRANSFER)) {
                        outputFormat.getInteger(MediaFormat.KEY_COLOR_TRANSFER)
                    } else {
                        null
                    }
                    decoderRange = when {
                        transfer == MediaFormat.COLOR_TRANSFER_SDR_VIDEO -> VideoDynamicRange.SDR

                        mimeType == MimeTypes.VIDEO_DOLBY_VISION ->
                            VideoDynamicRange.DOLBY_VISION

                        !isHevc && outputFormat.isHdr10Plus(mimeType) ->
                            VideoDynamicRange.HDR10_PLUS

                        transfer == MediaFormat.COLOR_TRANSFER_ST2084 -> VideoDynamicRange.PQ

                        transfer == MediaFormat.COLOR_TRANSFER_HLG -> VideoDynamicRange.HLG

                        sourceRange == VideoDynamicRange.DOLBY_VISION_WITH_PQ ->
                            VideoDynamicRange.PQ

                        sourceRange == VideoDynamicRange.DOLBY_VISION_WITH_HLG ->
                            VideoDynamicRange.HLG

                        else -> sourceRange
                    }
                    publishOutput()
                    return outputFormat
                }

                private fun publishOutput() {
                    val baseRange = decoderRange ?: return
                    val range = if (baseRange == VideoDynamicRange.PQ && hasHdr10PlusSamples) {
                        VideoDynamicRange.HDR10_PLUS
                    } else {
                        baseRange
                    }
                    val output = Output(
                        range,
                        hasHdr10PlusSamples,
                    )
                    if (lastOutput != output) {
                        lastOutput = output
                        applicationHandler.post {
                            if (request === currentRequest) {
                                currentRequest.output = output
                                onOutputChanged()
                            }
                        }
                    }
                }

                override fun release() {
                    if (resetSampleDetection === resetDetection) resetSampleDetection = null
                    inputBuffer = null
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

    private data class Output(val range: VideoDynamicRange, val hasHdr10PlusInput: Boolean)
}

private fun MediaFormat.isHdr10Plus(mimeType: String?): Boolean {
    if (containsKey(MediaFormat.KEY_HDR10_PLUS_INFO)) return true
    if (!containsKey(MediaFormat.KEY_PROFILE)) return false
    val profile = getInteger(MediaFormat.KEY_PROFILE)
    return when (mimeType) {
        MimeTypes.VIDEO_VP9 ->
            profile == CodecProfileLevel.VP9Profile2HDR10Plus ||
                profile == CodecProfileLevel.VP9Profile3HDR10Plus

        MimeTypes.VIDEO_AV1 -> profile == CodecProfileLevel.AV1ProfileMain10HDR10Plus

        else -> false
    }
}
