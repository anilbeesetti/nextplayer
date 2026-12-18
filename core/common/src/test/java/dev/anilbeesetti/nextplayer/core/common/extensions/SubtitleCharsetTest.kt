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
}
