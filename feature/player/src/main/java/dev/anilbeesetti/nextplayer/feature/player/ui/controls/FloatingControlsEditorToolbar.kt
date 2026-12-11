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
import androidx.compose.material3.IconButtonColors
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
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
    position: Offset?,
    canvasTop: Float,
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
    val updatePosition by rememberUpdatedState(onPositionChange)
    var handleMenuOpen by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val darkSurface = colors.surface.luminance() < 0.5f
    val toolbarColor = if (darkSurface) colors.inverseSurface else colors.surfaceContainerHighest
    val toolbarInk = if (darkSurface) colors.inverseOnSurface else colors.onSurface
    val disabledContainer = lerp(
        toolbarColor,
        toolbarInk,
        0.08f,
    )
    val disabledInk = lerp(
        toolbarColor,
        toolbarInk,
        0.38f,
    )
    val historyButtonColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = lerp(
            toolbarColor,
            toolbarInk,
            0.12f,
        ),
        contentColor = toolbarInk,
        disabledContainerColor = disabledContainer,
        disabledContentColor = disabledInk,
    )
    val applyButtonColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = if (darkSurface) colors.inversePrimary else colors.primary,
        contentColor = toolbarColor,
        disabledContainerColor = disabledContainer,
        disabledContentColor = disabledInk,
    )
    val insets = playerControlsInsets.asPaddingValues()
    val margin = 8.dp

    BoxWithConstraints(
        modifier = modifier.padding(insets).padding(margin),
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
        val buttonHeight = minOf(
            36.dp,
            buttonSize,
        )
        val toolbarHeight = buttonHeight + verticalPadding * 2
        val xTravel = with(density) { (maxWidth - toolbarWidth).coerceAtLeast(0.dp).toPx() }
        val yTravel = with(density) { (maxHeight - toolbarHeight).coerceAtLeast(0.dp).toPx() }

        // Start at the top of the canvas, clear of the title and shortcut slots.
        val defaultTop = canvasTop - with(density) { insets.calculateTopPadding().toPx() }
        val initialY = if (yTravel > 0f) {
            (defaultTop / yTravel).coerceIn(
                0f,
                1f,
            )
        } else {
            0f
        }
        val placement = position ?: Offset(
            0.5f,
            initialY,
        )
        val currentPosition by rememberUpdatedState(placement)

        Surface(
            modifier = Modifier.absoluteOffset {
                val x = if (isLtr) placement.x else 1f - placement.x
                IntOffset(
                    (x * xTravel).roundToInt(),
                    (placement.y * yTravel).roundToInt(),
                )
            }.width(toolbarWidth),
            shape = CircleShape,
            color = toolbarColor,
            contentColor = toolbarInk,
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
                        modifier = Modifier.size(
                            buttonSize,
                            buttonHeight,
                        ).pointerInput(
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
                        colors = IconButtonDefaults.iconButtonColors(contentColor = toolbarInk),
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
                    width = buttonSize,
                    height = buttonHeight,
                    colors = historyButtonColors,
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
                    width = buttonSize,
                    height = buttonHeight,
                    colors = historyButtonColors,
                    enabled = canUndo,
                    shape = RoundedCornerShape(10.dp),
                    onClick = onUndo,
                )
                EditorToolbarButton(
                    icon = Icons.AutoMirrored.Rounded.Redo,
                    label = stringResource(R.string.redo),
                    width = buttonSize,
                    height = buttonHeight,
                    colors = historyButtonColors,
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
                    width = buttonSize,
                    height = buttonHeight,
                    colors = applyButtonColors,
                    enabled = canApply,
                    shape = CircleShape,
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
    width: Dp,
    height: Dp,
    colors: IconButtonColors,
    enabled: Boolean,
    shape: Shape,
    onClick: () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        FilledTonalIconButton(
            modifier = Modifier.size(
                width,
                height,
            ),
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            colors = colors,
        ) {
            Icon(
                icon,
                contentDescription = label,
            )
        }
    }
}
