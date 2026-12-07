package dev.anilbeesetti.nextplayer.feature.player.subtitles

import androidx.core.net.toUri
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DualSubtitleFilesTest {

    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `merges two subtitle files into a reusable srt file`() = runTest {
        val upper = File(
            context.cacheDir,
            "movie.chs.srt",
        ).apply {
            writeText(
                """
                    1
                    00:00:01,000 --> 00:00:03,000
                    你好
                """.trimIndent(),
            )
        }
        val lower = File(
            context.cacheDir,
            "movie.tha.srt",
        ).apply {
            writeText(
                """
                    1
                    00:00:02,000 --> 00:00:04,000
                    สวัสดี
                """.trimIndent(),
            )
        }

        val merged = DualSubtitleFiles.merge(
            context = context,
            mediaId = "content://media/video/1",
            upperUri = upper.toUri(),
            lowerUri = lower.toUri(),
        )

        assertTrue(merged.exists())
        assertEquals(
            "movie.chs + movie.tha.utf8.srt",
            merged.name,
        )
        assertTrue(merged.readText().contains("你好\nสวัสดี"))
        assertTrue(merged.path.contains("dual_subtitles"))
    }

    @Test
    fun `rejects files without cues`() = runTest {
        val upper = File(
            context.cacheDir,
            "empty.chs.srt",
        ).apply { writeText("") }
        val lower = File(
            context.cacheDir,
            "empty.tha.srt",
        ).apply { writeText("") }

        val error = runCatching {
            DualSubtitleFiles.merge(
                context = context,
                mediaId = "content://media/video/2",
                upperUri = upper.toUri(),
                lowerUri = lower.toUri(),
            )
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }
}
