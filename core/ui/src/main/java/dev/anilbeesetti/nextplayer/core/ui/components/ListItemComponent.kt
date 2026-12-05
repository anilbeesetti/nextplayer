package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NextSegmentedListItem(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    isFirstItem: Boolean = false,
    isLastItem: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    colors: ListItemColors = ListItemDefaults.segmentedColors(),
    shapes: ListItemShapes = ListItemDefaults.shapes(),
    leadingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    overlineContent: @Composable (() -> Unit)? = null,
    supportingContent: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    animateSelection: Boolean = false,
) {
    val overrideShape = MaterialTheme.shapes.large

    val focusInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val isFocused by focusInteractionSource.collectIsFocusedAsState()
    val focusScale by animateFloatAsState(
        targetValue = if (isFocused) 1.01f else 1f,
        label = "focusScale",
    )

    val itemShapes = remember(
        isFirstItem,
        isLastItem,
        shapes,
    ) {
        val defaultBaseShape = shapes.shape
        if (defaultBaseShape is CornerBasedShape) {
            shapes.copy(
                shape = defaultBaseShape.copy(
                    topStart =
                        overrideShape.topStart.takeIf { isFirstItem }
                            ?: defaultBaseShape.topStart,
                    topEnd =
                        overrideShape.topEnd.takeIf { isFirstItem } ?: defaultBaseShape.topEnd,
                    bottomStart =
                        overrideShape.bottomStart.takeIf { isLastItem }
                            ?: defaultBaseShape.bottomStart,
                    bottomEnd =
                        overrideShape.bottomEnd.takeIf { isLastItem }
                            ?: defaultBaseShape.bottomEnd,
                ),
            )
        } else {
            shapes
        }
    }

    val selectionScale = if (animateSelection) {
        animateFloatAsState(
            targetValue = if (selected) 0.98f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow,
            ),
            label = "Media selection scale",
        ).value
    } else {
        1f
    }
    val selectionBorderWidth = if (animateSelection) {
        animateDpAsState(
            targetValue = if (selected) 2.5.dp else 0.dp,
            animationSpec = tween(250),
            label = "Media selection outline",
        ).value
    } else {
        0.dp
    }
    val borderWidth = if (isFocused) {
        selectionBorderWidth.coerceAtLeast(2.dp)
    } else {
        selectionBorderWidth
    }

    SegmentedListItem(
        modifier = modifier
            .zIndex(zIndex = if (isFocused) 1f else 0f)
            .scale(scale = focusScale * selectionScale)
            .then(
                other = if (borderWidth > 0.dp) {
                    Modifier.border(
                        width = borderWidth,
                        color = MaterialTheme.colorScheme.primary,
                        shape = if (animateSelection) itemShapes.shape else overrideShape,
                    )
                } else {
                    Modifier
                },
            ),
        selected = selected,
        onClick = onClick,
        onLongClick = onLongClick,
        enabled = enabled,
        verticalAlignment = Alignment.CenterVertically,
        shapes = if (animateSelection) {
            // Keep the animated outline on the same contour as the item.
            itemShapes.copy(
                selectedShape = itemShapes.shape,
                pressedShape = itemShapes.shape,
                focusedShape = itemShapes.shape,
                hoveredShape = itemShapes.shape,
            )
        } else {
            itemShapes
        },
        colors = colors,
        contentPadding = contentPadding,
        leadingContent = leadingContent,
        supportingContent = supportingContent,
        trailingContent = trailingContent,
        overlineContent = overlineContent,
        interactionSource = focusInteractionSource,
        content = content,
    )
}

@Composable
fun ListSectionTitle(
    modifier: Modifier = Modifier,
    text: String,
    contentPadding: PaddingValues = PaddingValues(
        start = 12.dp,
        top = 20.dp,
        bottom = 10.dp,
    ),
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Text(
        text = text,
        modifier = modifier.padding(paddingValues = contentPadding),
        color = color,
        style = MaterialTheme.typography.labelLarge,
    )
}
