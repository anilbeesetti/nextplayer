package dev.anilbeesetti.nextplayer.feature.player.service

import android.media.MediaCodec
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaFormat
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import dev.anilbeesetti.nextplayer.feature.player.model.VideoDynamicRange
import java.io.IOException
import java.nio.ByteBuffer
import java.util.HexFormat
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
            VideoDynamicRange.SDR,
            hdrToneMapping.outputRange,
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
        assertNull(hdrToneMapping.outputRange)
        decoder.outputFormat
        ShadowLooper.idleMainLooper()
        assertEquals(
            VideoDynamicRange.SDR,
            hdrToneMapping.outputRange,
        )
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
            VideoDynamicRange.PQ,
            hdrToneMapping.outputRange,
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
        assertNull(hdrToneMapping.outputRange)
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
            VideoDynamicRange.PQ,
            hdrToneMapping.outputRange,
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
            VideoDynamicRange.SDR,
            hdrToneMapping.outputRange,
        )

        decoder.release()
        ShadowLooper.idleMainLooper()
        assertNull(hdrToneMapping.outputRange)
    }

    @Test
    fun reportsHdr10PlusWhenDecoderExposesDynamicMetadata() {
        val platformAdapter = mock(MediaCodecAdapter::class.java)
        `when`(platformAdapter.outputFormat).thenReturn(
            MediaFormat().apply {
                setInteger(
                    MediaFormat.KEY_COLOR_TRANSFER,
                    MediaFormat.COLOR_TRANSFER_ST2084,
                )
                setByteBuffer(
                    MediaFormat.KEY_HDR10_PLUS_INFO,
                    ByteBuffer.wrap(byteArrayOf(1)),
                )
            },
        )
        hdrToneMapping.codecFactory { platformAdapter }.createAdapter(configuration).outputFormat

        ShadowLooper.idleMainLooper()
        assertEquals(
            VideoDynamicRange.HDR10_PLUS,
            hdrToneMapping.outputRange,
        )
    }

    @Test
    fun vp9HdrProfileDoesNotReportHdr10Plus() {
        val codecInfo = MediaCodecInfo.newInstance(
            "test.decoder",
            MimeTypes.VIDEO_VP9,
            MimeTypes.VIDEO_VP9,
            null,
            true,
            false,
            false,
            false,
            false,
        )
        val vp9 = MediaCodecAdapter.Configuration.createForVideoDecoding(
            codecInfo,
            MediaFormat(),
            configuration.format,
            null,
            null,
        )
        val platformAdapter = mock(MediaCodecAdapter::class.java)
        `when`(platformAdapter.outputFormat).thenReturn(
            MediaFormat().apply {
                setInteger(
                    MediaFormat.KEY_COLOR_TRANSFER,
                    MediaFormat.COLOR_TRANSFER_ST2084,
                )
                setInteger(
                    MediaFormat.KEY_PROFILE,
                    CodecProfileLevel.VP9Profile3HDR,
                )
            },
        )
        hdrToneMapping.codecFactory { platformAdapter }.createAdapter(vp9).outputFormat

        ShadowLooper.idleMainLooper()
        assertEquals(
            VideoDynamicRange.PQ,
            hdrToneMapping.outputRange,
        )
    }

    @Test
    fun ignoresDecoderReportedDynamicMetadataForHevc() {
        val platformAdapter = adapterWithTransfer(MediaFormat.COLOR_TRANSFER_ST2084)
        platformAdapter.outputFormat.setByteBuffer(
            MediaFormat.KEY_HDR10_PLUS_INFO,
            ByteBuffer.allocate(0),
        )
        hdrToneMapping.codecFactory {
            platformAdapter
        }.createAdapter(hevcConfiguration()).outputFormat

        ShadowLooper.idleMainLooper()
        assertEquals(
            VideoDynamicRange.PQ,
            hdrToneMapping.outputRange,
        )
    }

    @Test
    fun ignoresDecoderReportedHdr10PlusProfileForHevc() {
        val platformAdapter = adapterWithTransfer(MediaFormat.COLOR_TRANSFER_ST2084)
        platformAdapter.outputFormat.setInteger(
            MediaFormat.KEY_PROFILE,
            CodecProfileLevel.HEVCProfileMain10HDR10Plus,
        )
        hdrToneMapping.codecFactory {
            platformAdapter
        }.createAdapter(hevcConfiguration()).outputFormat

        ShadowLooper.idleMainLooper()
        assertEquals(
            VideoDynamicRange.PQ,
            hdrToneMapping.outputRange,
        )
    }

    @Test
    fun ignoresSupplementalHdr10PlusParametersForHevc() {
        val platformAdapter = adapterWithTransfer(MediaFormat.COLOR_TRANSFER_ST2084)
        val decoder = hdrToneMapping.codecFactory {
            platformAdapter
        }.createAdapter(hevcConfiguration())
        decoder.outputFormat
        decoder.setParameters(
            Bundle().apply {
                putByteArray(
                    MediaCodec.PARAMETER_KEY_HDR10_PLUS_INFO,
                    byteArrayOf(1),
                )
            },
        )

        ShadowLooper.idleMainLooper()
        assertEquals(
            VideoDynamicRange.PQ,
            hdrToneMapping.outputRange,
        )
        assertFalse(hdrToneMapping.hasHdr10PlusInput)
    }

    @Test
    fun reportsHdr10PlusFromHevcSampleWhenDecoderOnlyReportsPq() {
        val platformAdapter = adapterWithTransfer(MediaFormat.COLOR_TRANSFER_ST2084)
        // Annex B prefix SEI with a T.35 HDR10+ message and RBSP trailing bits.
        val sample = ByteBuffer.wrap(HexFormat.of().parseHex("000000014e010408b5003c000104014080"))
        `when`(platformAdapter.getInputBuffer(0)).thenReturn(sample)
        val decoder = hdrToneMapping.codecFactory {
            platformAdapter
        }.createAdapter(hevcConfiguration())
        decoder.outputFormat
        ShadowLooper.idleMainLooper()
        assertEquals(
            VideoDynamicRange.PQ,
            hdrToneMapping.outputRange,
        )

        decoder.getInputBuffer(0)
        decoder.queueInputBuffer(
            0,
            0,
            sample.remaining(),
            0L,
            0,
        )
        ShadowLooper.idleMainLooper()
        assertEquals(
            VideoDynamicRange.HDR10_PLUS,
            hdrToneMapping.outputRange,
        )
        assertEquals(
            0,
            sample.position(),
        )

        assertTrue(hdrToneMapping.hasHdr10PlusInput)
        hdrToneMapping.onVideoStreamChanged()
        ShadowLooper.idleMainLooper()
        assertFalse(hdrToneMapping.hasHdr10PlusInput)
        assertEquals(
            VideoDynamicRange.PQ,
            hdrToneMapping.outputRange,
        )

        decoder.getInputBuffer(0)
        decoder.queueInputBuffer(
            0,
            0,
            sample.remaining() - 2,
            0L,
            0,
        )
        ShadowLooper.idleMainLooper()
        assertEquals(
            VideoDynamicRange.PQ,
            hdrToneMapping.outputRange,
        )

        val sdrOutput = MediaFormat().apply {
            setInteger(
                MediaFormat.KEY_COLOR_TRANSFER,
                MediaFormat.COLOR_TRANSFER_SDR_VIDEO,
            )
        }
        `when`(platformAdapter.outputFormat).thenReturn(sdrOutput)
        decoder.outputFormat
        decoder.getInputBuffer(0)
        decoder.queueInputBuffer(
            0,
            0,
            sample.remaining(),
            0L,
            0,
        )
        ShadowLooper.idleMainLooper()
        assertEquals(
            VideoDynamicRange.SDR,
            hdrToneMapping.outputRange,
        )
        assertTrue(hdrToneMapping.hasHdr10PlusInput)
    }

    @Test
    fun clearsDecoderReportedHdr10PlusOnStreamChange() {
        val platformAdapter = adapterWithTransfer(MediaFormat.COLOR_TRANSFER_ST2084)
        platformAdapter.outputFormat.setByteBuffer(
            MediaFormat.KEY_HDR10_PLUS_INFO,
            ByteBuffer.allocate(1),
        )
        val decoder = hdrToneMapping.codecFactory { platformAdapter }.createAdapter(configuration)
        decoder.outputFormat
        ShadowLooper.idleMainLooper()
        assertEquals(
            VideoDynamicRange.HDR10_PLUS,
            hdrToneMapping.outputRange,
        )

        hdrToneMapping.onVideoStreamChanged()
        ShadowLooper.idleMainLooper()
        assertEquals(
            VideoDynamicRange.PQ,
            hdrToneMapping.outputRange,
        )
    }

    @Test
    fun skipsAv1ObuLargerThanTheSample() {
        val sample = ByteBuffer.wrap(HexFormat.of().parseHex("2a7f04b5003c000104"))
        assertFalse(sample.hasHdr10PlusMetadata(MimeTypes.VIDEO_AV1))
        assertEquals(
            0,
            sample.position(),
        )
    }

    @Test
    fun detectsAv1T35MetadataAfterTemporalDelimiter() {
        // Temporal delimiter followed by a T.35 metadata OBU.
        val sample = ByteBuffer.wrap(HexFormat.of().parseHex("12002a0a04b5003c000104014080"))
        assertTrue(sample.hasHdr10PlusMetadata(MimeTypes.VIDEO_AV1))
        assertEquals(
            0,
            sample.position(),
        )

        sample.limit(sample.limit() - 2)
        assertFalse(sample.hasHdr10PlusMetadata(MimeTypes.VIDEO_AV1))
    }

    @Test
    fun reportsHdr10PlusWhenMedia3SubmitsSupplementalMetadataToDecoder() {
        val decoder = hdrToneMapping.codecFactory {
            adapterWithTransfer(MediaFormat.COLOR_TRANSFER_ST2084)
        }.createAdapter(configuration)
        decoder.outputFormat
        decoder.setParameters(
            Bundle().apply {
                putByteArray(
                    MediaCodec.PARAMETER_KEY_HDR10_PLUS_INFO,
                    byteArrayOf(1),
                )
            },
        )

        ShadowLooper.idleMainLooper()
        assertEquals(
            VideoDynamicRange.HDR10_PLUS,
            hdrToneMapping.outputRange,
        )
    }

    private fun hevcConfiguration() = MediaCodecAdapter.Configuration.createForVideoDecoding(
        MediaCodecInfo.newInstance(
            "test.decoder",
            MimeTypes.VIDEO_H265,
            MimeTypes.VIDEO_H265,
            null,
            true,
            false,
            false,
            false,
            false,
        ),
        MediaFormat(),
        configuration.format.buildUpon().setSampleMimeType(MimeTypes.VIDEO_H265).build(),
        null,
        null,
    )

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
