package dev.anilbeesetti.nextplayer.feature.player.dolbyvision

import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.NalUnitUtil
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SniffFailure
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.text.SubtitleParser
import dev.anilbeesetti.nextplayer.feature.player.service.hasHdr10PlusMetadata
import java.io.EOFException
import java.nio.ByteBuffer

@UnstableApi
internal fun Format.hasNativeHdr10Plus(hasHdr10PlusInput: Boolean): Boolean =
    (customData as? DolbyVisionConversion)?.let { conversion ->
        conversion.hasNativeHdr10Plus || (!conversion.generatesHdr10Plus && hasHdr10PlusInput)
    } ?: hasHdr10PlusInput

@UnstableApi
internal fun Format.canConvertDolbyVisionToHdr10Plus(): Boolean {
    if (customData is DolbyVisionConversion) return true
    return drmInitData == null && (
        dolbyVisionProfile() == 7 ||
            (dolbyVisionProfile() == 8 && hasPqBaseLayer())
        )
}

private fun Format.dolbyVisionProfile(): Int? {
    if (sampleMimeType != MimeTypes.VIDEO_DOLBY_VISION) return null
    val parts = codecs?.split('.') ?: return null
    if (parts.first() !in listOf(
            "dvhe",
            "dvh1",
        )
    ) {
        return null
    }
    return parts.getOrNull(1)?.toIntOrNull()
}

private fun Format.hasUnspecifiedTransfer(): Boolean =
    colorInfo?.colorTransfer?.let { it == Format.NO_VALUE } ?: true

@UnstableApi
private fun Format.hasPqBaseLayer(): Boolean =
    colorInfo?.colorTransfer == C.COLOR_TRANSFER_ST2084 ||
        (
            hasUnspecifiedTransfer() && initializationData.any {
                it.hasPqSps(
                    0,
                    it.size,
                )
            }
            )

@UnstableApi
private fun ByteArray.hasPqSps(offset: Int, end: Int): Boolean {
    val prefix = BooleanArray(3)
    var start = NalUnitUtil.findNalUnit(
        this,
        offset,
        end,
        prefix,
    )
    while (end - start >= 5) {
        val next = NalUnitUtil.findNalUnit(
            this,
            start + 5,
            end,
            prefix,
        )
        if (NalUnitUtil.getH265NalUnitType(
                this,
                start,
            ) == NalUnitUtil.H265_NAL_UNIT_TYPE_SPS
        ) {
            val transfer = runCatching {
                NalUnitUtil.parseH265SpsNalUnit(
                    this,
                    start + 3,
                    next,
                    null,
                ).colorTransfer
            }.getOrNull()
            if (transfer == C.COLOR_TRANSFER_ST2084) return true
        }
        start = next
    }
    return false
}

