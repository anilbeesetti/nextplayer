package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.PlayerControlsLayout
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.buttons.DecoderButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.LocalPlayerButtonGroup
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButtonGroup
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.ui.OverlayView
import dev.anilbeesetti.nextplayer.feature.player.ui.PlayerMenuAction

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
    controlsLayout: PlayerControlsLayout = PlayerControlsLayout.CENTERED,
    bottomTitleActions: List<BottomControlAction>? = null,
    excludedActions: Set<BottomControlAction> = emptySet(),
    bottomActionButton: @Composable (BottomControlAction) -> Unit = {},
    titleSlotContent: (@Composable () -> Unit)? = null,
    moreEnabled: Boolean = true,
    titleColor: Color = Color.White,
) {
    val firstControlFocusRequester = remember { FocusRequester() }
    val controlsPadding = playerControlsInsets.asPaddingValues()
    val decoderVisible =
        titleSlotContent == null && BottomControlAction.DECODER !in excludedActions &&
            (bottomTitleActions == null || BottomControlAction.DECODER in bottomTitleActions)
    // Android can treat dot-separated filename words as one long token.
    val displayTitle = remember(title) {
        title.replace(
            DotBetweenLetters,
            ".\u200B",
        )
    }
    // Use the default top spacing when there are no insets on that edge.
    val extraTopPadding = if (controlsPadding.calculateTopPadding() == 0.dp) 16.dp else 0.dp
    Row(
        modifier = modifier
            .padding(controlsPadding.copy(bottom = 0.dp))
            .padding(horizontal = TopControlsHorizontalPadding)
            .padding(bottom = 16.dp)
            .padding(top = extraTopPadding)
            .fillMaxWidth()
            .focusProperties { onEnter = { firstControlFocusRequester.requestFocus() } }
            .focusGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PlayerButton(
            modifier = if (moreEnabled) {
                Modifier
            } else {
                Modifier.focusRequester(
                    firstControlFocusRequester,
                )
            },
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
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleMedium.copy(lineBreak = LineBreak.Heading),
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { text = AnnotatedString(title) },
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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompositionLocalProvider(LocalPlayerButtonGroup provides PlayerButtonGroup.TITLE) {
                val decoderButton: @Composable () -> Unit = {
                    DecoderButton(
                        mode = videoDecoderMode,
                        onClick = onDecoderClick,
                        modifier = Modifier.focusRequester(firstControlFocusRequester),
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
                } else if (bottomTitleActions == null) {
                    if (decoderVisible) decoderButton()
                    PlayerTopAction.forLayout(controlsLayout)
                        .take(inlineActionCount.coerceAtLeast(0))
                        .filterNot { it.controlAction in excludedActions }
                        .forEach { trackButton(it) }
                } else {
                    for (action in bottomTitleActions.filterNot { it in excludedActions }) {
                        key(action) {
                            when (action) {
                                BottomControlAction.DECODER -> decoderButton()

                                BottomControlAction.AUDIO -> trackButton(PlayerTopAction.AUDIO)

                                BottomControlAction.SUBTITLE -> trackButton(
                                    PlayerTopAction.SUBTITLE,
                                )

                                else -> bottomActionButton(action)
                            }
                        }
                    }
                }
                PlayerButton(
                    modifier = Modifier
                        .then(
                            if (decoderVisible || !moreEnabled) {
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
    actions: List<PlayerMenuAction>,
    onEditControls: (() -> Unit)? = null,
    @StringRes editControlsLabel: Int = R.string.edit_landscape_controls,
) {
    if (actions.isEmpty() && onEditControls == null) return
    Row(
        modifier = Modifier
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
    ) {
        CompositionLocalProvider(LocalPlayerButtonGroup provides PlayerButtonGroup.SHORTCUTS) {
            if (onEditControls != null) {
                PlayerButton(
                    onClick = onEditControls,
                    useBottomRowStyle = true,
                ) {
                    Icon(
                        imageVector = NextIcons.Edit,
                        contentDescription = stringResource(editControlsLabel),
                    )
                }
            }
            for (action in actions) {
                key(action.id) { action.button() }
            }
        }
    }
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
        private val trackActions = listOf(
            AUDIO,
            SUBTITLE,
        )

        fun forLayout(layout: PlayerControlsLayout): List<PlayerTopAction> = when (layout) {
            PlayerControlsLayout.CENTERED -> entries
            PlayerControlsLayout.BOTTOM -> trackActions
        }
    }
}

internal val LocalIncludeSystemBarInsets = compositionLocalOf { false }
internal val LocalAvoidControlsDisplayCutout = compositionLocalOf { false }

private val EmptyPlayerControlsInsets = WindowInsets(
    0,
    0,
    0,
    0,
)

internal val playerControlsInsets: WindowInsets
    @Composable get() {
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
private val DotBetweenLetters = Regex("(?<=\\p{L})\\.(?=\\p{L})")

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
