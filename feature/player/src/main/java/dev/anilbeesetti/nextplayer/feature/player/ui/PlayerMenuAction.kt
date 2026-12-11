package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.ui.components.labelRes
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerActionButton

internal data class PlayerMenuAction(
    val id: String,
    @StringRes val label: Int,
    val button: @Composable () -> Unit,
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
) {
    PlayerActionButton(
        icon = rememberVectorPainter(icon),
        label = label,
        enabled = onClick != null,
        onClick = { onClick?.invoke() },
    )
}
