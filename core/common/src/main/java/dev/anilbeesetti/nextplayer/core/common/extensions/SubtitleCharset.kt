package dev.anilbeesetti.nextplayer.core.common.extensions

import com.sigpwned.chardet4j.ByteOrderMark
import com.sigpwned.chardet4j.Chardet
import java.nio.charset.Charset

fun detectSubtitleCharset(data: ByteArray, offset: Int, length: Int): Charset? {
    if (length == 0) return null
    val detected = Chardet.detectCharsetName(
        data,
        offset,
        length,
        null,
    ).orElse(null)
    // ICU's logical Hebrew label has no JVM equivalent. The Hebrew vowel marks use
    // byte values reserved by ISO-8859-8 and defined by Windows-1255.
    val name = if (detected == "ISO-8859-8-I") {
        val hasVowelMarks = (offset until offset + length).any {
            (data[it].toInt() and 0xff) in 0xc0..0xd3
        }
        if (hasVowelMarks) "windows-1255" else "ISO-8859-8"
    } else {
        detected
    }
    return name?.takeIf(Charset::isSupported)?.let(Charset::forName)
}

/** Returns UTF-8 bytes for a text subtitle, or null when the original range can be used directly. */
fun normalizeSubtitleToUtf8(
    data: ByteArray,
    offset: Int,
    length: Int,
    preferredCharset: Charset?,
    isXml: Boolean = false,
): ByteArray? {
    if (length == 0) return null
    // Restrict BOM detection to a prefix so the library always receives a zero-based byte range.
    val prefix = data.copyOfRange(
        offset,
        offset + minOf(
            length,
            ByteOrderMark.MAX_BYTE_LENGTH,
        ),
    )
    val bom = ByteOrderMark.detect(prefix).orElse(null)
    val bomCharset = bom?.charsetIfSupported?.orElse(null)
    val declaredEncoding = if (isXml && bomCharset == null) {
        val header = String(
            data,
            offset,
            minOf(
                length,
                1024,
            ),
            Charsets.ISO_8859_1,
        )
        xmlEncoding.find(header)?.groups?.get(2)?.value
    } else {
        null
    }
    val declaredCharset = declaredEncoding?.takeIf(Charset::isSupported)?.let(Charset::forName)
    val charset = bomCharset ?: preferredCharset ?: declaredCharset ?: detectSubtitleCharset(
        data,
        offset,
        length,
    ) ?: Charsets.UTF_8
    if (charset == Charsets.UTF_8 && bomCharset == null &&
        (declaredEncoding == null || declaredCharset == charset)
    ) {
        return null
    }

    val bomLength = if (bomCharset != null) requireNotNull(bom).length() else 0
    val decoded = String(
        data,
        offset + bomLength,
        length - bomLength,
        charset,
    )
    val encoding = if (isXml) xmlEncoding.find(decoded)?.groups?.get(2) else null
    val normalized = encoding?.let {
        decoded.replaceRange(
            it.range,
            "UTF-8",
        )
    } ?: decoded
    return normalized.toByteArray(Charsets.UTF_8)
}

private val xmlEncoding =
    Regex("""^<\?xml\s+[^?]*?\bencoding\s*=\s*(['"])([A-Za-z][A-Za-z0-9._-]*)\1""")
