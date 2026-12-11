package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.PlayerShortcutScope
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.labelRes
import dev.anilbeesetti.nextplayer.core.ui.components.rememberLocalDragAction
import dev.anilbeesetti.nextplayer.feature.player.buttons.LocalPlayerButtonLongClick
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerActionButton

internal data class PlayerMenuAction(
    val id: String,
    @StringRes val label: Int,
    val enabled: Boolean = true,
    val button: @Composable () -> Unit,
)

internal data class PlayerShortcutsMenu(
    val scope: PlayerShortcutScope,
    val pinned: List<PlayerMenuAction>,
    val other: List<PlayerMenuAction>,
    val onPinChange: (id: String, pinned: Boolean) -> Unit,
)

internal fun BottomControlAction.menuAction(
    button: @Composable (BottomControlAction) -> Unit,
): PlayerMenuAction = PlayerMenuAction(
    name,
    labelRes,
) { button(this) }

internal fun playerMenuAction(
    id: String,
    @StringRes label: Int,
    icon: ImageVector,
    onClick: (() -> Unit)?,
): PlayerMenuAction = PlayerMenuAction(
    id,
    label,
    enabled = onClick != null,
) {
    PlayerActionButton(
        icon = rememberVectorPainter(icon),
        label = label,
        enabled = onClick != null,
        onClick = { onClick?.invoke() },
    )
}

private data class DraggedPlayerShortcut(
    val id: String,
    val pinned: Boolean,
    val scope: PlayerShortcutScope,
)

@Composable
internal fun PlayerShortcutTile(
    action: PlayerMenuAction,
    pinned: Boolean,
    menu: PlayerShortcutsMenu,
    modifier: Modifier = Modifier,
) {
    val startDrag = if (action.enabled) {
        rememberLocalDragAction(
            DraggedPlayerShortcut(
                action.id,
                pinned,
                menu.scope,
            ),
        )
    } else {
        null
    }
    val moveLabel = stringResource(
        if (pinned) R.string.player_remove_shortcut else R.string.player_add_shortcut,
    )
    MoreOptionTile(
        label = action.label,
        modifier = modifier.semantics {
            customActions = listOf(
                CustomAccessibilityAction(moveLabel) {
                    menu.onPinChange(
                        action.id,
                        !pinned,
                    )
                    true
                },
            )
        },
    ) {
        CompositionLocalProvider(LocalPlayerButtonLongClick provides startDrag) {
            action.button()
        }
    }
}

@Composable
internal fun Modifier.playerShortcutDropTarget(
    pinned: Boolean,
    menu: PlayerShortcutsMenu,
    onHighlightChange: (Boolean) -> Unit = {},
    onDragYChange: (Float?) -> Unit = {},
    targetPinned: ((Offset) -> Boolean)? = null,
): Modifier {
    val latestPinChange by rememberUpdatedState(menu.onPinChange)
    val latestHighlightChange by rememberUpdatedState(onHighlightChange)
    val latestDragYChange by rememberUpdatedState(onDragYChange)
    val latestTargetPinned by rememberUpdatedState(targetPinned)
    val target = remember(
        pinned,
        menu.scope,
    ) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                val drag = event.toAndroidDragEvent().localState as? DraggedPlayerShortcut
                latestHighlightChange(drag != null && drag.pinned != pinned)
                onMoved(event)
            }

            override fun onMoved(event: DragAndDropEvent) {
                latestDragYChange(event.toAndroidDragEvent().y)
            }

            override fun onExited(event: DragAndDropEvent) {
                latestHighlightChange(false)
                latestDragYChange(null)
            }

            override fun onEnded(event: DragAndDropEvent) {
                latestHighlightChange(false)
                latestDragYChange(null)
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                val androidEvent = event.toAndroidDragEvent()
                val drag =
                    androidEvent.localState as? DraggedPlayerShortcut ?: return false
                if (drag.scope != menu.scope) return false
                val destination =
                    latestTargetPinned?.invoke(
                        Offset(
                            androidEvent.x,
                            androidEvent.y,
                        ),
                    ) ?: pinned
                if (drag.pinned != destination) {
                    latestPinChange(
                        drag.id,
                        destination,
                    )
                }
                return true
            }
        }
    }
    return dragAndDropTarget(
        shouldStartDragAndDrop = {
            val drag = it.toAndroidDragEvent().localState as? DraggedPlayerShortcut
            drag?.scope == menu.scope
        },
        target = target,
    )
}

@Composable
internal fun Modifier.scrollPlayerShortcutsDuringDrag(
    gridState: LazyGridState,
    menu: PlayerShortcutsMenu,
    zoneBounds: () -> Rect?,
): Modifier {
    var viewport by remember { mutableStateOf(Rect.Zero) }
    var dragY by remember { mutableStateOf<Float?>(null) }
    val edge = with(LocalDensity.current) { 48.dp.toPx() }.coerceAtMost(viewport.height / 3f)
    val direction = when {
        dragY?.let { it < viewport.top + edge } == true -> -1
        dragY?.let { it > viewport.bottom - edge } == true -> 1
        else -> 0
    }
    val scrollStep = with(LocalDensity.current) { 8.dp.toPx() }
    LaunchedEffect(
        gridState,
        direction,
        scrollStep,
    ) {
        if (direction == 0) return@LaunchedEffect
        while (true) {
            withFrameNanos {}
            if (gridState.scrollBy(scrollStep * direction) == 0f) break
        }
    }
    return onGloballyPositioned { viewport = it.boundsInRoot() }
        .playerShortcutDropTarget(
            pinned = false,
            menu = menu,
            onDragYChange = { dragY = it },
            targetPinned = { position -> zoneBounds()?.contains(position) == true },
        )
}
