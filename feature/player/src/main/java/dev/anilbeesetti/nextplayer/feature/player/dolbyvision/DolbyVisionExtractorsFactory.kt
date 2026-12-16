package dev.anilbeesetti.nextplayer.feature.player.dolbyvision

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.text.SubtitleParser
import java.io.EOFException

@UnstableApi
internal fun Format.hasNativeHdr10Plus(hasHdr10PlusInput: Boolean): Boolean =
    (customData as? DolbyVisionConversion)?.hasNativeHdr10Plus ?: hasHdr10PlusInput

@UnstableApi
internal fun Format.canConvertDolbyVisionToHdr10Plus(): Boolean {
    if (customData is DolbyVisionConversion) return true
    if (sampleMimeType != MimeTypes.VIDEO_DOLBY_VISION || drmInitData != null) return false
    // Profiles 8.2 and 8.4 have SDR and HLG base layers respectively.
    return when (codecs?.substringBefore('.')?.lowercase()) {
        "dvhe", "dvh1" -> when (codecs?.substringAfter('.')?.substringBefore('.')) {
            "07", "7" -> true
            "08", "8" -> colorInfo?.colorTransfer == C.COLOR_TRANSFER_ST2084
            else -> false
        }

        else -> false
    }
}

@UnstableApi
internal class DolbyVisionExtractorsFactory(
    private val delegate: ExtractorsFactory,
    private val enabled: () -> Boolean,
    private val onNativeHdr10PlusDetected: () -> Unit,
) : ExtractorsFactory {
    override fun createExtractors(): Array<Extractor> = wrap(delegate.createExtractors())

    override fun createExtractors(
        uri: Uri,
        responseHeaders: Map<String, List<String>>,
    ): Array<Extractor> = wrap(
        delegate.createExtractors(
            uri,
            responseHeaders,
        ),
    )

    private fun wrap(extractors: Array<Extractor>): Array<Extractor> = if (enabled()) {
        extractors.map {
            DolbyVisionExtractor(
                it,
                onNativeHdr10PlusDetected,
            )
        }.toTypedArray()
    } else {
        extractors
    }

    override fun setSubtitleParserFactory(factory: SubtitleParser.Factory): ExtractorsFactory {
        delegate.setSubtitleParserFactory(factory)
        return this
    }

    override fun setParseHagcMetadata(parseHagcMetadata: Boolean): ExtractorsFactory {
        delegate.setParseHagcMetadata(parseHagcMetadata)
        return this
    }

    @Suppress(
        "DEPRECATION",
        "OVERRIDE_DEPRECATION",
    )
    override fun experimentalSetTextTrackTranscodingEnabled(enabled: Boolean): ExtractorsFactory {
        delegate.experimentalSetTextTrackTranscodingEnabled(enabled)
        return this
    }
}

@UnstableApi
private class DolbyVisionExtractor(
    private val delegate: Extractor,
    private val onNativeHdr10PlusDetected: () -> Unit,
) : Extractor by delegate {
    private val videoTracks = mutableMapOf<Int, DolbyVisionTrackOutput>()

    override fun init(output: ExtractorOutput) {
        delegate.init(
            object : ExtractorOutput by output {
                override fun track(id: Int, type: Int): TrackOutput {
                    val track = output.track(
                        id,
                        type,
                    )
                    return if (type == C.TRACK_TYPE_VIDEO) {
                        videoTracks.getOrPut(id) {
                            DolbyVisionTrackOutput(
                                track,
                                onNativeHdr10PlusDetected,
                            )
                        }
                    } else {
                        track
                    }
                }
            },
        )
    }

    override fun seek(position: Long, timeUs: Long) {
        videoTracks.values.forEach(DolbyVisionTrackOutput::seek)
        delegate.seek(
            position,
            timeUs,
        )
    }
}

