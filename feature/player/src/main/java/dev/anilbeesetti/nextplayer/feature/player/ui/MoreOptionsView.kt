package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import dev.anilbeesetti.nextplayer.core.model.PlayerControlsLayout
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.rememberSwitchHapticFeedback
import dev.anilbeesetti.nextplayer.core.ui.components.requestFocusUntilLanded
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerActionButton
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerTopAction

@Composable
internal fun BoxScope.MoreOptionsView(
    show: Boolean,
    inlineActionCount: Int = 0,
    player: Player,
    showingInfo: Boolean,
    onOptionClick: (OverlayView) -> Unit,
    onShare: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onInfo: (() -> Unit)? = null,
    onDismissInfo: () -> Unit,
    hdrEnabled: Boolean = false,
    hdrSwitchInProgress: Boolean = false,
    onHdrEnabledChange: ((Boolean) -> Unit)? = null,
    shortcuts: PlayerShortcutsMenu? = null,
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
    shortcuts: PlayerShortcutsMenu?,
    onOptionClick: (OverlayView) -> Unit,
    onShare: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onInfo: (() -> Unit)?,
    hdrEnabled: Boolean,
    hdrSwitchInProgress: Boolean,
    onHdrEnabledChange: ((Boolean) -> Unit)?,
) {
    val menu = shortcuts?.other ?: (
        PlayerTopAction.forLayout(
            PlayerControlsLayout.CENTERED,
        ).drop(inlineActionCount).map { action ->
            PlayerMenuAction(
                action.name,
                action.labelRes,
            ) {
                PlayerActionButton(
                    icon = painterResource(action.iconRes),
                    label = action.labelRes,
                    onClick = { onOptionClick(action.overlay) },
                )
            }
        } + listOf(
            playerMenuAction(
                "share",
                R.string.share,
                NextIcons.Share,
                onShare,
            ),
            playerMenuAction(
                "rename",
                R.string.rename,
                NextIcons.Edit,
                onRename,
            ),
            playerMenuAction(
                "info",
                R.string.info,
                NextIcons.Info,
                onInfo,
            ),
        )
        )
    val minColumnWidth = 68.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val columnGap = 12.dp
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        val columns = ((maxWidth + columnGap) / (minColumnWidth + columnGap))
            .toInt()
            .coerceAtLeast(1)
        Column(modifier = modifier.fillMaxWidth()) {
            val gridState = rememberLazyGridState()
            var zoneBounds by remember { mutableStateOf<Rect?>(null) }
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns.coerceAtMost(menu.size.coerceAtLeast(1))),
                state = gridState,
                modifier = Modifier.fillMaxWidth().then(
                    if (shortcuts != null) {
                        Modifier.scrollPlayerShortcutsDuringDrag(
                            gridState,
                            shortcuts,
                        ) { zoneBounds }
                    } else {
                        Modifier
                    },
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(columnGap),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(
                    menu,
                    key = { it.id },
                ) { action ->
                    if (shortcuts != null) {
                        PlayerShortcutTile(
                            action,
                            pinned = false,
                            menu = shortcuts,
                        )
                    } else {
                        MoreOptionTile(label = action.label) { action.button() }
                    }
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
                        PlayerShortcutZone(
                            menu = shortcuts,
                            columns = columns,
                        ) { zoneBounds = it }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerShortcutZone(
    menu: PlayerShortcutsMenu,
    columns: Int,
    onBoundsChange: (Rect?) -> Unit,
) {
    var dropHighlighted by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    DisposableEffect(Unit) {
        onDispose { onBoundsChange(null) }
    }
    Surface(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 72.dp)
            .onGloballyPositioned { onBoundsChange(it.boundsInRoot()) }
            .playerShortcutDropTarget(
                pinned = true,
                menu = menu,
                onHighlightChange = { dropHighlighted = it },
            ),
        shape = RoundedCornerShape(8.dp),
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        border = BorderStroke(
            width = if (dropHighlighted) 2.dp else 1.dp,
            color = if (dropHighlighted) colors.primary else colors.outline,
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(
                12.dp,
                Alignment.CenterVertically,
            ),
        ) {
            Text(
                text = stringResource(R.string.player_shortcuts),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (menu.pinned.isNotEmpty()) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val gap = 12.dp
                    val cellWidth = with(LocalDensity.current) {
                        val available = constraints.maxWidth - gap.roundToPx() * (columns - 1)
                        (available / columns).toDp()
                    }
                    FlowRow(
                        maxItemsInEachRow = columns,
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        menu.pinned.forEach { action ->
                            PlayerShortcutTile(
                                action = action,
                                pinned = true,
                                menu = menu,
                                modifier = Modifier.width(cellWidth),
                            )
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
internal fun MoreOptionTile(
    @StringRes label: Int,
    modifier: Modifier = Modifier,
    button: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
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
