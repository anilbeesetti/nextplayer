package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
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
): Modifier {
    val latestPinChange by rememberUpdatedState(menu.onPinChange)
    val target = remember(
        pinned,
        menu.scope,
    ) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val drag =
                    event.toAndroidDragEvent().localState as? DraggedPlayerShortcut ?: return false
                if (drag.scope != menu.scope || drag.pinned == pinned) return false
                latestPinChange(
                    drag.id,
                    pinned,
                )
                return true
            }
        }
    }
    return dragAndDropTarget(
        shouldStartDragAndDrop = {
            val drag = it.toAndroidDragEvent().localState as? DraggedPlayerShortcut
            drag?.scope == menu.scope && drag.pinned != pinned
        },
        target = target,
    )
}
