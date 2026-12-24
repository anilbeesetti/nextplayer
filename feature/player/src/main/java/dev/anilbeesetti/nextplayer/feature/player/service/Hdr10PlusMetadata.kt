package dev.anilbeesetti.nextplayer.feature.player.service

import androidx.media3.common.MimeTypes
import androidx.media3.common.util.CodecSpecificDataUtil
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.NalUnitUtil
import java.nio.ByteBuffer

@UnstableApi
internal fun ByteBuffer.hasHdr10PlusMetadata(mimeType: String?): Boolean = when (mimeType) {
    MimeTypes.VIDEO_H265 -> hasHevcHdr10PlusMetadata()
    MimeTypes.VIDEO_AV1 -> hasAv1Hdr10PlusMetadata()
    else -> false
}

@UnstableApi
private fun ByteBuffer.hasAv1Hdr10PlusMetadata(): Boolean {
    val sample = duplicate()
    while (sample.hasRemaining()) {
        val header = sample.get().toInt() and 0xff
        if (header and 0x81 != 0) return false
        if (header and 4 != 0) {
            if (!sample.hasRemaining()) return false
            sample.get()
        }
        val size = if (header and 2 !=
            0
        ) {
            sample.readAv1Leb128() ?: return false
        } else {
            sample.remaining().toLong()
        }
        if (size > sample.remaining()) return false
        val end = sample.position() + size.toInt()
        if ((header shr 3) and 0xf == 5 && size > 0) {
            val metadata = sample.duplicate().apply { limit(end) }
            // OBU_METADATA with metadata_type ITUT_T35.
            if (metadata.readAv1Leb128() == 4L &&
                CodecSpecificDataUtil.isHdr10PlusMetadata(
                    metadata,
                    metadata.position(),
                    end,
                )
            ) {
                return true
            }
        }
        sample.position(end)
    }
    return false
}

private fun ByteBuffer.readAv1Leb128(): Long? {
    var value = 0L
    repeat(8) { index ->
        if (!hasRemaining()) return null
        val byte = get().toInt() and 0xff
        value = value or ((byte and 0x7f).toLong() shl (index * 7))
        if (byte and 0x80 == 0) return value
    }
    return null
}

@UnstableApi
private fun ByteBuffer.hasHevcHdr10PlusMetadata(): Boolean {
    val end = limit()
    var start = findNalStart(position())
    while (end - start >= 5) {
        val nalType = (get(start + 3).toInt() and 0x7e) shr 1
        // HDR10+ uses prefix SEI. Stop before scanning compressed picture data.
        if (nalType < 32) return false
        val payloadStart = start + 5
        val next = findNalStart(payloadStart)
        if (nalType == NalUnitUtil.H265_NAL_UNIT_TYPE_PREFIX_SEI && next > payloadStart) {
            val payload = ByteArray(next - payloadStart)
            duplicate().apply { position(payloadStart) }.get(payload)
            val size = NalUnitUtil.unescapeStream(
                payload,
                payload.size,
            )
            if (containsHdr10PlusSei(
                    ByteBuffer.wrap(
                        payload,
                        0,
                        size,
                    ),
                )
            ) {
                return true
            }
        }
        start = next
    }
    return false
}

private fun ByteBuffer.findNalStart(start: Int): Int {
    for (index in start until limit() - 2) {
        if (get(index).toInt() == 0 && get(index + 1).toInt() == 0 && get(index + 2).toInt() == 1) {
            return index
        }
    }
    return limit()
}

@UnstableApi
private fun containsHdr10PlusSei(payload: ByteBuffer): Boolean {
    // The last byte is RBSP trailing bits, after the SEI messages.
    while (payload.remaining() > 1) {
        val type = payload.readSeiValue()
        val size = payload.readSeiValue()
        if (size < 0 || size >= payload.remaining()) return false
        val end = payload.position() + size
        if (type == 4 &&
            CodecSpecificDataUtil.isHdr10PlusMetadata(
                payload,
                payload.position(),
                end,
            )
        ) {
            return true
        }
        payload.position(end)
    }
    return false
}

private fun ByteBuffer.readSeiValue(): Int {
    var value = 0
    while (hasRemaining()) {
        val next = get().toInt() and 0xff
        value += next
        if (next != 0xff) return value
    }
    return -1
}
