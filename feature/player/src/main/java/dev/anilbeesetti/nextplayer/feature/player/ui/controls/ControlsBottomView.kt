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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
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
import dev.anilbeesetti.nextplayer.feature.player.ui.preview.rememberPreviewPlayer
import dev.anilbeesetti.nextplayer.feature.player.ui.titleOrDefault

private const val MILLISECONDS_PER_SECOND = 1_000L
internal val PlayerTimeButtonPadding = PaddingValues(
    horizontal = 8.dp,
    vertical = 1.dp,
)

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
    seekbarLayout: SeekbarLayout = if (bottomTransport ==
        null
    ) {
        SeekbarLayout.TIME_ABOVE
    } else {
        SeekbarLayout.TIME_ON_SIDES
    },
    timeButtonSlot: (@Composable (TimeButtonLabel, @Composable () -> Unit) -> Unit)? = null,
    aboveSeekbarActions: (@Composable () -> Unit)? = null,
) {
    val timeOnSides = seekbarLayout == SeekbarLayout.TIME_ON_SIDES
    val controlsPadding = playerControlsInsets.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val context = LocalContext.current
    val isTv = remember { context.isTelevision }
    val timeButtonFocusRequester = remember { FocusRequester() }
    val promptGap = if (resumePrompt != null) 6.dp else 0.dp
    BoxWithConstraints(modifier = modifier) {
        val useCompactControls = maxWidth < 600.dp && !isTv
        val timelineWidth = maxWidth -
            controlsPadding.calculateLeftPadding(direction) -
            controlsPadding.calculateRightPadding(direction) -
            BottomControlsHorizontalPadding * 2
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
                        if (controlsVisible && !timeOnSides && timeButtonSlot == null) {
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
                        visible = controlsVisible && (!timeOnSides || bottomTransport == null),
                        movePrompt = resumePrompt != null,
                    ) {
                        Row(
                            modifier = Modifier.padding(top = promptGap),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!timeOnSides) {
                                PlayerTimeButton(
                                    modifier = Modifier.focusRequester(timeButtonFocusRequester),
                                    progressState = progressState,
                                    showRemainingTime = showRemainingTime,
                                    onToggleTimeDisplay = onToggleTimeDisplay,
                                    label = TimeButtonLabel.COMBINED,
                                    enabled = playbackControlsEnabled,
                                    editorSlot = timeButtonSlot,
                                )
                            }

                            if ((!timeOnSides || bottomTransport == null) &&
                                chaptersState.chapters.isNotEmpty()
                            ) {
                                PlayerButton(
                                    modifier = Modifier.weight(
                                        weight = 1f,
                                        fill = false,
                                    ),
                                    onClick = onChaptersClick,
                                    enabled = playbackControlsEnabled,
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

                if ((!useCompactControls && bottomTransport == null) ||
                    (!timeOnSides && aboveSeekbarActions != null)
                ) {
                    BottomControlVisibility(
                        visible = controlsVisible,
                        movePrompt = resumePrompt != null,
                    ) {
                        Row(
                            modifier = if (aboveSeekbarActions != null) {
                                Modifier.widthIn(max = (timelineWidth * 0.6f).coerceAtLeast(0.dp))
                                    .horizontalScroll(rememberScrollState())
                            } else {
                                Modifier
                            },
                            horizontalArrangement = Arrangement.spacedBy(
                                if (bottomTransport == null) 16.dp else 4.dp,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CompositionLocalProvider(
                                LocalPlayerButtonGroup provides PlayerButtonGroup.SHORTCUTS,
                            ) {
                                if (aboveSeekbarActions != null) {
                                    aboveSeekbarActions()
                                } else {
                                    PlaybackSpeedButton(
                                        player = player,
                                        onClick = onPlaybackSpeedClick,
                                    )
                                    if (!isTv) RotateButton()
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
                        top = if (bottomTransport != null &&
                            timeOnSides
                        ) {
                            4.dp + promptGap
                        } else {
                            4.dp
                        },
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
                    if (timeOnSides) {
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
                                    editorSlot = timeButtonSlot,
                                )
                                seekbar(Modifier.weight(1f))
                                PlayerTimeButton(
                                    progressState = progressState,
                                    showRemainingTime = showRemainingTimeAtEnd,
                                    onToggleTimeDisplay = onToggleDurationDisplay,
                                    label = TimeButtonLabel.DURATION,
                                    enabled = playbackControlsEnabled,
                                    editorSlot = timeButtonSlot,
                                )
                            }
                        }
                    } else {
                        seekbar(Modifier)
                    }
                    if (bottomTransport != null) {
                        bottomTransport()
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .horizontalScroll(state = rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(
                                8.dp,
                                controlsAlignment,
                            ),
                        ) {
                            CompositionLocalProvider(
                                LocalPlayerButtonGroup provides PlayerButtonGroup.UTILITIES,
                            ) {
                                utilityButton(BottomControlAction.LOCK)
                                utilityButton(BottomControlAction.ZOOM)
                                if (isPipSupported) utilityButton(BottomControlAction.PIP)
                                utilityButton(BottomControlAction.BACKGROUND_PLAY)
                                LoopButton(player = player)
                                ShuffleButton(player = player)
                                if (useCompactControls) {
                                    PlaybackSpeedButton(
                                        player = player,
                                        onClick = onPlaybackSpeedClick,
                                        useBottomRowStyle = true,
                                    )
                                    RotateButton(useBottomRowStyle = true)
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
    editorSlot: (@Composable (TimeButtonLabel, @Composable () -> Unit) -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        PlayerTimeText(
            progressState,
            showRemainingTime,
            label,
        )
    }
    if (editorSlot != null) {
        editorSlot(
            label,
            content,
        )
        return
    }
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
        contentPadding = PlayerTimeButtonPadding,
    ) {
        content()
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PlayerTimeText(
    progressState: ProgressStateWithTickInterval,
    showRemainingTime: Boolean,
    label: TimeButtonLabel,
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

internal enum class TimeButtonLabel {
    POSITION,
    DURATION,
    COMBINED,
}

internal val BottomControlsHorizontalPadding = 16.dp
internal val BottomTransportSpacing = 16.dp
internal val BottomPlayPauseSize = 56.dp
internal val BottomUtilityButtonWidth = 40.dp
private val UtilityButtonGap = 8.dp
internal val BottomTransportWidth =
    PlaybackSkipButtonSize * 2 + BottomPlayPauseSize + BottomTransportSpacing * 2

@Composable
internal fun bottomControlsAvailableWidth(width: Dp): Dp {
    val padding = playerControlsInsets.asPaddingValues()
    val direction = LocalLayoutDirection.current
    return width - padding.calculateLeftPadding(direction) -
        padding.calculateRightPadding(direction) - BottomControlsHorizontalPadding * 2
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
        fun forWidth(width: Dp): BottomActionPlacement = entries.firstOrNull {
            width >= BottomTransportWidth + it.transportInset * 2
        }
            ?: TRANSPORT_ONLY
    }
}

internal data class BottomUtilityPlacement<T>(
    val before: List<T>,
    val after: List<T>,
    val overflow: List<T> = emptyList(),
)

internal fun <T> placeBottomUtilities(
    width: Dp,
    playbackPosition: PlaybackControlsPosition,
    before: List<T>,
    after: List<T>,
    bottomCenter: List<T>,
    isAssigned: (T) -> Boolean = { true },
): BottomUtilityPlacement<T> {
    val slotWidth = BottomUtilityButtonWidth + UtilityButtonGap
    if (playbackPosition != PlaybackControlsPosition.BOTTOM) {
        val isCentered = playbackPosition == PlaybackControlsPosition.CENTER
        val reservedWidth = if (isCentered) 0.dp else BottomTransportWidth
        val capacity = ((width - reservedWidth) / slotWidth).toInt().coerceAtLeast(0)
        val (assigned, empty) = (before + after + bottomCenter.takeIf { isCentered }.orEmpty())
            .partition(isAssigned)
        val utilities = assigned + empty
        val shown = utilities.take(capacity)
        return BottomUtilityPlacement(
            before = if (playbackPosition == PlaybackControlsPosition.START) emptyList() else shown,
            after = if (playbackPosition == PlaybackControlsPosition.START) shown else emptyList(),
            overflow = utilities.drop(capacity) + bottomCenter.takeUnless { isCentered }.orEmpty(),
        )
    }

    val slotsPerSide = BottomActionPlacement.forWidth(width).slotsPerSide
    return BottomUtilityPlacement(
        before = before.take(slotsPerSide),
        after = after.takeLast(slotsPerSide),
        overflow = before.drop(slotsPerSide) + after.dropLast(slotsPerSide) + bottomCenter,
    )
}

@Composable
internal fun <T> BottomTransportRow(
    utilities: BottomUtilityPlacement<T>,
    playbackPosition: PlaybackControlsPosition,
    slotContent: @Composable (T) -> Unit,
    transport: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val slotWidth = BottomUtilityButtonWidth + UtilityButtonGap
    val startInset = slotWidth * utilities.before.size
    val endInset = slotWidth * utilities.after.size
    val centerInset = maxOf(
        startInset,
        endInset,
    )
    val alignToSide = playbackPosition == PlaybackControlsPosition.START ||
        playbackPosition == PlaybackControlsPosition.END
    val rowModifier = if (playbackPosition == PlaybackControlsPosition.CENTER) {
        modifier
    } else {
        modifier.fillMaxWidth()
    }
    Box(rowModifier.heightIn(min = BottomPlayPauseSize)) {
        BottomUtilityRow(
            utilities.before,
            Modifier.align(Alignment.CenterStart),
            slotContent,
        )
        if (transport != null) {
            Box(
                modifier = Modifier.fillMaxWidth().align(Alignment.Center).padding(
                    start = if (alignToSide) startInset else centerInset,
                    end = if (alignToSide) endInset else centerInset,
                ),
                contentAlignment = when (playbackPosition) {
                    PlaybackControlsPosition.START -> Alignment.CenterStart
                    PlaybackControlsPosition.END -> Alignment.CenterEnd
                    else -> Alignment.Center
                },
            ) {
                transport(Modifier.width(BottomTransportWidth))
            }
        }
        BottomUtilityRow(
            utilities.after,
            Modifier.align(Alignment.CenterEnd),
            slotContent,
        )
    }
}

@Composable
private fun <T> BottomUtilityRow(
    utilities: List<T>,
    modifier: Modifier,
    slotContent: @Composable (T) -> Unit,
) {
    if (utilities.isEmpty()) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(UtilityButtonGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalPlayerButtonGroup provides PlayerButtonGroup.UTILITIES) {
            for (utility in utilities) {
                key(utility) { slotContent(utility) }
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
