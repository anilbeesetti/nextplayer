package dev.anilbeesetti.nextplayer.core.common.extensions

import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubtitleCharsetTest {
    @Test
    fun detectsShortBulgarianSubRipWithinTheRequestedRange() {
        val text = "1\n00:00:01,000 --> 00:00:02,000\nГЛАДИАТОР\n"
        val subtitle = text.toByteArray(Charset.forName("windows-1251"))
        val offset = 5
        val buffer = ByteArray(offset + subtitle.size + 5) { 0xff.toByte() }
        subtitle.copyInto(
            buffer,
            offset,
        )

        val charset = detectSubtitleCharset(
            buffer,
            offset,
            subtitle.size,
        )

        assertEquals(
            text,
            String(
                buffer,
                offset,
                subtitle.size,
                requireNotNull(charset),
            ),
        )
    }

    @Test
    fun decodesHebrewVowelMarksWithWindows1255() {
        val text = "שָׁלוֹם! המחיר הוא 10 ₪."
        val subtitle = text.toByteArray(Charset.forName("windows-1255"))

        val charset = detectSubtitleCharset(
            subtitle,
            0,
            subtitle.size,
        )

        assertEquals(
            text,
            subtitle.toString(requireNotNull(charset)),
        )
    }

    @Test
    fun emptyInputHasNoDetectedCharset() {
        assertNull(
            detectSubtitleCharset(
                byteArrayOf(),
                0,
                0,
            ),
        )
    }

    @Test
    fun utf32BomTakesPrecedenceOverTheSelectedCharsetWithinTheSlice() {
        val text = "WEBVTT\n\n00:01.000 --> 00:04.000\nГЛАДИАТОР"
        val data = byteArrayOf(
            0xff.toByte(),
            0xfe.toByte(),
            0,
            0,
        ) +
            text.toByteArray(Charset.forName("UTF-32LE"))
        val buffer = byteArrayOf(
            16,
            17,
        ) + data + byteArrayOf(18)

        val utf8 = normalizeSubtitleToUtf8(
            data = buffer,
            offset = 2,
            length = data.size,
            preferredCharset = Charset.forName("windows-1251"),
        )

        assertEquals(
            text,
            requireNotNull(utf8).decodeToString(),
        )
    }

    @Test
    fun xmlDeclaredEncodingIsUsedAndReplacedWhenTranscoded() {
        val declaration = "<?xml version='1.0' encoding='windows-1251'?>"
        val text = "<tt><body><div><p>Да</p></div></body></tt>"
        val data = (declaration + text).toByteArray(Charset.forName("windows-1251"))

        val utf8 = normalizeSubtitleToUtf8(
            data = data,
            offset = 0,
            length = data.size,
            preferredCharset = null,
            isXml = true,
        )

        assertEquals(
            declaration.replace(
                "windows-1251",
                "UTF-8",
            ) + text,
            requireNotNull(utf8).decodeToString(),
        )
    }
}
