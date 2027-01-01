package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenu
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenuItem
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import kotlin.math.roundToInt

private val ToolbarMargin = 8.dp
private val ToolbarVerticalPadding = 5.dp
private val ToolbarButtonHeight = 36.dp

internal data class EditorToolbarAnchors(
    val title: Rect? = null,
    val titleActions: Rect? = null,
    val shortcutsBottom: Float? = null,
    val centeredPlayback: Rect? = null,
    val bottomControlsTop: Float? = null,
)

// Keep pixel distances to the nearest controls-box edges as the system bar insets change.
internal data class EditorToolbarPosition(
    val offset: Offset = Offset.Zero,
    val fromEnd: Boolean = false,
    val fromBottom: Boolean = false,
) {
    fun resolve(xTravel: Float, yTravel: Float, topAnchor: Float): Offset = Offset(
        (if (fromEnd) xTravel - offset.x else offset.x).coerceIn(
            0f,
            xTravel,
        ),
        (if (fromBottom) yTravel - offset.y else topAnchor + offset.y).coerceIn(
            0f,
            yTravel,
        ),
    )

    companion object {
        fun fromOffset(
            offset: Offset,
            xTravel: Float,
            yTravel: Float,
            topAnchor: Float,
        ): EditorToolbarPosition {
            val fromEnd = offset.x > xTravel / 2
            val fromBottom = offset.y > (topAnchor + yTravel) / 2
            return EditorToolbarPosition(
                offset = Offset(
                    if (fromEnd) xTravel - offset.x else offset.x,
                    if (fromBottom) yTravel - offset.y else offset.y - topAnchor,
                ),
                fromEnd = fromEnd,
                fromBottom = fromBottom,
            )
        }
    }
}

@Composable
internal fun FloatingControlsEditorToolbar(
    modifier: Modifier,
    position: EditorToolbarPosition?,
    isPortrait: Boolean,
    anchors: EditorToolbarAnchors,
    visible: Boolean,
    onPositionChange: (EditorToolbarPosition) -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    canApply: Boolean,
    onSwitchOrientation: (() -> Unit)?,
    onSettings: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onApply: () -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val isLtr = direction == LayoutDirection.Ltr
    val density = LocalDensity.current
    val updatePosition by rememberUpdatedState(onPositionChange)
    var handleMenuOpen by remember { mutableStateOf(false) }
    var viewport by remember { mutableStateOf(Rect.Zero) }
    val opacity by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (visible) tween(durationMillis = 150) else snap(),
        label = "Editor toolbar opacity",
    )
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

    BoxWithConstraints(
        modifier = modifier
            .padding(insets.copy(bottom = insets.playerControlsBottomPadding()))
            .padding(
                start = ToolbarMargin,
                end = ToolbarMargin,
            )
            .onGloballyPositioned { viewport = it.boundsInRoot() },
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        val horizontalPadding = 6.dp
        val gap = 4.dp
        val buttonCount = if (onSwitchOrientation == null) 5 else 6
        val spacing = gap * (buttonCount - 1) + horizontalPadding * 2
        val buttonSize = ((maxWidth - spacing) / buttonCount)
            .coerceIn(
                0.dp,
                48.dp,
            )
        val toolbarWidth = buttonSize * buttonCount + spacing
        val buttonHeight = minOf(
            ToolbarButtonHeight,
            buttonSize,
        )
        val toolbarHeight = buttonHeight + ToolbarVerticalPadding * 2
        val xTravel = with(density) { (maxWidth - toolbarWidth).coerceAtLeast(0.dp).toPx() }
        val yTravel = with(density) { (maxHeight - toolbarHeight).coerceAtLeast(0.dp).toPx() }
        val topAnchor = with(density) {
            (insets.playerControlsTopPadding() - insets.calculateTopPadding()).toPx()
        }

        // The drag area is inset, so undo its horizontal shift for the default position.
        val centerAdjustment = with(density) {
            (insets.calculateEndPadding(direction) - insets.calculateStartPadding(direction))
                .toPx() / 2
        }
        val defaultOffset = with(density) {
            defaultToolbarOffset(
                viewport = viewport,
                size = Size(
                    toolbarWidth.toPx(),
                    toolbarHeight.toPx(),
                ),
                anchors = anchors,
                centeredLeft = xTravel / 2 + if (isLtr) centerAdjustment else -centerAdjustment,
                gap = ToolbarMargin.toPx(),
                shortcutGap = (if (isPortrait) 16.dp else ToolbarMargin).toPx(),
                isPortrait = isPortrait,
                isLtr = isLtr,
            )
        }
        val currentOffset by rememberUpdatedState(
            position?.resolve(
                xTravel,
                yTravel,
                topAnchor,
            ) ?: Offset(
                if (isLtr) defaultOffset.x else xTravel - defaultOffset.x,
                defaultOffset.y,
            ),
        )
        Surface(
            modifier = Modifier.absoluteOffset {
                val x = currentOffset.x
                IntOffset(
                    (if (isLtr) x else xTravel - x).roundToInt(),
                    currentOffset.y.roundToInt(),
                )
            }.width(toolbarWidth)
                .graphicsLayer { alpha = if (visible) opacity else 0f }
                .then(
                    if (visible) {
                        Modifier
                    } else {
                        Modifier.clearAndSetSemantics {
                            hideFromAccessibility()
                        }
                    },
                ),
            shape = CircleShape,
            color = toolbarColor,
            contentColor = toolbarInk,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = horizontalPadding,
                    vertical = ToolbarVerticalPadding,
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
                            topAnchor,
                            direction,
                            visible,
                        ) {
                            if (!visible) return@pointerInput
                            var draggedOffset = Offset.Zero
                            detectDragGestures(
                                onDragStart = { draggedOffset = currentOffset },
                            ) { change, amount ->
                                change.consume()
                                val dx = if (isLtr) amount.x else -amount.x
                                draggedOffset = Offset(
                                    (draggedOffset.x + dx).coerceIn(
                                        0f,
                                        xTravel,
                                    ),
                                    (draggedOffset.y + amount.y).coerceIn(
                                        0f,
                                        yTravel,
                                    ),
                                )
                                updatePosition(
                                    EditorToolbarPosition.fromOffset(
                                        draggedOffset,
                                        xTravel,
                                        yTravel,
                                        topAnchor,
                                    ),
                                )
                            }
                        },
                        onClick = { handleMenuOpen = true },
                        enabled = visible,
                        colors = IconButtonDefaults.iconButtonColors(contentColor = toolbarInk),
                    ) {
                        Icon(
                            NextIcons.DragHandle,
                            contentDescription = stringResource(R.string.move_editor_toolbar),
                        )
                    }
                    NextOverflowMenu(
                        expanded = visible && handleMenuOpen,
                        onDismissRequest = { handleMenuOpen = false },
                        visibleAnchorGap = 4.dp,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        for ((label, corner) in listOf(
                            R.string.move_editor_toolbar_top_start to EditorToolbarPosition(),
                            R.string.move_editor_toolbar_top_end to EditorToolbarPosition(
                                fromEnd = true,
                            ),
                            R.string.move_playback_controls_start to EditorToolbarPosition(
                                fromBottom = true,
                            ),
                            R.string.move_playback_controls_end to EditorToolbarPosition(
                                fromEnd = true,
                                fromBottom = true,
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

                val leadingActionShape = RoundedCornerShape(
                    topStart = 24.dp,
                    bottomStart = 24.dp,
                    topEnd = 10.dp,
                    bottomEnd = 10.dp,
                )
                if (onSwitchOrientation != null) {
                    EditorToolbarButton(
                        icon = NextIcons.Rotation,
                        label = stringResource(
                            if (isPortrait) {
                                R.string.switch_to_landscape_controls
                            } else {
                                R.string.switch_to_portrait_controls
                            },
                        ),
                        width = buttonSize,
                        height = buttonHeight,
                        colors = historyButtonColors,
                        enabled = visible,
                        shape = leadingActionShape,
                        onClick = onSwitchOrientation,
                    )
                }
                EditorToolbarButton(
                    icon = NextIcons.Settings,
                    label = stringResource(R.string.layout_settings),
                    width = buttonSize,
                    height = buttonHeight,
                    colors = historyButtonColors,
                    enabled = visible,
                    shape = if (onSwitchOrientation == null) {
                        leadingActionShape
                    } else {
                        RoundedCornerShape(10.dp)
                    },
                    onClick = onSettings,
                )
                EditorToolbarButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    label = stringResource(R.string.undo),
                    width = buttonSize,
                    height = buttonHeight,
                    colors = historyButtonColors,
                    enabled = visible && canUndo,
                    shape = RoundedCornerShape(10.dp),
                    onClick = onUndo,
                )
                EditorToolbarButton(
                    icon = Icons.AutoMirrored.Rounded.Redo,
                    label = stringResource(R.string.redo),
                    width = buttonSize,
                    height = buttonHeight,
                    colors = historyButtonColors,
                    enabled = visible && canRedo,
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
                    enabled = visible && canApply,
                    shape = CircleShape,
                    onClick = onApply,
                )
            }
        }
    }
}

