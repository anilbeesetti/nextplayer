package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.media3.extractor.metadata.Chapter
import dev.anilbeesetti.nextplayer.core.model.PlayerControlBackground
import dev.anilbeesetti.nextplayer.core.model.SeekbarStyle
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.LocalPlayerControlBackground
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayerSeekbarTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun allStylesFollowPlaybackPositionAndDurationChanges() {
        var position by mutableFloatStateOf(0f)
        var duration by mutableFloatStateOf(0f)
        var materialControls by mutableStateOf(false)
        var style by mutableStateOf<SeekbarStyle?>(null)
        composeRule.setContent {
            NextPlayerTheme {
                CompositionLocalProvider(
                    LocalPlayerControlBackground provides
                        PlayerControlBackground.fromLegacy(materialControls),
                ) {
                    PlayerSeekbar(
                        position = position,
                        duration = duration,
                        chapters = emptyList(),
                        onSeek = {},
                        onSeekFinished = {},
                        style = style,
                    )
                }
            }
        }

        val slider = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
        )
        val configurations = listOf(
            false to null,
            true to null,
        ) +
            SeekbarStyle.entries.map { true to it }
        for ((material, selectedStyle) in configurations) {
            composeRule.runOnIdle {
                materialControls = material
                style = selectedStyle
                position = 0f
                duration = 0f
            }
            slider.assertExists()
            composeRule.runOnIdle {
                duration = 1_000f
                position = 400f
            }
            slider.assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ProgressBarRangeInfo,
                    ProgressBarRangeInfo(
                        current = 400f,
                        range = 0f..1_000f,
                    ),
                ),
            )
            composeRule.runOnIdle { position = 700f }
            slider.assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ProgressBarRangeInfo,
                    ProgressBarRangeInfo(
                        current = 700f,
                        range = 0f..1_000f,
                    ),
                ),
            )
        }
    }

    @Test
    fun allStylesTickOnlyWhenScrubbingAcrossChapters() {
        val ticks = mutableListOf<HapticFeedbackType>()
        val haptics = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                ticks += hapticFeedbackType
            }
        }
        var position by mutableFloatStateOf(value = 100f)
        var materialControls by mutableStateOf(value = false)
        var style by mutableStateOf<SeekbarStyle?>(null)
        var chapters by mutableStateOf(
            listOf(
                0L,
                400L,
                700L,
            ).map { Chapter.Builder().setStartTimeMs(it).build() },
        )
        composeRule.setContent {
            NextPlayerTheme {
                CompositionLocalProvider(
                    LocalHapticFeedback provides haptics,
                    LocalPlayerControlBackground provides
                        PlayerControlBackground.fromLegacy(materialControls),
                ) {
                    PlayerSeekbar(
                        position = position,
                        duration = 1_000f,
                        chapters = chapters,
                        onSeek = { position = it },
                        onSeekFinished = {},
                        style = style,
                    )
                }
            }
        }

        val slider = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
        )
        val configurations = listOf(
            false to null,
            true to null,
        ) +
            SeekbarStyle.entries.map { true to it }
        for ((material, selectedStyle) in configurations) {
            composeRule.runOnIdle {
                materialControls = material
                style = selectedStyle
                position = 100f
                ticks.clear()
            }
            slider.performTouchInput {
                down(
                    position = Offset(
                        x = width * 0.1f,
                        y = centerY,
                    ),
                )
                moveTo(
                    position = Offset(
                        x = width * 0.2f,
                        y = centerY,
                    ),
                )
            }
            composeRule.runOnIdle {
                assertEquals(
                    0,
                    ticks.size,
                )
            }
            slider.performTouchInput {
                moveTo(
                    position = Offset(
                        x = width * 0.5f,
                        y = centerY,
                    ),
                )
            }
            composeRule.runOnIdle {
                assertEquals(
                    listOf(HapticFeedbackType.SegmentTick),
                    ticks,
                )
            }
            slider.performTouchInput {
                moveTo(
                    position = Offset(
                        x = width * 0.6f,
                        y = centerY,
                    ),
                )
            }
            composeRule.runOnIdle {
                assertEquals(
                    1,
                    ticks.size,
                )
            }
            slider.performTouchInput {
                moveTo(
                    position = Offset(
                        x = width * 0.2f,
                        y = centerY,
                    ),
                )
                up()
            }
            composeRule.runOnIdle {
                assertEquals(
                    2,
                    ticks.size,
                )
                position = 800f
            }
            composeRule.waitForIdle()
            composeRule.runOnIdle {
                assertEquals(
                    2,
                    ticks.size,
                )
            }
            slider.performTouchInput {
                down(
                    position = Offset(
                        x = width * 0.8f,
                        y = centerY,
                    ),
                )
                moveTo(
                    position = Offset(
                        x = width * 0.9f,
                        y = centerY,
                    ),
                )
                up()
            }
            composeRule.runOnIdle {
                assertEquals(
                    2,
                    ticks.size,
                )
            }
        }

        composeRule.runOnIdle {
            chapters = emptyList()
            ticks.clear()
        }
        slider.performTouchInput {
            down(
                position = Offset(
                    x = width * 0.9f,
                    y = centerY,
                ),
            )
            moveTo(
                position = Offset(
                    x = width * 0.1f,
                    y = centerY,
                ),
            )
            up()
        }
        composeRule.runOnIdle {
            assertEquals(
                0,
                ticks.size,
            )
        }
    }
}
