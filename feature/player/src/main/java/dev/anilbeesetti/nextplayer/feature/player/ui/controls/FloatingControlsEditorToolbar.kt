package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenu
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenuItem
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import kotlin.math.roundToInt

@Composable
internal fun FloatingControlsEditorToolbar(
    modifier: Modifier,
    position: Offset,
    onPositionChange: (Offset) -> Unit,
    canReset: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    canApply: Boolean,
    onReset: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onApply: () -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val isLtr = direction == LayoutDirection.Ltr
    val density = LocalDensity.current
    val currentPosition by rememberUpdatedState(position)
    val updatePosition by rememberUpdatedState(onPositionChange)
    var handleMenuOpen by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier.padding(playerControlsInsets.asPaddingValues()).padding(8.dp),
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        val horizontalPadding = 6.dp
        val verticalPadding = 5.dp
        val gap = 4.dp
        val buttonSize = ((maxWidth - horizontalPadding * 2 - gap * 4) / 5)
            .coerceIn(
                0.dp,
                48.dp,
            )
        val toolbarWidth = buttonSize * 5 + gap * 4 + horizontalPadding * 2
        val toolbarHeight = buttonSize + verticalPadding * 2
        val xTravel = with(density) { (maxWidth - toolbarWidth).coerceAtLeast(0.dp).toPx() }
        val yTravel = with(density) { (maxHeight - toolbarHeight).coerceAtLeast(0.dp).toPx() }

        Surface(
            modifier = Modifier.absoluteOffset {
                val x = if (isLtr) position.x else 1f - position.x
                IntOffset(
                    (x * xTravel).roundToInt(),
                    (position.y * yTravel).roundToInt(),
                )
            }.width(toolbarWidth),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = horizontalPadding,
                    vertical = verticalPadding,
                ),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    IconButton(
                        modifier = Modifier.size(buttonSize).pointerInput(
                            xTravel,
                            yTravel,
                            direction,
                        ) {
                            var draggedPosition = Offset.Zero
                            detectDragGestures(
                                onDragStart = { draggedPosition = currentPosition },
                            ) { change, amount ->
                                change.consume()
                                val dx = if (isLtr) amount.x else -amount.x
                                draggedPosition = Offset(
                                    advance(
                                        draggedPosition.x,
                                        dx,
                                        xTravel,
                                    ),
                                    advance(
                                        draggedPosition.y,
                                        amount.y,
                                        yTravel,
                                    ),
                                )
                                updatePosition(draggedPosition)
                            }
                        },
                        onClick = { handleMenuOpen = true },
                    ) {
                        Icon(
                            NextIcons.DragHandle,
                            contentDescription = stringResource(R.string.move_editor_toolbar),
                        )
                    }
                    NextOverflowMenu(
                        expanded = handleMenuOpen,
                        onDismissRequest = { handleMenuOpen = false },
                        visibleAnchorGap = 4.dp,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        for ((label, corner) in listOf(
                            R.string.move_editor_toolbar_top_start to Offset(
                                0f,
                                0f,
                            ),
                            R.string.move_editor_toolbar_top_end to Offset(
                                1f,
                                0f,
                            ),
                            R.string.move_playback_controls_start to Offset(
                                0f,
                                1f,
                            ),
                            R.string.move_playback_controls_end to Offset(
                                1f,
                                1f,
                            ),
                        )) {
                            NextOverflowMenuItem(
                                label = stringResource(label),
                                onClick = {
                                    handleMenuOpen = false
                                    onPositionChange(corner)
                                },
                            )
                        }
                    }
                }

                EditorToolbarButton(
                    icon = NextIcons.Reset,
                    label = stringResource(R.string.reset),
                    size = buttonSize,
                    enabled = canReset,
                    shape = RoundedCornerShape(
                        topStart = 24.dp,
                        bottomStart = 24.dp,
                        topEnd = 10.dp,
                        bottomEnd = 10.dp,
                    ),
                    onClick = onReset,
                )
                EditorToolbarButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    label = stringResource(R.string.undo),
                    size = buttonSize,
                    enabled = canUndo,
                    shape = RoundedCornerShape(10.dp),
                    onClick = onUndo,
                )
                EditorToolbarButton(
                    icon = Icons.AutoMirrored.Rounded.Redo,
                    label = stringResource(R.string.redo),
                    size = buttonSize,
                    enabled = canRedo,
                    shape = RoundedCornerShape(
                        topStart = 10.dp,
                        bottomStart = 10.dp,
                        topEnd = 24.dp,
                        bottomEnd = 24.dp,
                    ),
                    onClick = onRedo,
                )
                EditorToolbarButton(
                    icon = NextIcons.Check,
                    label = stringResource(R.string.apply),
                    size = buttonSize,
                    enabled = canApply,
                    shape = CircleShape,
                    primary = true,
                    onClick = onApply,
                )
            }
        }
    }
}

private fun advance(position: Float, delta: Float, travel: Float): Float = if (travel > 0f) {
    (position + delta / travel).coerceIn(
        0f,
        1f,
    )
} else {
    position
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorToolbarButton(
    icon: ImageVector,
    label: String,
    size: Dp,
    enabled: Boolean,
    shape: Shape,
    onClick: () -> Unit,
    primary: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        FilledTonalIconButton(
            modifier = Modifier.size(size),
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = if (primary) {
                    colors.primaryContainer
                } else {
                    colors.secondaryContainer
                },
                contentColor = if (primary) {
                    colors.onPrimaryContainer
                } else {
                    colors.onSecondaryContainer
                },
            ),
        ) {
            Icon(
                icon,
                contentDescription = label,
            )
        }
    }
}
