package dev.anilbeesetti.nextplayer.feature.player.dolbyvision

import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.NalUnitUtil
import dev.anilbeesetti.nextplayer.feature.player.service.hasHdr10PlusMetadata
import java.nio.ByteBuffer

private const val DOLBY_VISION_RPU = 62
private const val DOLBY_VISION_ENHANCEMENT = 63

internal class DolbyVisionConversion(private val onNativeHdr10PlusDetected: () -> Unit) {
    var generatesHdr10Plus = false

    @Volatile
    var hasNativeHdr10Plus = false
        private set

    fun recordNativeHdr10Plus() {
        if (hasNativeHdr10Plus) return
        hasNativeHdr10Plus = true
        onNativeHdr10PlusDetected()
    }
}

@UnstableApi
internal class DolbyVisionSampleConverter(
    private val conversion: DolbyVisionConversion = DolbyVisionConversion {},
) {
    private var generatedSei: ByteArray? = null
    private var level1: IntArray? = null
    private var level6: IntArray? = null
    private val output = ParsableByteArray()
    private val unchanged = ParsableByteArray()

    fun resetScene() {
        level1 = null
        level6 = null
        generatedSei = null
    }

    // The returned buffer is reused and must be consumed before the next call.
    fun convert(data: ByteArray, offset: Int, size: Int): ParsableByteArray {
        val end = offset + size
        val first = findNalUnit(
            data,
            offset,
            end,
        )
        if (first == end) {
            unchanged.reset(
                data,
                end,
            )
            unchanged.position = offset
            return unchanged
        }
        detectNativeHdr10Plus(
            ByteBuffer.wrap(
                data,
                offset,
                size,
            ),
        )
        if (!conversion.hasNativeHdr10Plus) {
            readSceneMetadata(
                data,
                first,
                end,
            )
        }
        return copyBaseLayer(
            data,
            first,
            end,
            generatedSei.takeUnless { conversion.hasNativeHdr10Plus },
        )
    }

    private fun detectNativeHdr10Plus(sample: ByteBuffer) {
        if (!conversion.hasNativeHdr10Plus && sample.hasHdr10PlusMetadata(MimeTypes.VIDEO_H265)) {
            conversion.recordNativeHdr10Plus()
        }
    }

    fun filterInitializationData(data: ByteArray): ByteArray {
        detectNativeHdr10Plus(ByteBuffer.wrap(data))
        val first = findNalUnit(
            data,
            0,
            data.size,
        )
        if (first == data.size) return data
        val filtered = copyBaseLayer(
            data,
            first,
            data.size,
            sei = null,
        )
        return filtered.data.copyOf(filtered.limit())
    }

    fun hasDolbyVisionRpu(sample: ByteBuffer): Boolean {
        val data = sample.array()
        val offset = sample.arrayOffset() + sample.position()
        val end = offset + sample.remaining()
        return readRpu(
            data,
            findNalUnit(
                data,
                offset,
                end,
            ),
            end,
        ) != null
    }

    private fun readSceneMetadata(data: ByteArray, first: Int, end: Int) {
        val rpu = readRpu(
            data,
            first,
            end,
        ) ?: return
        val newLevel1 = rpu.level1
        val newLevel6 = rpu.level6
        if ((newLevel1 != null && !newLevel1.contentEquals(level1)) ||
            (newLevel6 != null && !newLevel6.contentEquals(level6))
        ) {
            level1 = newLevel1 ?: level1
            level6 = newLevel6 ?: level6
            generatedSei = hdr10PlusSei(
                level1,
                level6,
            )
        }
    }

    private fun readRpu(data: ByteArray, first: Int, end: Int): DolbyVisionRpu? {
        var start = first
        while (end - start >= 5) {
            val header = start + 3
            val next = findNalUnit(
                data,
                header + 2,
                end,
            )
            if (nalType(
                    data,
                    header,
                ) == DOLBY_VISION_RPU && next - header in 3..MAX_RPU_SIZE
            ) {
                val contents = data.copyOfRange(
                    header + 2,
                    next,
                )
                val size = NalUnitUtil.unescapeStream(
                    contents,
                    contents.size,
                )
                return DolbyVisionRpu.parse(
                    contents,
                    size,
                )
            }
            start = next
        }
        return null
    }

    private fun copyBaseLayer(
        data: ByteArray,
        first: Int,
        end: Int,
        sei: ByteArray?,
    ): ParsableByteArray {
        val capacity = end - first + (sei?.size ?: 0)
        output.ensureCapacity(capacity)
        var start = first
        var written = 0
        var insert = sei
        while (end - start >= 5) {
            val header = start + 3
            val next = findNalUnit(
                data,
                header + 2,
                end,
            )
            val type = nalType(
                data,
                header,
            )
            val layerId =
                ((data[header].toInt() and 1) shl 5) or ((data[header + 1].toInt() and 0xff) shr 3)
            if (layerId == 0 && type != DOLBY_VISION_RPU && type != DOLBY_VISION_ENHANCEMENT) {
                if (type < 32 && insert != null) {
                    insert.copyInto(
                        output.data,
                        destinationOffset = written,
                    )
                    written += insert.size
                    insert = null
                }
                data.copyInto(
                    output.data,
                    destinationOffset = written,
                    startIndex = start,
                    endIndex = next,
                )
                written += next - start
            }
            start = next
        }
        output.reset(
            output.data,
            written,
        )
        return output
    }

    private fun findNalUnit(data: ByteArray, start: Int, end: Int): Int {
        for (index in start until end - 2) {
            if (data[index] == 0.toByte() && data[index + 1] == 0.toByte() &&
                data[index + 2] == 1.toByte()
            ) {
                return index
            }
        }
        return end
    }

    private fun nalType(data: ByteArray, offset: Int): Int = (data[offset].toInt() shr 1) and 0x3f

    private companion object {
        const val MAX_RPU_SIZE = 64 * 1024
    }
}
