package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util.getStringForTime
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import androidx.media3.ui.compose.state.rememberProgressStateWithTickInterval
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.bottomControlPainter
import dev.anilbeesetti.nextplayer.core.ui.components.labelRes
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.LocalControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.buttons.LocalPlayerButtonGroup
import dev.anilbeesetti.nextplayer.feature.player.buttons.LoopButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlaybackSkipButtonSize
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlaybackSpeedButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButtonBlackAlpha
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButtonGroup
import dev.anilbeesetti.nextplayer.feature.player.buttons.RotateButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.ShuffleButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.materialColors
import dev.anilbeesetti.nextplayer.feature.player.state.ChaptersState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberChaptersState
import dev.anilbeesetti.nextplayer.feature.player.ui.PlayerMenuAction
import dev.anilbeesetti.nextplayer.feature.player.ui.preview.rememberPreviewPlayer
import dev.anilbeesetti.nextplayer.feature.player.ui.titleOrDefault

private const val MILLISECONDS_PER_SECOND = 1_000L

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ControlsBottomView(
    modifier: Modifier = Modifier,
    player: Player?,
    progressState: ProgressStateWithTickInterval,
    chaptersState: ChaptersState,
    controlsAlignment: Alignment.Horizontal,
    utilityButton: @Composable (BottomControlAction) -> Unit,
    isPipSupported: Boolean,
    showRemainingTime: Boolean,
    onToggleTimeDisplay: () -> Unit,
    onChaptersClick: () -> Unit,
    onPlaybackSpeedClick: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekEnd: () -> Unit,
    resumePrompt: @Composable (() -> Unit)? = null,
    controlsVisible: Boolean = true,
    bottomTransport: (@Composable () -> Unit)? = null,
    showRemainingTimeAtEnd: Boolean = false,
    onToggleDurationDisplay: () -> Unit = {},
    playbackControlsEnabled: Boolean = true,
    showShortcuts: Boolean = true,
    shortcutButtons: List<PlayerMenuAction>? = null,
    pinnedControls: Set<BottomControlAction> = emptySet(),
) {
    val controlsPadding = playerControlsInsets.asPaddingValues()
    val context = LocalContext.current
    val isTv = remember { context.isTelevision }
    val timeButtonFocusRequester = remember { FocusRequester() }
    val promptGap = if (resumePrompt != null) 6.dp else 0.dp
    BoxWithConstraints(modifier = modifier) {
        val useCompactControls = centeredControlsAreCompact(
            maxWidth,
            isTv,
        )
        Column(
            modifier = Modifier
                .padding(controlsPadding.copy(top = 0.dp))
                .padding(horizontal = BottomControlsHorizontalPadding)
                .padding(top = 16.dp)
                .padding(
                    bottom =
                        8.dp.takeIf { controlsPadding.calculateBottomPadding() == 0.dp } ?: 0.dp,
                ),
        ) {
            Row(
                modifier = Modifier
                    .focusProperties {
                        if (controlsVisible && bottomTransport == null) {
                            onEnter = { timeButtonFocusRequester.requestFocus() }
                        }
                    }
                    .focusGroup(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(weight = 1f),
                ) {
                    AnimatedContent(
                        targetState = resumePrompt,
                        contentKey = { it != null },
                        transitionSpec = {
                            fadeIn().togetherWith(fadeOut()).using(null)
                        },
                        label = "Resume prompt",
                    ) { prompt ->
                        prompt?.invoke()
                    }
                    BottomControlVisibility(
                        visible = controlsVisible && bottomTransport == null,
                        movePrompt = resumePrompt != null,
                    ) {
                        Row(
                            modifier = Modifier.padding(top = promptGap),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PlayerTimeButton(
                                modifier = Modifier.focusRequester(timeButtonFocusRequester),
                                progressState = progressState,
                                showRemainingTime = showRemainingTime,
                                onToggleTimeDisplay = onToggleTimeDisplay,
                                label = TimeButtonLabel.COMBINED,
                            )

                            if (chaptersState.chapters.isNotEmpty()) {
                                PlayerButton(
                                    modifier = Modifier.weight(
                                        weight = 1f,
                                        fill = false,
                                    ),
                                    onClick = onChaptersClick,
                                    materialYouColors = PlayerButtonGroup.TIMELINE.materialColors(),
                                    containerColor = PlayerButtonBlackAlpha,
                                    keepPillShape = true,
                                    contentPadding = PaddingValues(
                                        vertical = 1.dp,
                                        horizontal = 8.dp,
                                    ).copy(end = 2.dp),
                                ) {
                                    Row(
                                        modifier = Modifier,
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text =
                                                chaptersState.chapters.getOrNull(
                                                    chaptersState.currentChapterIndex,
                                                )
                                                    ?.titleOrDefault(
                                                        chaptersState.currentChapterIndex,
                                                    )
                                                    ?: stringResource(R.string.chapters),
                                            modifier = Modifier.weight(
                                                weight = 1f,
                                                fill = false,
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!useCompactControls && bottomTransport == null) {
                    BottomControlVisibility(
                        visible = controlsVisible,
                        movePrompt = resumePrompt != null,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CompositionLocalProvider(
                                LocalPlayerButtonGroup provides PlayerButtonGroup.SHORTCUTS,
                            ) {
                                if (BottomControlAction.SPEED !in pinnedControls) {
                                    PlaybackSpeedButton(
                                        player = player,
                                        onClick = onPlaybackSpeedClick,
                                    )
                                }

                                if (!isTv && BottomControlAction.ROTATION !in pinnedControls) {
                                    RotateButton()
                                }
                            }
                        }
                    }
                }
            }
            BottomControlVisibility(
                visible = controlsVisible,
                movePrompt = resumePrompt != null,
            ) {
                Column(
                    modifier = Modifier.padding(
                        top = if (bottomTransport != null) 4.dp + promptGap else 4.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val seekbar: @Composable (Modifier) -> Unit = { seekbarModifier ->
                        PlayerSeekbar(
                            modifier = seekbarModifier,
                            position = progressState.currentPositionMs.toFloat(),
                            duration = progressState.durationMs.toFloat(),
                            chapters = chaptersState.chapters,
                            onSeek = { onSeek(it.toLong()) },
                            onSeekFinished = { onSeekEnd() },
                            enabled = playbackControlsEnabled,
                        )
                    }
                    if (bottomTransport != null) {
                        CompositionLocalProvider(
                            LocalLayoutDirection provides LayoutDirection.Ltr,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PlayerTimeButton(
                                    progressState = progressState,
                                    showRemainingTime = showRemainingTime,
                                    onToggleTimeDisplay = onToggleTimeDisplay,
                                    label = TimeButtonLabel.POSITION,
                                    enabled = playbackControlsEnabled,
                                )
                                seekbar(Modifier.weight(1f))
                                PlayerTimeButton(
                                    progressState = progressState,
                                    showRemainingTime = showRemainingTimeAtEnd,
                                    onToggleTimeDisplay = onToggleDurationDisplay,
                                    label = TimeButtonLabel.DURATION,
                                    enabled = playbackControlsEnabled,
                                )
                            }
                        }
                        bottomTransport()
                    } else {
                        seekbar(Modifier)
                        if (shortcutButtons?.isNotEmpty() ?: showShortcuts) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(state = rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(
                                    8.dp,
                                    alignment = controlsAlignment,
                                ),
                            ) {
                                CompositionLocalProvider(
                                    LocalPlayerButtonGroup provides PlayerButtonGroup.UTILITIES,
                                ) {
                                    if (shortcutButtons != null) {
                                        shortcutButtons.forEach { action ->
                                            key(action.id) { action.button() }
                                        }
                                    } else {
                                        centeredShortcutActions(
                                            isPipSupported,
                                            useCompactControls,
                                        ).forEach { action ->
                                            when (action) {
                                                BottomControlAction.REPEAT -> LoopButton(
                                                    player = player,
                                                )

                                                BottomControlAction.SHUFFLE -> ShuffleButton(
                                                    player = player,
                                                )

                                                BottomControlAction.SPEED -> PlaybackSpeedButton(
                                                    player = player,
                                                    onClick = onPlaybackSpeedClick,
                                                    useBottomRowStyle = true,
                                                )

                                                BottomControlAction.ROTATION -> RotateButton(
                                                    useBottomRowStyle = true,
                                                )

                                                else -> utilityButton(action)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PlayerTimeButton(
    progressState: ProgressStateWithTickInterval,
    showRemainingTime: Boolean,
    onToggleTimeDisplay: () -> Unit,
    label: TimeButtonLabel,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val controlsVisibilityState = LocalControlsVisibilityState.current
    PlayerButton(
        modifier = modifier,
        enabled = enabled,
        onClick = {
            onToggleTimeDisplay()
            controlsVisibilityState?.showControls()
        },
        materialYouColors = PlayerButtonGroup.TIMELINE.materialColors(),
        containerColor = PlayerButtonBlackAlpha,
        keepPillShape = true,
        contentPadding = PaddingValues(
            horizontal = 8.dp,
            vertical = 1.dp,
        ),
    ) {
        val timeTextPositionMs by remember(progressState) {
            derivedStateOf {
                val wholeSeconds = progressState.currentPositionMs / MILLISECONDS_PER_SECOND
                wholeSeconds * MILLISECONDS_PER_SECOND
            }
        }
        val durationMs = progressState.durationMs
        val timeText = getStringForTime(
            when {
                !showRemainingTime && label == TimeButtonLabel.DURATION -> durationMs
                !showRemainingTime -> timeTextPositionMs
                durationMs == C.TIME_UNSET -> C.TIME_UNSET
                else -> timeTextPositionMs - durationMs
            },
        )
        Text(
            text = if (label == TimeButtonLabel.COMBINED) {
                "$timeText / ${getStringForTime(durationMs)}"
            } else {
                timeText
            },
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
    }
}

private enum class TimeButtonLabel {
    POSITION,
    DURATION,
    COMBINED,
}

internal val BottomControlsHorizontalPadding = 16.dp
internal val BottomTransportSpacing = 16.dp
internal val BottomPlayPauseSize = 56.dp
internal val BottomUtilityButtonWidth = 40.dp
private val UtilityButtonGap = 8.dp
private val BottomTransportButtonWidths = PlaybackSkipButtonSize * 2 + BottomPlayPauseSize

internal fun centeredControlsAreCompact(width: Dp, isTv: Boolean): Boolean = width < 600.dp && !isTv

internal fun centeredShortcutActions(
    isPipSupported: Boolean,
    useCompactControls: Boolean,
): List<BottomControlAction> = buildList {
    add(BottomControlAction.LOCK)
    add(BottomControlAction.ZOOM)
    if (isPipSupported) add(BottomControlAction.PIP)
    add(BottomControlAction.BACKGROUND_PLAY)
    add(BottomControlAction.REPEAT)
    add(BottomControlAction.SHUFFLE)
    if (useCompactControls) {
        add(BottomControlAction.SPEED)
        add(BottomControlAction.ROTATION)
    }
}

@Composable
internal fun bottomActionPlacement(width: Dp): BottomActionPlacement {
    val padding = playerControlsInsets.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val availableWidth = width - padding.calculateLeftPadding(direction) -
        padding.calculateRightPadding(direction) - BottomControlsHorizontalPadding * 2
    return BottomActionPlacement.forWidth(availableWidth)
}

internal enum class BottomActionPlacement(
    val keepInnerActions: Boolean,
    val keepOuterActions: Boolean,
    val transportInset: Dp,
) {
    ALL(
        true,
        true,
        (BottomUtilityButtonWidth + UtilityButtonGap) * 2,
    ),
    OUTER_ONLY(
        false,
        true,
        BottomUtilityButtonWidth + UtilityButtonGap,
    ),
    TRANSPORT_ONLY(
        false,
        false,
        0.dp,
    ),
    ;

    val slotsPerSide: Int
        get() = when (this) {
            ALL -> 2
            OUTER_ONLY -> 1
            TRANSPORT_ONLY -> 0
        }

    companion object {
        fun forWidth(width: Dp): BottomActionPlacement {
            val transportWidth = BottomTransportButtonWidths + BottomTransportSpacing * 2
            return entries.firstOrNull { width >= transportWidth + it.transportInset * 2 }
                ?: TRANSPORT_ONLY
        }
    }
}

@Composable
internal fun BottomTransportRow(
    beforePlayback: List<BottomControlAction?>,
    afterPlayback: List<BottomControlAction?>,
    slotContent: @Composable (BottomControlsArea, Int, BottomControlAction?) -> Unit,
    transport: @Composable (Modifier) -> Unit,
) {
    val transportInset = (BottomUtilityButtonWidth + UtilityButtonGap) *
        maxOf(
            beforePlayback.size,
            afterPlayback.size,
        )
    Box(Modifier.fillMaxWidth().heightIn(min = BottomPlayPauseSize)) {
        Row(
            modifier = Modifier.align(Alignment.CenterStart),
            horizontalArrangement = Arrangement.spacedBy(UtilityButtonGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalPlayerButtonGroup provides PlayerButtonGroup.UTILITIES) {
                for ((index, action) in beforePlayback.withIndex()) {
                    key(
                        index,
                        action,
                    ) {
                        slotContent(
                            BottomControlsArea.BEFORE_PLAYBACK,
                            index,
                            action,
                        )
                    }
                }
            }
        }
        transport(Modifier.align(Alignment.Center).padding(horizontal = transportInset))
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(UtilityButtonGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalPlayerButtonGroup provides PlayerButtonGroup.UTILITIES) {
                for ((index, action) in afterPlayback.withIndex()) {
                    key(
                        index,
                        action,
                    ) {
                        slotContent(
                            BottomControlsArea.AFTER_PLAYBACK,
                            index,
                            action,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlayerActionButton(
    icon: Painter,
    onClick: () -> Unit,
    @StringRes label: Int? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    PlayerButton(
        enabled = enabled,
        onClick = onClick,
        onLongClick = onLongClick,
        useBottomRowStyle = true,
    ) {
        Icon(
            painter = icon,
            contentDescription = label?.let { stringResource(it) },
        )
    }
}

@Composable
private fun BottomControlVisibility(
    visible: Boolean,
    movePrompt: Boolean,
    content: @Composable () -> Unit,
) {
    val expand = if (movePrompt) {
        expandVertically(expandFrom = Alignment.Top)
    } else {
        EnterTransition.None
    }
    val shrink = if (movePrompt) {
        shrinkVertically(shrinkTowards = Alignment.Top)
    } else {
        ExitTransition.None
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expand,
        exit = fadeOut() + shrink,
    ) {
        content()
    }
}

@OptIn(UnstableApi::class)
@Preview
@Composable
private fun ControlsBottomViewPreview() {
    val player = rememberPreviewPlayer()
    val progressState = rememberProgressStateWithTickInterval(player = player)
    NextPlayerTheme(darkTheme = true) {
        Surface {
            ControlsBottomView(
                player = player,
                progressState = progressState,
                chaptersState = rememberChaptersState(
                    player = player,
                    progressState = progressState,
                ),
                controlsAlignment = Alignment.Start,
                utilityButton = { action ->
                    PlayerActionButton(
                        icon = bottomControlPainter(action),
                        label = action.labelRes,
                        onClick = {},
                    )
                },
                isPipSupported = true,
                showRemainingTime = false,
                onToggleTimeDisplay = {},
                onChaptersClick = {},
                onPlaybackSpeedClick = {},
                onSeek = {},
                onSeekEnd = {},
            )
        }
    }
}
