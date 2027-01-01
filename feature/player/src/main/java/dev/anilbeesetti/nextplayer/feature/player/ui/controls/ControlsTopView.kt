package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutPresets
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.MediaTitle
import dev.anilbeesetti.nextplayer.core.ui.components.thenIf
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.buttons.DecoderButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.LocalPlayerButtonGroup
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButtonGroup
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.ui.OverlayView

@OptIn(UnstableApi::class)
@Composable
fun ControlsTopView(
    modifier: Modifier = Modifier,
    title: String,
    videoDecoderMode: DecoderMode?,
    inlineActionCount: Int,
    onBackClick: () -> Unit = {},
    onDecoderClick: () -> Unit = {},
    onAudioClick: () -> Unit = {},
    onSubtitleClick: () -> Unit = {},
    onPlaylistClick: () -> Unit = {},
    onMoreClick: () -> Unit = {},
    dynamicRangeLabelRes: Int? = null,
    bottomTitleActions: List<BottomControlAction> = PlayerLayoutPresets.builtIns.first()
        .controls.landscapeBottomControls.title.filterNotNull().take(inlineActionCount + 1),
    bottomActionButton: @Composable (BottomControlAction) -> Unit = {},
    titleSlotContent: (@Composable () -> Unit)? = null,
    moreEnabled: Boolean = true,
    titleColor: Color = Color.White,
    titleModifier: Modifier = Modifier,
    titleActionsModifier: Modifier = Modifier,
    outputIcon: ImageVector = Icons.Rounded.Cast,
    onOutputClick: (() -> Unit)? = null,
    backEnabled: Boolean = true,
) {
    val firstControlFocusRequester = remember { FocusRequester() }
    val controlsPadding = playerControlsInsets.asPaddingValues()
    val decoderVisible =
        titleSlotContent == null &&
            BottomControlAction.DECODER in bottomTitleActions
    Row(
        modifier = modifier
            .padding(
                controlsPadding.copy(
                    top = controlsPadding.playerControlsTopPadding(),
                    bottom = 0.dp,
                ),
            )
            .padding(horizontal = TopControlsHorizontalPadding)
            .padding(bottom = 16.dp)
            .fillMaxWidth()
            .focusProperties {
                if (backEnabled) onEnter = { firstControlFocusRequester.requestFocus() }
            }
            .focusGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PlayerButton(
            modifier = if (moreEnabled || !backEnabled) {
                Modifier
            } else {
                Modifier.focusRequester(
                    firstControlFocusRequester,
                )
            },
            enabled = backEnabled,
            onClick = onBackClick,
            materialYouColors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_left),
                contentDescription = stringResource(R.string.navigate_up),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            MediaTitle(
                title = title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
                modifier = titleModifier,
            )
            if (dynamicRangeLabelRes != null) {
                Text(
                    text = stringResource(dynamicRangeLabelRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                )
            }
        }

        Row(
            modifier = titleActionsModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompositionLocalProvider(LocalPlayerButtonGroup provides PlayerButtonGroup.TITLE) {
                if (onOutputClick != null) {
                    PlayerButton(
                        modifier = Modifier.testTag("player_output_action")
                            .focusRequester(firstControlFocusRequester),
                        onClick = onOutputClick,
                    ) {
                        Icon(
                            imageVector = outputIcon,
                            contentDescription = stringResource(R.string.playback_output),
                        )
                    }
                }
                val decoderButton: @Composable () -> Unit = {
                    DecoderButton(
                        mode = videoDecoderMode,
                        onClick = onDecoderClick,
                        modifier = if (onOutputClick == null) {
                            Modifier.focusRequester(firstControlFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                }
                val trackButton: @Composable (PlayerTopAction) -> Unit = { action ->
                    PlayerButton(
                        onClick = when (action) {
                            PlayerTopAction.PLAYLIST -> onPlaylistClick
                            PlayerTopAction.AUDIO -> onAudioClick
                            PlayerTopAction.SUBTITLE -> onSubtitleClick
                        },
                    ) {
                        Icon(
                            painter = painterResource(action.iconRes),
                            contentDescription = stringResource(action.labelRes),
                        )
                    }
                }
                if (titleSlotContent != null) {
                    titleSlotContent()
                } else {
                    for ((index, action) in bottomTitleActions.withIndex()) {
                        key(
                            index,
                            action,
                        ) {
                            when (action) {
                                BottomControlAction.DECODER -> decoderButton()

                                BottomControlAction.AUDIO -> trackButton(PlayerTopAction.AUDIO)

                                BottomControlAction.SUBTITLE -> trackButton(
                                    PlayerTopAction.SUBTITLE,
                                )

                                BottomControlAction.QUEUE -> trackButton(PlayerTopAction.PLAYLIST)

                                else -> bottomActionButton(action)
                            }
                        }
                    }
                }
                PlayerButton(
                    modifier = Modifier
                        .then(
                            if (decoderVisible || !moreEnabled || onOutputClick != null) {
                                Modifier
                            } else {
                                Modifier.focusRequester(firstControlFocusRequester)
                            },
                        )
                        .then(
                            if (moreEnabled) {
                                Modifier.semantics {
                                    role = Role.Button
                                    onClick {
                                        onMoreClick()
                                        true
                                    }
                                }
                            } else {
                                Modifier
                            },
                        ),
                    enabled = moreEnabled,
                    onClick = onMoreClick,
                ) {
                    Icon(
                        imageVector = NextIcons.MoreVert,
                        contentDescription = stringResource(R.string.more),
                    )
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun PlayerShortcutRow(
    controlsAlignment: Alignment.Horizontal,
    actions: List<BottomControlAction>,
    actionButton: @Composable (BottomControlAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return
    PlayerShortcutRowLayout(
        controlsAlignment,
        modifier,
    ) {
        CompositionLocalProvider(LocalPlayerButtonGroup provides PlayerButtonGroup.SHORTCUTS) {
            for ((index, action) in actions.withIndex()) {
                key(
                    index,
                    action,
                ) { actionButton(action) }
            }
        }
    }
}

@Composable
internal fun PlayerShortcutRowLayout(
    controlsAlignment: Alignment.Horizontal,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .padding(
                playerControlsInsets.asPaddingValues().copy(
                    top = 0.dp,
                    bottom = 0.dp,
                ),
            )
            .padding(horizontal = TopControlsHorizontalPadding)
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(
            8.dp,
            controlsAlignment,
        ),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

internal enum class PlayerTopAction(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
    val overlay: OverlayView,
    val controlAction: BottomControlAction,
) {
    PLAYLIST(
        R.string.now_playing,
        R.drawable.ic_playlist,
        OverlayView.PLAYLIST,
        BottomControlAction.QUEUE,
    ),
    AUDIO(
        R.string.audio_track,
        R.drawable.ic_audio_track,
        OverlayView.AUDIO_SELECTOR,
        BottomControlAction.AUDIO,
    ),
    SUBTITLE(
        R.string.subtitle_track,
        R.drawable.ic_subtitle_track,
        OverlayView.SUBTITLE_SELECTOR,
        BottomControlAction.SUBTITLE,
    ),
    ;

    companion object {
        fun overflow(inlineCount: Int): List<PlayerTopAction> = orderPlayerMoreActions(
            entries.drop(inlineCount),
            PlayerTopAction::controlAction,
        )
    }
}

internal val LocalIncludeSystemBarInsets = compositionLocalOf { false }
internal val LocalPlayerControlsInsetsOverride = compositionLocalOf<WindowInsets?> { null }
internal val LocalAvoidControlsDisplayCutout = compositionLocalOf { false }

private val EmptyPlayerControlsInsets = WindowInsets(
    0,
    0,
    0,
    0,
)

internal val playerControlsInsets: WindowInsets
    @Composable get() {
        LocalPlayerControlsInsetsOverride.current?.let { return it }
        val barInsets = if (LocalIncludeSystemBarInsets.current) {
            WindowInsets.systemBars
        } else {
            EmptyPlayerControlsInsets
        }
        return if (LocalAvoidControlsDisplayCutout.current) {
            barInsets.union(WindowInsets.displayCutout)
        } else {
            barInsets
        }
    }

internal fun PaddingValues.playerControlsTopPadding() =
    calculateTopPadding().takeUnless { it == 0.dp } ?: 16.dp

internal fun PaddingValues.playerControlsBottomPadding() =
    calculateBottomPadding().takeUnless { it == 0.dp } ?: 8.dp

@Composable
internal fun inlineTopActionCount(width: Dp): Int {
    val insets = playerControlsInsets.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val available = width - insets.calculateLeftPadding(direction) -
        insets.calculateRightPadding(direction) - TopControlsHorizontalPadding * 2
    val trackActionWidth = available - FixedContentWidth - MinTitleWidth - ActionSlotWidth
    return (trackActionWidth / ActionSlotWidth).toInt().coerceAtLeast(0)
}

private val TopControlsHorizontalPadding = 16.dp
private val TopControlSize = 40.dp
private val MinTitleWidth = 160.dp

private val ActionSlotWidth = TopControlSize + 8.dp

// Back button, its gap, the title-to-actions gap and the decoder button.
private val FixedContentWidth = TopControlSize + 16.dp + 16.dp + 48.dp

@Preview
@Composable
private fun ControlsTopViewPreview() {
    NextPlayerTheme(darkTheme = true) {
        Surface {
            BoxWithConstraints {
                ControlsTopView(
                    title = "Title",
                    videoDecoderMode = DecoderMode.HARDWARE,
                    inlineActionCount = inlineTopActionCount(maxWidth),
                )
            }
        }
    }
}
