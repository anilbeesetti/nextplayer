package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ConnectedSingleChoiceButtonGroup(
    options: List<T>,
    selectedOption: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    icon: ((T) -> ImageVector)? = null,
    stacked: Boolean = false,
    enabled: Boolean = true,
    notifyOnReselect: Boolean = false,
    contentPadding: PaddingValues? = null,
    colors: ToggleButtonColors = ToggleButtonDefaults.colors(),
) {
    if (options.isEmpty()) return

    val labels = options.map { label(it) }
    val buttonSize = if (stacked) ToggleButtonSize.Medium else ToggleButtonDefaults.size
    val labelStyle = MaterialTheme.typography.labelMedium
    val iconSpacing = ButtonDefaults.iconSpacingFor(buttonSize.height)
    val direction = LocalLayoutDirection.current
    val padding = contentPadding ?: ToggleButtonDefaults.contentPaddingFor(
        buttonSize = buttonSize,
        hasStartIcon = icon != null && !stacked,
    )
    val compressionLimit = padding.calculateEndPadding(direction)
    val buttonWidth = if (stacked) {
        val textMeasurer = rememberTextMeasurer()
        val labelWidth = labels.maxOf {
            textMeasurer.measure(
                text = it,
                style = labelStyle,
                maxLines = 1,
            ).size.width
        }
        with(LocalDensity.current) {
            val horizontalPadding = padding.calculateStartPadding(direction).roundToPx() +
                compressionLimit.roundToPx()
            val contentWidth = maxOf(
                labelWidth,
                24.dp.roundToPx(),
            )
            (contentWidth + horizontalPadding).toDp()
        }
    } else {
        null
    }
    val scrollModifier = if (stacked) {
        val scrollState = rememberScrollState()
        Modifier
            .fadingScrollEdges(
                scrollState = scrollState,
                edgeColor = BottomSheetDefaults.ContainerColor,
            )
            .horizontalScroll(scrollState)
    } else {
        Modifier
    }
    ButtonGroup(
        overflowIndicator = {
            ButtonGroupDefaults.OverflowIndicator(
                menuState = it,
                enabled = enabled,
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .then(scrollModifier)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option == selectedOption
            val optionLabel = labels[index]
            customItem(
                buttonGroupContent = {
                    key(option) {
                        val source = remember { MutableInteractionSource() }
                        val shapes = when (index) {
                            0 -> if (options.size == 1) {
                                ToggleButtonDefaults.shapesFor(buttonSize)
                            } else {
                                ButtonGroupDefaults.connectedLeadingButtonShapes()
                            }

                            options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()

                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }
                        val iconVector = icon?.invoke(option)
                        val focusShape = if (isSelected) shapes.checkedShape else shapes.shape
                        val sizeModifier = if (buttonWidth == null) {
                            Modifier.weight(1f)
                        } else {
                            Modifier.width(buttonWidth)
                        }
                        ToggleButton(
                            checked = isSelected,
                            onCheckedChange = { if (it || notifyOnReselect) onSelect(option) },
                            enabled = enabled,
                            modifier = sizeModifier
                                .animateWidth(
                                    interactionSource = source,
                                    compressionLimit = compressionLimit,
                                )
                                .tvFocusRing(shape = focusShape)
                                .semantics {
                                    role = Role.RadioButton
                                    selected = isSelected
                                },
                            buttonSize = buttonSize,
                            icon = if (iconVector != null && !stacked) {
                                {
                                    Icon(
                                        imageVector = iconVector,
                                        contentDescription = null,
                                    )
                                }
                            } else {
                                null
                            },
                            shapes = shapes,
                            colors = colors,
                            contentPadding = padding,
                            interactionSource = source,
                        ) {
                            if (stacked) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(iconSpacing),
                                ) {
                                    if (iconVector != null) {
                                        Icon(
                                            imageVector = iconVector,
                                            contentDescription = null,
                                        )
                                    }
                                    Text(
                                        text = optionLabel,
                                        style = labelStyle,
                                        softWrap = false,
                                        overflow = TextOverflow.Visible,
                                    )
                                }
                            } else {
                                Text(
                                    text = optionLabel,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                },
                menuContent = { menu ->
                    DropdownMenuItem(
                        text = { Text(optionLabel) },
                        enabled = enabled,
                        onClick = {
                            onSelect(option)
                            menu.dismiss()
                        },
                    )
                },
            )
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