private fun defaultToolbarOffset(
    viewport: Rect,
    size: Size,
    anchors: EditorToolbarAnchors,
    centeredLeft: Float,
    gap: Float,
    shortcutGap: Float,
    isPortrait: Boolean,
    isLtr: Boolean,
): Offset {
    val maxLeft = (viewport.width - size.width).coerceAtLeast(0f)
    val maxTop = (viewport.height - size.height).coerceAtLeast(0f)
    val title = anchors.title
    val actions = anchors.titleActions
    if (!isPortrait && title != null && actions != null) {
        val left = if (isLtr) title.right + gap else title.left - gap - size.width
        val fitsBeforeActions = if (isLtr) {
            left + size.width + gap <= actions.left
        } else {
            left >= actions.right + gap
        }
        if (fitsBeforeActions && left - viewport.left in 0f..maxLeft) {
            return Offset(
                left - viewport.left,
                (title.center.y - size.height / 2 - viewport.top).coerceIn(
                    0f,
                    maxTop,
                ),
            )
        }
    }

    val shortcutsBottom = (anchors.shortcutsBottom ?: viewport.top) - viewport.top
    val playback = anchors.centeredPlayback
    val bottomLimit = anchors.bottomControlsTop?.let { it - viewport.top - size.height - gap }
        ?: maxTop
    val abovePlayback = playback?.let { it.top - viewport.top - size.height - gap } ?: maxTop
    val top = if (abovePlayback >= shortcutsBottom + gap || playback == null) {
        minOf(
            shortcutsBottom + shortcutGap,
            abovePlayback,
            bottomLimit,
        )
    } else {
        val belowPlayback = playback.bottom - viewport.top + gap
        if (belowPlayback <= bottomLimit) belowPlayback else abovePlayback
    }
    return Offset(
        centeredLeft.coerceIn(
            0f,
            maxLeft,
        ),
        top.coerceIn(
            0f,
            maxTop,
        ),
    )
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
