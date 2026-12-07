package dev.anilbeesetti.nextplayer.settings.screens.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.BottomBarStyle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextSwitch
import dev.anilbeesetti.nextplayer.core.ui.components.preferenceTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing

@Composable
internal fun BottomBarStylePreference(
    selectedStyle: BottomBarStyle,
    onSelect: (BottomBarStyle) -> Unit,
    useBlur: Boolean,
    onToggleBlur: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column {
            Text(
                text = stringResource(R.string.bottom_bar_title),
                modifier = Modifier.padding(
                    start = 16.dp,
                    top = 16.dp,
                    end = 16.dp,
                ),
                style = preferenceTitleStyle,
            )
            Text(
                text = stringResource(R.string.bottom_bar_description),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BottomBarStyle.entries.forEach { style ->
                    val selected = style == selectedStyle
                    val interactionSource = remember { MutableInteractionSource() }
                    val colors = MaterialTheme.colorScheme
                    val shape = MaterialTheme.shapes.medium
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusRing(shape = shape)
                            .clip(shape)
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { onSelect(style) },
                                interactionSource = interactionSource,
                                indication = null,
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp)
                                .clip(shape)
                                .background(colors.surfaceContainerLowest)
                                .indication(
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = false),
                                )
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) colors.primary else colors.outlineVariant,
                                    shape = shape,
                                ),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            val floating = style == BottomBarStyle.FLOATING
                            Row(
                                modifier = if (floating) {
                                    Modifier.padding(bottom = 8.dp)
                                } else {
                                    Modifier
                                },
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = if (floating) {
                                        Modifier.background(
                                            colors.surfaceContainerHigh,
                                            CircleShape,
                                        )
                                    } else {
                                        Modifier
                                            .fillMaxWidth()
                                            .background(colors.surfaceContainerHigh)
                                    }.height(20.dp).padding(horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(
                                        6.dp,
                                        Alignment.CenterHorizontally,
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    repeat(4) { index ->
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .background(
                                                    color = if (index == 0) {
                                                        colors.primary
                                                    } else {
                                                        colors.outline
                                                    },
                                                    shape = CircleShape,
                                                ),
                                        )
                                    }
                                }
                                if (floating) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .background(
                                                colors.primaryContainer,
                                                MaterialTheme.shapes.small,
                                            ),
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(
                                when (style) {
                                    BottomBarStyle.FLOATING -> R.string.bottom_bar_floating
                                    BottomBarStyle.MATERIAL -> R.string.bottom_bar_material
                                },
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.primary else colors.onSurfaceVariant,
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainer)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusRing(shape = MaterialTheme.shapes.large)
                    .toggleable(
                        value = useBlur,
                        role = Role.Switch,
                        onValueChange = { onToggleBlur() },
                    )
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bottom_bar_background_blur),
                        style = preferenceTitleStyle,
                    )
                    Text(
                        text = stringResource(R.string.bottom_bar_background_blur_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                NextSwitch(
                    checked = useBlur,
                    onCheckedChange = null,
                )
            }
        }
    }
}
