package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util.getStringForTime
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import androidx.media3.ui.compose.state.rememberProgressStateWithTickInterval
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.model.VideoContentScale
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls
import dev.anilbeesetti.nextplayer.feature.player.buttons.LoopButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlaybackSpeedButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButtonBlackAlpha
import dev.anilbeesetti.nextplayer.feature.player.buttons.RotateButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.ShuffleButton
import dev.anilbeesetti.nextplayer.feature.player.extensions.drawableRes
import dev.anilbeesetti.nextplayer.feature.player.state.ChaptersState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberChaptersState
import dev.anilbeesetti.nextplayer.feature.player.ui.preview.rememberPreviewPlayer
import dev.anilbeesetti.nextplayer.feature.player.ui.titleOrDefault

private const val MILLISECONDS_PER_SECOND = 1_000L

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlsBottomView(
    modifier: Modifier = Modifier,
    player: Player?,
    progressState: ProgressStateWithTickInterval,
    chaptersState: ChaptersState,
    controlsAlignment: Alignment.Horizontal,
    videoContentScale: VideoContentScale,
    isPipSupported: Boolean,
    showRemainingTime: Boolean,
    onToggleTimeDisplay: () -> Unit,
    onChaptersClick: () -> Unit,
    onVideoContentScaleClick: () -> Unit,
    onVideoContentScaleLongClick: () -> Unit,
    onLockControlsClick: () -> Unit,
    onPictureInPictureClick: () -> Unit,
    onQueueClick: () -> Unit,
    onPlaybackSpeedClick: () -> Unit,
    onPlayInBackgroundClick: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekEnd: () -> Unit,
    resumePrompt: @Composable (() -> Unit)? = null,
    controlsVisible: Boolean = true,
    bottomTransport: (@Composable (Modifier) -> Unit)? = null,
) {
    val systemBarsPadding = WindowInsets.systemBarsIgnoringVisibility.union(
        WindowInsets.displayCutout,
    ).asPaddingValues()
    val context = LocalContext.current
    val isTv = remember { context.isTelevision }
    val timeButtonFocusRequester = remember { FocusRequester() }
    val promptGap = if (resumePrompt != null) 6.dp else 0.dp
    BoxWithConstraints(modifier = modifier) {
        val useCompactControls = maxWidth < 600.dp && !isTv
        Column(
            modifier = Modifier
                .padding(systemBarsPadding.copy(top = 0.dp))
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp)
                .padding(
                    bottom =
                        16.dp.takeIf { systemBarsPadding.calculateBottomPadding() == 0.dp } ?: 0.dp,
                ),
        ) {
            Row(
                modifier = Modifier
                    .focusProperties {
                        if (controlsVisible) onEnter = { timeButtonFocusRequester.requestFocus() }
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
                        visible = controlsVisible,
                        movePrompt = resumePrompt != null,
                    ) {
                        Row(
                            modifier = Modifier.padding(top = promptGap),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PlayerButton(
                                modifier = Modifier.focusRequester(
                                    focusRequester = timeButtonFocusRequester,
                                ),
                                onClick = onToggleTimeDisplay,
                                containerColor = PlayerButtonBlackAlpha,
                                keepPillShape = true,
                                contentPadding = PaddingValues(
                                    horizontal = 8.dp,
                                    vertical = 1.dp,
                                ),
                            ) {
                                val timeTextPositionMs by remember(progressState) {
                                    derivedStateOf {
                                        val wholeSeconds =
                                            progressState.currentPositionMs /
                                                MILLISECONDS_PER_SECOND
                                        wholeSeconds * MILLISECONDS_PER_SECOND
                                    }
                                }
                                Text(
                                    text = buildString {
                                        val positionText = when (showRemainingTime) {
                                            true -> if (progressState.durationMs != C.TIME_UNSET) {
                                                val remainingMs =
                                                    timeTextPositionMs - progressState.durationMs
                                                getStringForTime(remainingMs)
                                            } else {
                                                getStringForTime(C.TIME_UNSET)
                                            }

                                            false -> getStringForTime(timeTextPositionMs)
                                        }
                                        append(positionText)
                                        append(" / ")
                                        append(getStringForTime(progressState.durationMs))
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }

                            if (chaptersState.chapters.isNotEmpty()) {
                                PlayerButton(
                                    modifier = Modifier.weight(
                                        weight = 1f,
                                        fill = false,
                                    ),
                                    onClick = onChaptersClick,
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
                            PlaybackSpeedButton(
                                player = player,
                                onClick = onPlaybackSpeedClick,
                            )

                            if (!isTv) {
                                RotateButton()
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
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PlayerSeekbar(
                        position = progressState.currentPositionMs.toFloat(),
                        duration = progressState.durationMs.toFloat(),
                        chapters = chaptersState.chapters,
                        onSeek = { onSeek(it.toLong()) },
                        onSeekFinished = { onSeekEnd() },
                    )
                    val lock: @Composable () -> Unit = {
                        PlayerActionButton(
                            icon = R.drawable.ic_lock_open,
                            label = R.string.controls_lock,
                            onClick = onLockControlsClick,
                        )
                    }
                    val resize: @Composable () -> Unit = {
                        PlayerActionButton(
                            icon = videoContentScale.drawableRes(),
                            onClick = onVideoContentScaleClick,
                            onLongClick = onVideoContentScaleLongClick,
                        )
                    }
                    val pip: @Composable () -> Unit = {
                        PlayerActionButton(
                            icon = R.drawable.ic_pip,
                            label = R.string.pip_settings,
                            onClick = onPictureInPictureClick,
                        )
                    }
                    val backgroundPlay: @Composable () -> Unit = {
                        PlayerActionButton(
                            icon = R.drawable.ic_headset,
                            label = R.string.background_play,
                            onClick = onPlayInBackgroundClick,
                        )
                    }
                    if (bottomTransport != null) {
                        BottomTransportRow(
                            transport = bottomTransport,
                            lock = lock,
                            secondaryStartAction = if (isPipSupported) pip else backgroundPlay,
                            resize = resize,
                            queue = {
                                PlayerActionButton(
                                    icon = PlayerTopAction.PLAYLIST.iconRes,
                                    label = PlayerTopAction.PLAYLIST.labelRes,
                                    onClick = onQueueClick,
                                )
                            },
                        )
                    } else {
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
                            lock()
                            resize()
                            if (isPipSupported) pip()
                            backgroundPlay()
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

@Composable
private fun BottomTransportRow(
    transport: @Composable (Modifier) -> Unit,
    lock: @Composable () -> Unit,
    secondaryStartAction: @Composable () -> Unit,
    resize: @Composable () -> Unit,
    queue: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // Keep the transport centered and leave room for both end buttons on wider screens.
        val singleRowMinWidth = if (LocalUseMaterialYouControls.current) 416.dp else 392.dp
        val useSeparateRows = maxWidth < singleRowMinWidth
        Column {
            if (useSeparateRows) {
                transport(Modifier)
            }
            Box(Modifier.fillMaxWidth().heightIn(min = if (useSeparateRows) 40.dp else 64.dp)) {
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    lock()
                    secondaryStartAction()
                }
                if (!useSeparateRows) {
                    transport(Modifier.align(Alignment.Center).padding(horizontal = 88.dp))
                }
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    resize()
                    queue()
                }
            }
        }
    }
}

@Composable
internal fun PlayerActionButton(
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    @StringRes label: Int? = null,
    onLongClick: (() -> Unit)? = null,
) {
    PlayerButton(
        onClick = onClick,
        onLongClick = onLongClick,
        useBottomRowStyle = true,
    ) {
        Icon(
            painter = painterResource(icon),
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
                videoContentScale = VideoContentScale.BEST_FIT,
                isPipSupported = true,
                showRemainingTime = false,
                onToggleTimeDisplay = {},
                onChaptersClick = {},
                onVideoContentScaleClick = {},
                onVideoContentScaleLongClick = {},
                onLockControlsClick = {},
                onPictureInPictureClick = {},
                onQueueClick = {},
                onPlaybackSpeedClick = {},
                onPlayInBackgroundClick = {},
                onSeek = {},
                onSeekEnd = {},
            )
        }
    }
}
