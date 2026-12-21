package dev.anilbeesetti.nextplayer

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsTopView
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.VideoGridItem
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.VideoListItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MediaTitleLineBreakTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val title = "悬案.Unsettled.Case.S01E02.2026.2160p.WEB-DL.H265"
    private val video = Video.sample.copy(nameWithExtension = "$title.mp4")
    private val preferences = ApplicationPreferences(
        showExtensionField = false,
        showThumbnailField = false,
    )

    @Test
    fun listTitleDoesNotIsolateChinesePrefix() = assertTitleWraps {
        VideoListItem(
            modifier = Modifier.requiredWidth(360.dp),
            video = video,
            isRecentlyPlayedVideo = false,
            preferences = preferences,
        )
    }

    @Test
    fun gridTitleDoesNotIsolateChinesePrefix() = assertTitleWraps {
        VideoGridItem(
            modifier = Modifier.requiredWidth(180.dp),
            video = video,
            isRecentlyPlayedVideo = false,
            preferences = preferences,
        )
    }

    @Test
    fun playerTitleDoesNotIsolateChinesePrefix() = assertTitleWraps {
        ControlsTopView(
            modifier = Modifier.requiredWidth(400.dp),
            title = title,
            videoDecoderMode = null,
            inlineActionCount = 0,
            onBackClick = {},
        )
    }

    @Test
    fun listTitlesKeepFilenamePrefixesTogether() {
        val filenames = listOf(
            reportedFilename,
            "悬案.Unsettled.Case.S01E01.2026.2160p.WEB-DL.H265.mkv",
            "疾風勁草.Clandestine.Mission.S01E01.2026.2160p.WEB-DL.H265.mkv",
            "東京の物語.Tokyo.Story.S01E01.2026.2160p.WEB-DL.mkv",
            koreanFilename,
            "رحلةالقاهرة.Cairo.Journey.S01E01.2026.2160p.mkv",
            "Путешествие.Travel.Documentary.2026.2160p.WEB-DL.mkv",
            "Café.Paris.Documentary.S01E01.2026.2160p.mkv",
            "การเดินทาง.Journey.Documentary.S01E01.2026.2160p.mkv",
            "दिल्लीकीयात्रा.Delhi.Journey.S01E01.2026.2160p.mkv",
            "The.Long.Journey.S01E01.2026.2160p.WEB-DL.mkv",
        )
        composeRule.setContent {
            NextPlayerTheme {
                Box {
                    filenames.forEach { filename ->
                        VideoListItem(
                            modifier = Modifier.requiredWidth(
                                if (filename == reportedFilename) 380.dp else 360.dp,
                            ),
                            video = Video.sample.copy(nameWithExtension = filename),
                            isRecentlyPlayedVideo = false,
                            preferences = preferences.copy(showExtensionField = true),
                        )
                    }
                }
            }
        }

        filenames.forEach(::assertFilenamePrefixOnFirstLine)
    }

    @Test
    fun narrowGridTitlesKeepPrefixesBeforeLettersAndNumbersTogether() {
        val videos = listOf(
            reportedFilename,
            koreanFilename,
        ).map { Video.sample.copy(nameWithExtension = it) }
        composeRule.setContent {
            NextPlayerTheme {
                Box {
                    videos.forEach { video ->
                        VideoGridItem(
                            modifier = Modifier.requiredWidth(130.dp),
                            video = video,
                            isRecentlyPlayedVideo = false,
                            preferences = preferences,
                        )
                    }
                }
            }
        }

        videos.forEach { assertFilenamePrefixOnFirstLine(it.displayName) }
    }

    private fun assertFilenamePrefixOnFirstLine(filename: String) {
        val layout = titleLayout(filename)
        val firstLine = layout.visibleFirstLine()
        val prefix = filename.substringBefore('.') + "."
        assertEquals(
            2,
            layout.lineCount,
        )
        assertTrue(
            "First line of $filename was $firstLine",
            firstLine.startsWith(prefix),
        )
        assertEquals(
            filename,
            layout.layoutInput.text.text.replace(
                "\u200B",
                "",
            ),
        )
    }

    private fun assertTitleWraps(content: @Composable () -> Unit) {
        composeRule.setContent { NextPlayerTheme { content() } }
        val layout = titleLayout(title)
        assertEquals(
            2,
            layout.lineCount,
        )
        val firstLine = layout.visibleFirstLine()
        assertTrue(
            "First line only contains the prefix: $firstLine",
            firstLine.length > "悬案.".length,
        )
        assertEquals(
            title,
            layout.layoutInput.text.text.replace(
                "\u200B",
                "",
            ),
        )
    }

    private fun titleLayout(title: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(
            title,
            useUnmergedTree = true,
        )
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    private fun TextLayoutResult.visibleFirstLine(): String = layoutInput.text.text
        .take(
            getLineEnd(
                lineIndex = 0,
                visibleEnd = true,
            ),
        )
        .replace(
            "\u200B",
            "",
        )

    private companion object {
        const val koreanFilename = "서울의봄.12.12.The.Day.2023.2160p.WEB-DL.mkv"
        const val reportedFilename =
            "疾风劲草.Clandestine.Mission.S01E01.2026.2160p.WEB-DL.H265.AAC-ColorWEB.mkv"
    }
}