@UnstableApi
internal class DolbyVisionExtractorsFactory(
    private val delegate: ExtractorsFactory,
    private val enabled: () -> Boolean,
    private val probe: () -> Boolean,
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

    private fun wrap(extractors: Array<Extractor>): Array<Extractor> = if (probe()) {
        extractors.map {
            DolbyVisionExtractor(
                it,
                enabled(),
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
    private val convert: Boolean,
    private val onNativeHdr10PlusDetected: () -> Unit,
) : Extractor by delegate {
    private val videoTracks = mutableMapOf<Int, DolbyVisionTrackOutput>()

    override fun getUnderlyingImplementation(): Extractor = delegate.underlyingImplementation

    override fun getSniffFailureDetails(): List<SniffFailure> = delegate.sniffFailureDetails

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
                                convert,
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

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        videoTracks.values.forEach { it.finishExpiredProbe() }
        val result = delegate.read(
            input,
            seekPosition,
        )
        if (result == Extractor.RESULT_END_OF_INPUT) {
            videoTracks.values.forEach { it.finishProbe() }
        } else {
            videoTracks.values.forEach { it.finishExpiredProbe() }
        }
        return result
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
    private val convert: Boolean,
    private val onNativeHdr10PlusDetected: () -> Unit,
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
) : TrackOutput {
    private var converter: DolbyVisionSampleConverter? = null
    private var input = ByteArray(0)
    private var inputSize = 0
    private val scratch = ParsableByteArray()

    private class Probe(
        val format: Format,
        val conversion: DolbyVisionConversion,
        var eligible: Boolean,
        var pqBaseLayer: Boolean,
        val startedAtMs: Long,
    ) {
        var hasDolbyVisionRpu = false
        val converter = DolbyVisionSampleConverter(conversion)
        val samples = mutableListOf<Sample>()
        var bytes = 0
    }

    private data class Sample(
        val data: ByteArray,
        val timeUs: Long,
        val flags: Int,
        val cryptoData: TrackOutput.CryptoData?,
    )

    private var probe: Probe? = null
    private var sourceFormat: Format? = null
    private var canProbe = true

    private fun shouldBuffer(length: Int): Boolean {
        finishExpiredProbe()
        if (converter != null) return true
        val activeProbe = probe
        if (activeProbe == null && (sourceFormat != null || !canProbe)) return false

        // Bound both a completed scan and incomplete access units that have not announced their size.
        if (length <= PROBE_BYTES - inputSize - (activeProbe?.bytes ?: 0)) return true
        // A confirmed RPU lets conversion continue after the byte limit ends the scan.
        finishProbe(allowConversion = activeProbe?.hasDolbyVisionRpu == true)
        if (converter != null) return true
        forwardPendingInput()
        canProbe = false
        return false
    }

    fun finishExpiredProbe() {
        val startedAtMs = probe?.startedAtMs ?: return
        if (elapsedRealtime() - startedAtMs < PROBE_TIMEOUT_MS) return
        finishProbe()
        if (converter == null) forwardPendingInput()
    }

    private fun forwardPendingInput() {
        forward(
            input,
            0,
            inputSize,
        )
        inputSize = 0
    }

    fun seek() {
        probe?.samples?.clear()
        finishProbe()
        inputSize = 0
        converter?.resetScene()
    }

    override fun durationUs(durationUs: Long) = delegate.durationUs(durationUs)

    override fun format(format: Format) {
        if (sourceFormat == format) return
        finishProbe()
        sourceFormat = format
        converter = null
        val eligible = format.canConvertDolbyVisionToHdr10Plus()
        val pqBaseLayer = format.hasPqBaseLayer()
        val needsPqProbe = format.hasUnspecifiedTransfer() &&
            (format.dolbyVisionProfile() == 8 || format.sampleMimeType == MimeTypes.VIDEO_H265)
        val untaggedPq = format.sampleMimeType == MimeTypes.VIDEO_H265 && pqBaseLayer
        if (!canProbe || format.drmInitData != null ||
            (!eligible && !untaggedPq && !needsPqProbe)
        ) {
            delegate.format(format)
            forwardPendingInput()
            return
        }
        val found = Probe(
            format,
            DolbyVisionConversion(onNativeHdr10PlusDetected),
            eligible,
            pqBaseLayer,
            elapsedRealtime(),
        )
        format.initializationData.forEach(found.converter::filterInitializationData)
        probe = found
        if (eligible && found.conversion.hasNativeHdr10Plus) {
            finishProbe()
            forwardPendingInput()
        }
    }

    internal fun finishProbe(allowConversion: Boolean = true) {
        val scan = probe ?: return
        probe = null
        val format = scan.format
        converter = scan.converter.takeIf {
            allowConversion && scan.eligible && convert && !scan.conversion.hasNativeHdr10Plus
        }
        scan.conversion.generatesHdr10Plus = converter != null
        val tagged = if (scan.eligible) {
            format.buildUpon().setCustomData(
                scan.conversion,
            )
        } else {
            format.buildUpon()
        }
        if (converter != null || (scan.pqBaseLayer && format.hasUnspecifiedTransfer())) {
            val color = format.colorInfo?.buildUpon() ?: ColorInfo.Builder()
            color.setColorTransfer(C.COLOR_TRANSFER_ST2084)
            if (converter != null) color.setColorSpace(C.COLOR_SPACE_BT2020)
            tagged.setColorInfo(color.build())
        }
        if (converter != null) {
            tagged.setSampleMimeType(MimeTypes.VIDEO_H265)
                .setCodecs(null)
                .setInitializationData(
                    format.initializationData.map(scan.converter::filterInitializationData),
                )
        }
        delegate.format(tagged.build())

        val remaining = input
        val remainingSize = inputSize
        for (sample in scan.samples) {
            input = sample.data
            emitSample(
                sample.timeUs,
                sample.flags,
                0,
                input.size,
                sample.cryptoData,
            )
        }
        input = remaining
        inputSize = remainingSize
    }

    private fun inspectSample(scan: Probe, sample: Sample) {
        if (sample.flags and C.BUFFER_FLAG_ENCRYPTED == 0 && sample.cryptoData == null) {
            val data = ByteBuffer.wrap(sample.data)
            if (sample.flags and C.BUFFER_FLAG_HAS_SUPPLEMENTAL_DATA != 0) {
                if (data.remaining() < 4) return
                val mainSize = data.getInt()
                if (mainSize !in 0..data.remaining()) return
                data.limit(4 + mainSize)
            }
            if (data.hasHdr10PlusMetadata(
                    MimeTypes.VIDEO_H265,
                )
            ) {
                scan.conversion.recordNativeHdr10Plus()
            }
            if (!scan.hasDolbyVisionRpu &&
                ((scan.eligible && convert) || scan.format.sampleMimeType == MimeTypes.VIDEO_H265)
            ) {
                scan.hasDolbyVisionRpu = scan.converter.hasDolbyVisionRpu(data)
            }
            if (!scan.eligible) {
                if (!scan.pqBaseLayer && scan.format.hasUnspecifiedTransfer()) {
                    scan.pqBaseLayer = sample.data.hasPqSps(
                        data.position(),
                        data.limit(),
                    )
                }
                scan.eligible = scan.pqBaseLayer &&
                    (scan.format.dolbyVisionProfile() == 8 || scan.hasDolbyVisionRpu)
            }
        }
    }

    override fun sampleData(
        input: DataReader,
        length: Int,
        allowEndOfInput: Boolean,
        sampleDataPart: Int,
    ): Int {
        if (!shouldBuffer(length)) {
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
        if (!shouldBuffer(length)) {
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
        if (converter == null && probe == null) {
            forwardPendingInput()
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
            // The prefix was already sent to the delegate. Finish this sample there with its original offsets.
            finishProbe()
            if (converter != null) sourceFormat?.let(delegate::format)
            converter = null
            canProbe = false
            forwardPendingInput()
            delegate.sampleMetadata(
                timeUs,
                flags,
                size,
                offset,
                cryptoData,
            )
            return
        }
        val scan = probe
        if (scan != null && size <= PROBE_BYTES - scan.bytes) {
            val sample = Sample(
                input.copyOfRange(
                    start,
                    start + size,
                ),
                timeUs,
                flags,
                cryptoData,
            )
            scan.samples.add(sample)
            scan.bytes += size
            inspectSample(
                scan,
                sample,
            )
        } else {
            finishProbe()
            emitSample(
                timeUs,
                flags,
                start,
                size,
                cryptoData,
            )
        }
        input.copyInto(
            input,
            startIndex = start + size,
            endIndex = inputSize,
        )
        inputSize = offset
        if (scan != null && (
                scan.samples.size >= PROBE_SAMPLES || scan.bytes >= PROBE_BYTES ||
                    (scan.eligible && scan.conversion.hasNativeHdr10Plus)
                )
        ) {
            finishProbe()
        }

        if (converter == null && probe == null && inputSize > 0) {
            forward(
                input,
                0,
                inputSize,
            )
            inputSize = 0
        }
    }

    private fun emitSample(
        timeUs: Long,
        flags: Int,
        start: Int,
        size: Int,
        cryptoData: TrackOutput.CryptoData?,
    ) {
        val sampleConverter = converter
        val outputSize = when {
            sampleConverter == null ||
                flags and C.BUFFER_FLAG_ENCRYPTED != 0 ||
                cryptoData != null -> {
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
        if (required <= input.size) return
        val grown = maxOf(
            required,
            input.size + input.size / 2,
        )
        val capacity = if (converter == null) grown.coerceAtMost(PROBE_BYTES) else grown
        input = input.copyOf(capacity)
    }
    private companion object {
        // Keep playback startup bounded. Later native metadata still takes priority when encountered.
        const val PROBE_TIMEOUT_MS = 500L
        const val PROBE_SAMPLES = 48
        const val PROBE_BYTES = 8 * 1024 * 1024
    }
}
