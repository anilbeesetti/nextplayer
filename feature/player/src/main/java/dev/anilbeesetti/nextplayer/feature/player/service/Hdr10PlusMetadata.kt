package dev.anilbeesetti.nextplayer.feature.player.service

import androidx.media3.common.MimeTypes
import androidx.media3.common.util.CodecSpecificDataUtil
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.NalUnitUtil
import androidx.media3.container.ObuParser
import java.nio.BufferUnderflowException
import java.nio.ByteBuffer

@UnstableApi
internal fun ByteBuffer.hasHdr10PlusMetadata(mimeType: String?): Boolean = when (mimeType) {
    MimeTypes.VIDEO_H265 -> hasHevcHdr10PlusMetadata()

    MimeTypes.VIDEO_AV1 -> {
        // Ignore invalid OBU lengths in a malformed sample and let the decoder handle it.
        try {
            ObuParser.split(this).any { obu ->
                if (obu.type != ObuParser.OBU_METADATA) return@any false
                val metadata = ObuParser.Metadata.parse(obu)
                metadata.type == ObuParser.Metadata.METADATA_TYPE_ITUT_T35 &&
                    CodecSpecificDataUtil.isHdr10PlusMetadata(metadata.payload)
            }
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: BufferUnderflowException) {
            false
        }
    }

    else -> false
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
