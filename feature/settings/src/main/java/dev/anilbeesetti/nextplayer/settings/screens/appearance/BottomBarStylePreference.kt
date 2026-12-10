package dev.anilbeesetti.nextplayer.settings.screens.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.BottomBarStyle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextSwitch
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.components.rememberSwitchHapticFeedback
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.settings.composables.PreferencePreviewOption

@Composable
internal fun BottomBarStylePreference(
    selectedStyle: BottomBarStyle,
    onSelect: (BottomBarStyle) -> Unit,
    useBlur: Boolean,
    onToggleBlur: () -> Unit,
) {
    val switchHapticFeedback = rememberSwitchHapticFeedback()
    Column {
        PreferenceItem(
            title = stringResource(R.string.bottom_bar_title),
            description = stringResource(R.string.bottom_bar_description),
            icon = NextIcons.NavigationBar,
            enabled = true,
            isFirstItem = true,
            belowContent = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BottomBarStyle.entries.forEach { style ->
                        val colors = MaterialTheme.colorScheme
                        PreferencePreviewOption(
                            label = stringResource(
                                when (style) {
                                    BottomBarStyle.FLOATING -> R.string.bottom_bar_floating
                                    BottomBarStyle.MATERIAL -> R.string.bottom_bar_material
                                },
                            ),
                            selected = style == selectedStyle,
                            onClick = { onSelect(style) },
                            modifier = Modifier.weight(1f),
                        ) {
                            val floating = style == BottomBarStyle.FLOATING
                            Row(
                                modifier = if (floating) {
                                    Modifier
                                        .padding(bottom = 8.dp)
                                        .background(
                                            colors.surfaceContainerHigh,
                                            CircleShape,
                                        )
                                } else {
                                    Modifier
                                        .fillMaxWidth()
                                        .background(colors.surfaceContainerHigh)
                                }.align(
                                    Alignment.BottomCenter,
                                ).height(20.dp).padding(horizontal = 8.dp),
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
                        }
                    }
                }
            },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainer)
        PreferenceItem(
            modifier = Modifier
                .tvFocusRing(shape = MaterialTheme.shapes.large)
                .toggleable(
                    value = useBlur,
                    role = Role.Switch,
                    onValueChange = {
                        switchHapticFeedback()
                        onToggleBlur()
                    },
                ),
            title = stringResource(R.string.bottom_bar_background_blur),
            description = stringResource(R.string.bottom_bar_background_blur_description),
            icon = NextIcons.Blur,
            enabled = true,
            isLastItem = true,
            trailingContent = {
                NextSwitch(
                    checked = useBlur,
                    onCheckedChange = null,
                )
            },
        )
    }
}
