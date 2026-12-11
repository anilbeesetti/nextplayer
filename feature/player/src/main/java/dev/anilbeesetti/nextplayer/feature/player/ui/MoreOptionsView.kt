package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.PlayerControlsLayout
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.labelRes
import dev.anilbeesetti.nextplayer.core.ui.components.rememberSwitchHapticFeedback
import dev.anilbeesetti.nextplayer.core.ui.components.requestFocusUntilLanded
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerActionButton
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerTopAction

internal data class PlayerShortcutsOption(
    val enabled: Boolean,
    val actions: List<BottomControlAction>,
    val onEnabledChange: (Boolean) -> Unit,
    val onEditControls: (() -> Unit)? = null,
)

@Composable
internal fun BoxScope.MoreOptionsView(
    show: Boolean,
    inlineActionCount: Int,
    player: Player,
    showingInfo: Boolean,
    onOptionClick: (OverlayView) -> Unit,
    onShare: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onInfo: (() -> Unit)?,
    onDismissInfo: () -> Unit,
    hdrEnabled: Boolean = false,
    hdrSwitchInProgress: Boolean = false,
    onHdrEnabledChange: ((Boolean) -> Unit)? = null,
    controlsLayout: PlayerControlsLayout = PlayerControlsLayout.CENTERED,
    unassignedBottomActions: List<BottomControlAction>? = null,
    bottomControlButton: @Composable (BottomControlAction) -> Unit = {},
    showCustomizeBottomControls: Boolean = true,
    shortcuts: PlayerShortcutsOption? = null,
) {
    val buttonsFocusRequester = remember { FocusRequester() }
    val infoFocusRequester = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current
    LaunchedEffect(
        show,
        showingInfo,
        inlineActionCount,
    ) {
        if (show && inputModeManager.inputMode == InputMode.Keyboard) {
            val requester = if (showingInfo) infoFocusRequester else buttonsFocusRequester
            requester.requestFocusUntilLanded()
        }
    }
    OverlayView(
        show = show,
        title = null,
    ) {
        AnimatedContent(
            targetState = showingInfo,
            modifier = Modifier.fillMaxSize().clipToBounds(),
            transitionSpec = {
                val direction = if (targetState) {
                    SlideDirection.Start
                } else {
                    SlideDirection.End
                }
                val animation = tween<IntOffset>(
                    durationMillis = 220,
                    easing = FastOutSlowInEasing,
                )
                slideIntoContainer(
                    towards = direction,
                    animationSpec = animation,
                ) togetherWith slideOutOfContainer(
                    towards = direction,
                    animationSpec = animation,
                )
            },
            label = "More options",
        ) { infoVisible ->
            val focusModifier = if (infoVisible) {
                Modifier.focusRequester(infoFocusRequester).focusGroup()
            } else {
                Modifier
            }
            Column(modifier = Modifier.fillMaxSize().then(focusModifier)) {
                if (infoVisible) {
                    OverlayTitle(
                        title = stringResource(R.string.info),
                        onBack = onDismissInfo,
                    )
                    PlaybackStatsView(player = player)
                } else {
                    OverlayTitle(
                        title = stringResource(R.string.more),
                    )
                    MoreOptionsButtons(
                        modifier = Modifier.focusRequester(buttonsFocusRequester).focusGroup(),
                        inlineActionCount = inlineActionCount,
                        controlsLayout = controlsLayout,
                        unassignedBottomActions = unassignedBottomActions,
                        bottomControlButton = bottomControlButton,
                        showCustomizeBottomControls = showCustomizeBottomControls,
                        shortcuts = shortcuts,
                        onOptionClick = onOptionClick,
                        onShare = onShare,
                        onRename = onRename,
                        onInfo = onInfo,
                        hdrEnabled = hdrEnabled,
                        hdrSwitchInProgress = hdrSwitchInProgress,
                        onHdrEnabledChange = onHdrEnabledChange,
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreOptionsButtons(
    modifier: Modifier,
    inlineActionCount: Int,
    controlsLayout: PlayerControlsLayout,
    unassignedBottomActions: List<BottomControlAction>?,
    bottomControlButton: @Composable (BottomControlAction) -> Unit,
    showCustomizeBottomControls: Boolean,
    shortcuts: PlayerShortcutsOption?,
    onOptionClick: (OverlayView) -> Unit,
    onShare: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onInfo: (() -> Unit)?,
    hdrEnabled: Boolean,
    hdrSwitchInProgress: Boolean,
    onHdrEnabledChange: ((Boolean) -> Unit)?,
) {
    val trackOptions = if (unassignedBottomActions == null) {
        PlayerTopAction.forLayout(controlsLayout).drop(inlineActionCount)
    } else {
        emptyList()
    }
    val customizeBottomControls = showCustomizeBottomControls &&
        controlsLayout == PlayerControlsLayout.BOTTOM
    val bottomActions = unassignedBottomActions.orEmpty()
    val minColumnWidth = 72.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val columnGap = 12.dp
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        val columns = ((maxWidth + columnGap) / (minColumnWidth + columnGap))
            .toInt()
            .coerceAtLeast(1)
            .coerceAtMost(4)
            .coerceAtMost(trackOptions.size + bottomActions.size + 3)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(columnGap),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(
                items = trackOptions,
                key = { it.labelRes },
            ) { option ->
                MoreOptionButton(
                    label = option.labelRes,
                    painter = painterResource(option.iconRes),
                    onClick = { onOptionClick(option.overlay) },
                )
            }
            if (customizeBottomControls) {
                item(
                    key = R.string.customize_bottom_controls,
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onOptionClick(OverlayView.CUSTOMIZE_BOTTOM_CONTROLS) },
                    ) {
                        Text(stringResource(R.string.customize_bottom_controls))
                    }
                }
            }
            items(
                items = bottomActions,
                key = { it.labelRes },
            ) { action ->
                MoreOptionTile(label = action.labelRes) {
                    bottomControlButton(action)
                }
            }
            item(key = R.string.share) {
                MoreOptionButton(
                    label = R.string.share,
                    painter = rememberVectorPainter(NextIcons.Share),
                    onClick = onShare,
                )
            }
            item(key = R.string.rename) {
                MoreOptionButton(
                    label = R.string.rename,
                    painter = rememberVectorPainter(NextIcons.Edit),
                    onClick = onRename,
                )
            }
            item(key = R.string.info) {
                MoreOptionButton(
                    label = R.string.info,
                    painter = rememberVectorPainter(NextIcons.Info),
                    onClick = onInfo,
                )
            }
            if (onHdrEnabledChange != null) {
                item(
                    key = R.string.hdr_playback,
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    MoreOptionSwitch(
                        label = R.string.hdr_playback,
                        checked = hdrEnabled,
                        enabled = !hdrSwitchInProgress,
                        onCheckedChange = onHdrEnabledChange,
                    )
                }
            }
            if (shortcuts != null) {
                item(
                    key = R.string.player_shortcuts,
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MoreOptionSwitch(
                            label = R.string.player_shortcuts,
                            checked = shortcuts.enabled,
                            onCheckedChange = shortcuts.onEnabledChange,
                        )
                        AnimatedVisibility(
                            visible = !shortcuts.enabled,
                            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                        ) {
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val tileWidth = with(LocalDensity.current) {
                                    val gaps = columnGap.roundToPx() * (columns - 1)
                                    ((constraints.maxWidth - gaps) / columns).toDp()
                                }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    maxItemsInEachRow = columns,
                                    horizontalArrangement = Arrangement.spacedBy(columnGap),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    shortcuts.actions.forEach { action ->
                                        Box(Modifier.width(tileWidth)) {
                                            MoreOptionTile(label = action.labelRes) {
                                                bottomControlButton(action)
                                            }
                                        }
                                    }
                                    if (shortcuts.onEditControls != null) {
                                        Box(Modifier.width(tileWidth)) {
                                            MoreOptionButton(
                                                label = R.string.customize_bottom_controls,
                                                painter = rememberVectorPainter(NextIcons.Edit),
                                                onClick = shortcuts.onEditControls,
                                            )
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

@Composable
private fun MoreOptionSwitch(
    @StringRes label: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val switchHapticFeedback = rememberSwitchHapticFeedback()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusRing(shape = RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = {
                    switchHapticFeedback()
                    onCheckedChange(it)
                },
            )
            .heightIn(min = 48.dp)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = stringResource(label))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun MoreOptionButton(@StringRes label: Int, painter: Painter, onClick: (() -> Unit)?) {
    MoreOptionTile(label = label) {
        PlayerActionButton(
            icon = painter,
            label = label,
            enabled = onClick != null,
            onClick = { onClick?.invoke() },
        )
    }
}

@Composable
private fun MoreOptionTile(@StringRes label: Int, button: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        button()
        Text(
            text = stringResource(label),
            modifier = Modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
    }
}
