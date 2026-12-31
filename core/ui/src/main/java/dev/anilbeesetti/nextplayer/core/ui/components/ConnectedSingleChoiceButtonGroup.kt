package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun <T> ConnectedSingleChoiceButtonGroup(
    options: List<T>,
    selectedOption: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    icon: ((T) -> ImageVector)? = null,
    enabled: Boolean = true,
    notifyOnReselect: Boolean = false,
    contentPadding: PaddingValues? = null,
) {
    if (options.isEmpty()) return

    val colors = ToggleButtonDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
    val labels = options.map { label(it) }
    val padding = contentPadding ?: ToggleButtonDefaults.contentPaddingFor(
        buttonSize = ToggleButtonDefaults.size,
        hasStartIcon = icon != null,
    )
    val compressionLimit = padding.calculateEndPadding(LocalLayoutDirection.current)
    ButtonGroup(
        overflowIndicator = {
            ButtonGroupDefaults.OverflowIndicator(
                menuState = it,
                enabled = enabled,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(36.dp)
                    .padding(end = 4.dp)
                    .tvFocusRing(),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
        modifier = Modifier
            .fillMaxWidth()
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
                                ToggleButtonDefaults.shapesFor(ToggleButtonDefaults.size)
                            } else {
                                ButtonGroupDefaults.connectedLeadingButtonShapes()
                            }

                            options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()

                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }
                        val iconVector = icon?.invoke(option)
                        val focusShape = if (isSelected) shapes.checkedShape else shapes.shape
                        ToggleButton(
                            checked = isSelected,
                            onCheckedChange = { if (it || notifyOnReselect) onSelect(option) },
                            enabled = enabled,
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(
                                    interactionSource = source,
                                    compressionLimit = compressionLimit,
                                )
                                .tvFocusRing(shape = focusShape)
                                .semantics {
                                    role = Role.RadioButton
                                    selected = isSelected
                                },
                            icon = if (iconVector != null) {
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
                            Text(
                                text = optionLabel,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                menuContent = { menu ->
                    NextOverflowMenuItem(
                        label = optionLabel,
                        icon = icon?.invoke(option),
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
