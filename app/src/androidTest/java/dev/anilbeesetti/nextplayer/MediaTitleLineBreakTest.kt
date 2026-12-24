package dev.anilbeesetti.nextplayer

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.VideoTitleEllipsis
import dev.anilbeesetti.nextplayer.core.model.VideoTitleLineLimit
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsTopView
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.FolderItem
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.VideoGridItem
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.VideoListItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private val longTitle = "Opening 👩‍💻 " + "Another scene ".repeat(18) + "Final scene.mp4"
    private val longVideo = Video.sample.copy(nameWithExtension = longTitle)
    private val longTitlePreferences = preferences.copy(
        showExtensionField = true,
        showPathField = false,
    )

    @Test
    fun listTitleSupportsOneFiveAndFullLength() {
        val limit = mutableStateOf(VideoTitleLineLimit.ONE)
        composeRule.setContent {
            NextPlayerTheme {
                VideoListItem(
                    modifier = Modifier.requiredWidth(280.dp),
                    video = longVideo,
                    isRecentlyPlayedVideo = false,
                    preferences = longTitlePreferences.copy(videoTitleLineLimit = limit.value),
                )
            }
        }
        assertEquals(
            1,
            titleLayout(longTitle).lineCount,
        )

        composeRule.runOnIdle { limit.value = VideoTitleLineLimit.FIVE }
        assertEquals(
            5,
            titleLayout(longTitle).lineCount,
        )

        composeRule.runOnIdle { limit.value = VideoTitleLineLimit.FULL }
        val full = titleLayout(longTitle)
        assertTrue(full.lineCount > 5)
        assertFalse(full.hasVisualOverflow)
    }

    @Test
    fun gridTitlesSupportStartAndMiddleEllipsisAndKeepRowHeightsAligned() {
        val ellipsis = mutableStateOf(VideoTitleEllipsis.START)
        composeRule.setContent {
            NextPlayerTheme {
                val gridPreferences = longTitlePreferences.copy(
                    videoTitleLineLimit = VideoTitleLineLimit.THREE,
                    videoTitleEllipsis = ellipsis.value,
                )
                Row(Modifier.requiredWidth(340.dp).height(IntrinsicSize.Min)) {
                    VideoGridItem(
                        modifier = Modifier.weight(1f).fillMaxHeight().testTag("long"),
                        video = longVideo,
                        isRecentlyPlayedVideo = false,
                        preferences = gridPreferences,
                    )
                    VideoGridItem(
                        modifier = Modifier.weight(1f).fillMaxHeight().testTag("short"),
                        video = longVideo.copy(nameWithExtension = "Short.mp4"),
                        isRecentlyPlayedVideo = false,
                        preferences = gridPreferences,
                    )
                }
            }
        }

        val start = titleLayout(longTitle)
        assertTrue(start.lineCount in 2..3)
        assertTrue(start.layoutInput.text.text.startsWith("…"))
        assertTrue(start.layoutInput.text.text.endsWith("Final scene.mp4"))
        assertFalse(start.hasVisualOverflow)

        composeRule.runOnIdle { ellipsis.value = VideoTitleEllipsis.MIDDLE }
        val middle = titleLayout(longTitle)
        assertTrue(middle.lineCount in 2..3)
        assertTrue(middle.layoutInput.text.text.startsWith("Opening 👩‍💻"))
        assertTrue(middle.layoutInput.text.text.contains("…"))
        assertTrue(middle.layoutInput.text.text.endsWith("Final scene.mp4"))
        assertFalse(middle.hasVisualOverflow)

        assertEquals(
            composeRule.onNodeWithTag("long").fetchSemanticsNode().boundsInRoot.height,
            composeRule.onNodeWithTag("short").fetchSemanticsNode().boundsInRoot.height,
        )
    }

    @Test
    fun folderTitlesUseTheSelectedLineLimitInListAndGrid() {
        val layout = mutableStateOf(MediaLayoutMode.LIST)
        val lineLimit = mutableStateOf(VideoTitleLineLimit.ONE)
        composeRule.setContent {
            NextPlayerTheme {
                FolderItem(
                    modifier = Modifier.requiredWidth(260.dp),
                    folder = Folder.sample.copy(name = longTitle),
                    isRecentlyPlayedFolder = false,
                    preferences = longTitlePreferences.copy(
                        mediaLayoutMode = layout.value,
                        videoTitleLineLimit = lineLimit.value,
                    ),
                )
            }
        }
        assertEquals(
            1,
            titleLayout(longTitle).lineCount,
        )

        composeRule.runOnIdle { layout.value = MediaLayoutMode.GRID }
        assertEquals(
            1,
            titleLayout(longTitle).lineCount,
        )

        composeRule.runOnIdle { lineLimit.value = VideoTitleLineLimit.FULL }
        val full = titleLayout(longTitle)
        assertTrue(full.lineCount > 2)
        assertFalse(full.hasVisualOverflow)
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
        val renderedTitle = layout.layoutInput.text.text
        val firstLine = renderedTitle.take(layout.getLineEnd(lineIndex = 0))
            .filterNot { it == '\u200B' }
        assertTrue(
            "First line only contains the prefix: $firstLine",
            firstLine.length > "悬案.".length,
        )
        assertEquals(
            title,
            renderedTitle.filterNot { it == '\u200B' },
        )
    }

    private fun titleLayout(title: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(
            text = title,
            useUnmergedTree = true,
        ).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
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
