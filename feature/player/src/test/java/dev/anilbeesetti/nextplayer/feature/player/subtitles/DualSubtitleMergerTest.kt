package dev.anilbeesetti.nextplayer.feature.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DualSubtitleMergerTest {

    @Test
    fun `parses srt cues with multiline text`() {
        val text = """
            1
            00:00:01,000 --> 00:00:03,500
            你好
            世界

            2
            00:00:04,000 --> 00:00:05,000
            再见
        """.trimIndent()

        val cues = DualSubtitleMerger.parse(
            text,
            SubtitleFormat.SUBRIP,
        )

        assertEquals(
            2,
            cues.size,
        )
        assertEquals(
            1_000L,
            cues[0].startMs,
        )
        assertEquals(
            3_500L,
            cues[0].endMs,
        )
        assertEquals(
            "你好\n世界",
            cues[0].text,
        )
        assertEquals(
            "再见",
            cues[1].text,
        )
    }

    @Test
    fun `parses webvtt header settings and inline tags`() {
        val text = """
            WEBVTT

            NOTE this is a comment

            intro
            00:01.000 --> 00:03.000 align:middle
            <v Speaker>Hello</v> <b>world</b>
        """.trimIndent()

        val cues = DualSubtitleMerger.parse(
            text,
            SubtitleFormat.WEBVTT,
        )

        assertEquals(
            1,
            cues.size,
        )
        assertEquals(
            1_000L,
            cues[0].startMs,
        )
        assertEquals(
            3_000L,
            cues[0].endMs,
        )
        assertEquals(
            "Hello world",
            cues[0].text,
        )
    }

    @Test
    fun `parses ass dialogue and strips styling`() {
        val text = """
            [Script Info]
            ScriptType: v4.00+

            [V4+ Styles]
            Format: Name, Fontname
            Style: Default,Noto Sans

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:02.50,0:00:04.00,Default,,0,0,0,,{\pos(960,1000)}สวัสดี\Nครับ
            Dialogue: 0,0:00:05.00,0:00:06.00,Default,,0,0,0,,{\i1}Bye{\i0}
        """.trimIndent()

        val cues = DualSubtitleMerger.parse(
            text,
            SubtitleFormat.SUBSTATION_ALPHA,
        )

        assertEquals(
            2,
            cues.size,
        )
        assertEquals(
            2_500L,
            cues[0].startMs,
        )
        assertEquals(
            "สวัสดี\nครับ",
            cues[0].text,
        )
        assertEquals(
            "Bye",
            cues[1].text,
        )
    }

    @Test
    fun `merges overlapping cues into segment per language change`() {
        val upper = listOf(
            SubtitleCue(
                1_000,
                3_000,
                "你好",
            ),
        )
        val lower = listOf(
            SubtitleCue(
                2_000,
                4_000,
                "สวัสดี",
            ),
        )

        val merged = DualSubtitleMerger.mergeCues(
            upper,
            lower,
        )

        assertEquals(
            listOf(
                SubtitleCue(
                    1_000,
                    2_000,
                    "你好",
                ),
                SubtitleCue(
                    2_000,
                    3_000,
                    "你好\nสวัสดี",
                ),
                SubtitleCue(
                    3_000,
                    4_000,
                    "สวัสดี",
                ),
            ),
            merged,
        )
    }

    @Test
    fun `keeps adjacent identical text in one cue`() {
        val upper = listOf(
            SubtitleCue(
                1_000,
                2_000,
                "你好",
            ),
            SubtitleCue(
                2_000,
                3_000,
                "你好",
            ),
        )

        val merged = DualSubtitleMerger.mergeCues(
            upper,
            emptyList(),
        )

        assertEquals(
            listOf(
                SubtitleCue(
                    1_000,
                    3_000,
                    "你好",
                ),
            ),
            merged,
        )
    }

    @Test
    fun `merges both documents into srt`() {
        val upperText = """
            1
            00:00:01,000 --> 00:00:03,000
            你好
        """.trimIndent()
        val lowerText = """
            1
            00:00:02,000 --> 00:00:04,000
            สวัสดี
        """.trimIndent()

        val srt = DualSubtitleMerger.mergeToSrt(
            upperText,
            lowerText,
        )

        val expected = "1\n00:00:01,000 --> 00:00:02,000\n你好\n\n" +
            "2\n00:00:02,000 --> 00:00:03,000\n你好\nสวัสดี\n\n" +
            "3\n00:00:03,000 --> 00:00:04,000\nสวัสดี\n\n"
        assertEquals(
            expected,
            srt,
        )
    }

    @Test
    fun `builds track file name from both files`() {
        assertEquals(
            "movie.chs + movie.tha.utf8.srt",
            DualSubtitleMerger.trackFileName(
                "movie.chs.srt",
                "movie.tha.ass",
            ),
        )
    }

    @Test
    fun `ignores empty documents`() {
        assertTrue(
            DualSubtitleMerger.mergeToSrt(
                "",
                "",
            ).isBlank(),
        )
    }

    @Test
    fun `parses the player subtitle fixtures`() {
        val srt = readFixture(path = "subtitles/basic.srt")
        val ass = readFixture(path = "subtitles/styled.ass")
        val vtt = readFixture(path = "subtitles/styled.vtt")

        val srtCues = DualSubtitleMerger.parse(
            srt,
            DualSubtitleMerger.detectFormat(
                srt,
                "basic.srt",
            ),
        )
        val assCues = DualSubtitleMerger.parse(
            ass,
            DualSubtitleMerger.detectFormat(
                ass,
                "styled.ass",
            ),
        )
        val vttCues = DualSubtitleMerger.parse(
            vtt,
            DualSubtitleMerger.detectFormat(
                vtt,
                "styled.vtt",
            ),
        )

        assertEquals(
            3,
            srtCues.size,
        )
        assertTrue(assCues.isNotEmpty())
        assertTrue(vttCues.isNotEmpty())
        assertEquals(
            1_000L,
            assCues.first().startMs,
        )
    }

    private fun readFixture(path: String): String = requireNotNull(
        javaClass.classLoader?.getResourceAsStream(path),
    ) {
        "Missing fixture $path"
    }.bufferedReader().use { it.readText() }

    @Test
    fun `merges an srt track with an ass track`() {
        val srt = """
            1
            00:00:01,000 --> 00:00:03,000
            你好

            2
            00:00:03,000 --> 00:00:05,000
            再见
        """.trimIndent()
        val ass = """
            [Script Info]
            ScriptType: v4.00+

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:03.00,Default,,0,0,0,,{\pos(960,900)\b1}สวัสดี
            Dialogue: 0,0:00:03.00,0:00:05.00,Default,,0,0,0,,{\c&H00FFFF&}ลาก่อน
        """.trimIndent()

        val merged = DualSubtitleMerger.mergeToSrt(
            upperText = srt,
            lowerText = ass,
            upperFileName = "upper.srt",
            lowerFileName = "lower.ass",
        )

        // The ASS styling is dropped, but both languages survive in the merged cue text.
        assertEquals(
            "1\n00:00:01,000 --> 00:00:03,000\n你好\nสวัสดี\n\n" +
                "2\n00:00:03,000 --> 00:00:05,000\n再见\nลาก่อน\n\n",
            merged,
        )
    }
}
