package dev.anilbeesetti.nextplayer.feature.player.service

import android.media.MediaFormat
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HdrToneMappingTest {
    private val hdrToneMapping = HdrToneMapping {}
    private val configuration = MediaCodecAdapter.Configuration.createForVideoDecoding(
        mock(MediaCodecInfo::class.java),
        MediaFormat(),
        Format.Builder()
            .setColorInfo(ColorInfo.Builder().setColorTransfer(C.COLOR_TRANSFER_ST2084).build())
            .build(),
        null,
        null,
    )

    @Test
    fun reportsSdrOutputEvenWhenHdrIsEnabled() {
        val adapter = hdrToneMapping.codecFactory {
            adapterWithTransfer(MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
        }

        adapter.createAdapter(configuration).outputFormat

        ShadowLooper.idleMainLooper()
        assertTrue(hdrToneMapping.hdrEnabled)
        assertFalse(configuration.mediaFormat.containsKey(MediaFormat.KEY_COLOR_TRANSFER_REQUEST))
        assertEquals(
            true,
            hdrToneMapping.isSdrOutput,
        )
    }

    @Test
    fun requestsSdrAndReportsConfirmedOutput() {
        val adapter = hdrToneMapping.codecFactory {
            adapterWithTransfer(MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
        }

        hdrToneMapping.setHdrEnabled(false)
        val decoder = adapter.createAdapter(configuration)
        assertEquals(
            MediaFormat.COLOR_TRANSFER_SDR_VIDEO,
            configuration.mediaFormat.getInteger(MediaFormat.KEY_COLOR_TRANSFER_REQUEST),
        )
        assertNull(hdrToneMapping.isSdrOutput)
        decoder.outputFormat
        ShadowLooper.idleMainLooper()
        assertTrue(hdrToneMapping.isSdrOutput == true)
    }

    @Test
    fun rejectedConfigurationRetriesWithoutToneMappingAndReportsHdr() {
        val adapter = hdrToneMapping.codecFactory { config ->
            if (config.mediaFormat.containsKey(MediaFormat.KEY_COLOR_TRANSFER_REQUEST)) {
                throw IOException("Unsupported transfer request")
            }
            adapterWithTransfer(MediaFormat.COLOR_TRANSFER_ST2084)
        }

        hdrToneMapping.setHdrEnabled(false)
        val decoder = adapter.createAdapter(configuration)
        assertFalse(configuration.mediaFormat.containsKey(MediaFormat.KEY_COLOR_TRANSFER_REQUEST))
        decoder.outputFormat
        ShadowLooper.idleMainLooper()
        assertEquals(
            false,
            hdrToneMapping.isSdrOutput,
        )
    }

    @Test
    fun ignoresOutputFromBeforeTheModeChanged() {
        val adapter = hdrToneMapping.codecFactory {
            adapterWithTransfer(MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
        }

        hdrToneMapping.setHdrEnabled(false)
        adapter.createAdapter(configuration).outputFormat
        hdrToneMapping.setHdrEnabled(true)
        hdrToneMapping.setHdrEnabled(false)

        ShadowLooper.idleMainLooper()
        assertNull(hdrToneMapping.isSdrOutput)
    }

    @Test
    fun tracksChangesFromTheSameAdapterAndClearsOnRelease() {
        val platformAdapter = adapterWithTransfer(MediaFormat.COLOR_TRANSFER_ST2084)
        val adapter = hdrToneMapping.codecFactory { platformAdapter }

        hdrToneMapping.setHdrEnabled(false)
        val decoder = adapter.createAdapter(configuration)
        decoder.outputFormat
        ShadowLooper.idleMainLooper()
        assertEquals(
            false,
            hdrToneMapping.isSdrOutput,
        )

        `when`(platformAdapter.outputFormat).thenReturn(
            MediaFormat().apply {
                setInteger(
                    MediaFormat.KEY_COLOR_TRANSFER,
                    MediaFormat.COLOR_TRANSFER_SDR_VIDEO,
                )
            },
        )
        decoder.outputFormat
        ShadowLooper.idleMainLooper()
        assertEquals(
            true,
            hdrToneMapping.isSdrOutput,
        )

        decoder.release()
        ShadowLooper.idleMainLooper()
        assertNull(hdrToneMapping.isSdrOutput)
    }

    private fun adapterWithTransfer(transfer: Int): MediaCodecAdapter {
        val adapter = mock(MediaCodecAdapter::class.java)
        `when`(adapter.outputFormat).thenReturn(
            MediaFormat().apply {
                setInteger(
                    MediaFormat.KEY_COLOR_TRANSFER,
                    transfer,
                )
            },
        )
        return adapter
    }
}
