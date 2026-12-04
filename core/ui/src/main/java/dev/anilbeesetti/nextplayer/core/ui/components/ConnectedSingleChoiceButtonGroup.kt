package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Composable
fun <T> ConnectedSingleChoiceButtonGroup(
    options: List<T>,
    selectedOption: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    icon: ((T) -> ImageVector)? = null,
    scrollState: ScrollState? = null,
) {
    val scrollModifier = if (scrollState == null) {
        Modifier
    } else {
        Modifier
            .fadingScrollEdges(
                scrollState = scrollState,
                edgeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            )
            .horizontalScroll(scrollState)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(scrollModifier)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option == selectedOption
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            val iconVector = icon?.invoke(option)
            ToggleButton(
                checked = isSelected,
                onCheckedChange = { if (it) onSelect(option) },
                modifier = (if (scrollState == null) Modifier.weight(1f) else Modifier)
                    .tvFocusRing(shape = if (isSelected) shapes.checkedShape else shapes.shape)
                    .semantics {
                        role = Role.RadioButton
                        selected = isSelected
                    },
                icon = if (iconVector == null) {
                    null
                } else {
                    {
                        Icon(
                            imageVector = iconVector,
                            contentDescription = null,
                        )
                    }
                },
                shapes = shapes,
            ) {
                Text(
                    text = label(option),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun Modifier.fadingScrollEdges(scrollState: ScrollState, edgeColor: Color): Modifier =
    drawWithCache {
        val fadeWidth = minOf(
            20.dp.toPx(),
            size.width / 2,
        )
        val fadeSize = Size(
            width = fadeWidth,
            height = size.height,
        )
        val rightEdge = size.width - fadeWidth
        val leftFade = Brush.horizontalGradient(
            colors = listOf(
                edgeColor,
                edgeColor.copy(alpha = 0f),
            ),
            endX = fadeWidth,
        )
        val rightFade = Brush.horizontalGradient(
            colors = listOf(
                edgeColor.copy(alpha = 0f),
                edgeColor,
            ),
            startX = rightEdge,
            endX = size.width,
        )
        val isLtr = layoutDirection == LayoutDirection.Ltr
        onDrawWithContent {
            drawContent()
            val backward = scrollState.canScrollBackward
            val forward = scrollState.canScrollForward
            val canScrollLeft = if (isLtr) backward else forward
            val canScrollRight = if (isLtr) forward else backward
            if (canScrollLeft) {
                drawRect(
                    brush = leftFade,
                    size = fadeSize,
                )
            }
            if (canScrollRight) {
                drawRect(
                    brush = rightFade,
                    topLeft = Offset(
                        x = rightEdge,
                        y = 0f,
                    ),
                    size = fadeSize,
                )
            }
        }
    }