@UnstableApi
internal class DolbyVisionTrackOutput(
    private val delegate: TrackOutput,
    private val onNativeHdr10PlusDetected: () -> Unit,
) : TrackOutput {
    private var converter: DolbyVisionSampleConverter? = null
    private var input = ByteArray(0)
    private var inputSize = 0
    private val scratch = ParsableByteArray()

    fun seek() {
        inputSize = 0
        converter?.resetScene()
    }

    override fun durationUs(durationUs: Long) = delegate.durationUs(durationUs)

    override fun format(format: Format) {
        if (inputSize > 0) {
            forward(
                input,
                0,
                inputSize,
            )
            inputSize = 0
        }
        if (!format.canConvertDolbyVisionToHdr10Plus()) {
            converter = null
            delegate.format(format)
            return
        }

        val conversion = DolbyVisionConversion(onNativeHdr10PlusDetected)
        val sampleConverter = DolbyVisionSampleConverter(conversion)
        converter = sampleConverter
        val color = (format.colorInfo?.buildUpon() ?: ColorInfo.Builder())
            .setColorSpace(C.COLOR_SPACE_BT2020)
            .setColorTransfer(C.COLOR_TRANSFER_ST2084)
            .build()
        delegate.format(
            format.buildUpon()
                .setSampleMimeType(MimeTypes.VIDEO_H265)
                .setCodecs(null)
                .setColorInfo(color)
                .setCustomData(conversion)
                .setInitializationData(
                    format.initializationData.map(sampleConverter::filterInitializationData),
                )
                .build(),
        )
    }

    override fun sampleData(
        input: DataReader,
        length: Int,
        allowEndOfInput: Boolean,
        sampleDataPart: Int,
    ): Int {
        if (converter ==
            null
        ) {
            return delegate.sampleData(
                input,
                length,
                allowEndOfInput,
                sampleDataPart,
            )
        }
        reserve(length)
        val count = input.read(
            this.input,
            inputSize,
            length,
        )
        if (count == C.RESULT_END_OF_INPUT) {
            if (!allowEndOfInput) throw EOFException()
        } else {
            inputSize += count
        }
        return count
    }

    override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
        if (converter == null) {
            delegate.sampleData(
                data,
                length,
                sampleDataPart,
            )
            return
        }
        reserve(length)
        data.readBytes(
            input,
            inputSize,
            length,
        )
        inputSize += length
    }

    override fun sampleMetadata(
        timeUs: Long,
        flags: Int,
        size: Int,
        offset: Int,
        cryptoData: TrackOutput.CryptoData?,
    ) {
        val sampleConverter = converter
        if (sampleConverter == null) {
            delegate.sampleMetadata(
                timeUs,
                flags,
                size,
                offset,
                cryptoData,
            )
            return
        }

        val start = inputSize - offset - size
        if (start < 0) {
            forward(
                input,
                0,
                inputSize,
            )
            inputSize = 0
            delegate.sampleMetadata(
                timeUs,
                flags,
                size,
                offset,
                cryptoData,
            )
            return
        }
        val outputSize = when {
            flags and C.BUFFER_FLAG_ENCRYPTED != 0 || cryptoData != null -> {
                forward(
                    input,
                    start,
                    size,
                )
                size
            }

            flags and C.BUFFER_FLAG_HAS_SUPPLEMENTAL_DATA != 0 -> convertWithSupplementalData(
                sampleConverter,
                start,
                size,
            )

            else -> forwardConverted(
                sampleConverter,
                start,
                size,
            )
        }
        delegate.sampleMetadata(
            timeUs,
            flags,
            outputSize,
            0,
            cryptoData,
        )
        input.copyInto(
            input,
            startIndex = start + size,
            endIndex = inputSize,
        )
        inputSize = offset
    }

    private fun convertWithSupplementalData(
        sampleConverter: DolbyVisionSampleConverter,
        start: Int,
        size: Int,
    ): Int {
        // Media3 stores the primary sample length before the primary and supplemental bytes.
        scratch.reset(
            input,
            start + size,
        )
        scratch.position = start
        val mainSize = if (size >= 4) scratch.readInt() else -1
        if (mainSize !in 0..(size - 4)) {
            forward(
                input,
                start,
                size,
            )
            return size
        }
        val sample = sampleConverter.convert(
            input,
            start + 4,
            mainSize,
        )
        val convertedSize = sample.bytesLeft()
        val prefix = byteArrayOf(
            (convertedSize ushr 24).toByte(),
            (convertedSize ushr 16).toByte(),
            (convertedSize ushr 8).toByte(),
            convertedSize.toByte(),
        )
        forward(
            prefix,
            0,
            prefix.size,
        )
        delegate.sampleData(
            sample,
            convertedSize,
            TrackOutput.SAMPLE_DATA_PART_MAIN,
        )
        val supplementalSize = size - 4 - mainSize
        forward(
            input,
            start + 4 + mainSize,
            supplementalSize,
        )
        return 4 + convertedSize + supplementalSize
    }

    private fun forwardConverted(
        sampleConverter: DolbyVisionSampleConverter,
        start: Int,
        size: Int,
    ): Int {
        val sample = sampleConverter.convert(
            input,
            start,
            size,
        )
        val convertedSize = sample.bytesLeft()
        delegate.sampleData(
            sample,
            convertedSize,
            TrackOutput.SAMPLE_DATA_PART_MAIN,
        )
        return convertedSize
    }

    private fun forward(data: ByteArray, start: Int, size: Int) {
        if (size == 0) return
        scratch.reset(
            data,
            start + size,
        )
        scratch.position = start
        delegate.sampleData(
            scratch,
            size,
            TrackOutput.SAMPLE_DATA_PART_MAIN,
        )
    }

    private fun reserve(length: Int) {
        val required = Math.addExact(
            inputSize,
            length,
        )
        if (required >
            input.size
        ) {
            input = input.copyOf(
                maxOf(
                    required,
                    input.size + input.size / 2,
                ),
            )
        }
    }
}
