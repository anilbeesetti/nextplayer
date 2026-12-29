package dev.anilbeesetti.nextplayer.feature.player.cast

import androidx.media3.common.MimeTypes
import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CastSubtitlesTest {
    @Test
    fun legacySubRipIsDetectedForCast() {
        val text = "Това е проверка на българските субтитри."
        val srt = "1\n00:00:01,000 --> 00:00:03,000\n$text\n"
        assertEquals(
            "WEBVTT\n\n00:00:01.000 --> 00:00:03.000\n$text\n\n",
            castWebVtt(
                srt.toByteArray(Charset.forName("windows-1251")),
                MimeTypes.APPLICATION_SUBRIP,
            ).decodeToString(),
        )
    }

    @Test
    fun legacyAssAndWebVttHonorSelectedCharset() {
        val charset = Charset.forName("windows-1251")
        val ass = """
            [Script Info]
            ScriptType: v4.00+

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:03.00,Default,,0,0,0,,Да
        """.trimIndent()
        assertEquals(
            "WEBVTT\n\n00:00:01.000 --> 00:00:03.000\nДа\n\n",
            castWebVtt(
                ass.toByteArray(charset),
                MimeTypes.TEXT_SSA,
                charset,
            ).decodeToString(),
        )

        val vtt = "WEBVTT\n\n00:00:01.000 --> 00:00:03.000 align:start\nДа\n"
        assertEquals(
            vtt,
            castWebVtt(
                vtt.toByteArray(charset),
                MimeTypes.TEXT_VTT,
                charset,
            ).decodeToString(),
        )
    }

    @Test
    fun subRipBecomesWebVttWithTimingUnicodeAndEscapedText() {
        val srt = "1\n00:00:01,250 --> 00:00:03,500\n<b>Héllo</b> & goodbye\nSecond line\n\n" +
            "2\n01:02:03,004 --> 01:02:04,005\nLater\n"
        assertEquals(
            "WEBVTT\n\n00:00:01.250 --> 00:00:03.500\nHéllo &amp; goodbye\nSecond line\n\n" +
                "01:02:03.004 --> 01:02:04.005\nLater\n\n",
            castWebVtt(
                srt.toByteArray(),
                MimeTypes.APPLICATION_SUBRIP,
            ).toString(Charsets.UTF_8),
        )
    }

    @Test
    fun emptySubtitlesProduceValidHeader() {
        assertEquals(
            "WEBVTT\n\n",
            castWebVtt(
                byteArrayOf(),
                MimeTypes.APPLICATION_SUBRIP,
            ).toString(Charsets.UTF_8),
        )
    }
}
