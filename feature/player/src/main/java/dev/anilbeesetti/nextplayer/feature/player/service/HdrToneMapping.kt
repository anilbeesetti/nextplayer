package dev.anilbeesetti.nextplayer.feature.player.service

import android.media.MediaFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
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

    val isSdrOutput: Boolean?
        get() = request.output?.isSdr

    fun codecFactory(delegate: MediaCodecAdapter.Factory): MediaCodecAdapter.Factory =
        MediaCodecAdapter.Factory { configuration ->
            val currentRequest = request
            if (configuration.format.videoDynamicRange(null) == VideoDynamicRange.SDR) {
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
                    val isSdr = outputFormat.containsKey(MediaFormat.KEY_COLOR_TRANSFER) &&
                        outputFormat.getInteger(MediaFormat.KEY_COLOR_TRANSFER) ==
                        MediaFormat.COLOR_TRANSFER_SDR_VIDEO
                    if (lastOutput?.isSdr != isSdr) {
                        val output = Output(isSdr)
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

    private class Output(val isSdr: Boolean)
}
