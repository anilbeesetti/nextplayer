package dev.anilbeesetti.nextplayer.core.common.extensions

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
