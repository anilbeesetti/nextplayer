package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.QuickSettingsSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.QuickSettingsSheet
import dev.anilbeesetti.nextplayer.core.ui.components.bottomControlPainter
import dev.anilbeesetti.nextplayer.core.ui.components.labelRes
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.state.PlayerSystemBarsEffect

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ControlSlotOptionsSheet(
    selectedAction: BottomControlAction?,
    isPipSupported: Boolean,
    chaptersAreFixed: Boolean,
    showSystemBars: Boolean,
    onDismiss: () -> Unit,
    onSelect: (BottomControlAction?) -> Unit,
) {
    val options = remember(
        isPipSupported,
        chaptersAreFixed,
    ) {
        listOf(null) + BottomControlAction.entries.filter { action ->
            action != BottomControlAction.LOCK &&
                (isPipSupported || action != BottomControlAction.PIP) &&
                (!chaptersAreFixed || action != BottomControlAction.CHAPTERS)
        }
    }
    var selection by remember { mutableStateOf(selectedAction) }
    var isClosing by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val optionColors = ListItemDefaults.segmentedColors(
        containerColor = colors.surfaceContainerHigh,
        selectedContainerColor = colors.primaryContainer,
        selectedContentColor = colors.onPrimaryContainer,
    )

    QuickSettingsSheet(
        onDismiss = onDismiss,
        horizontalPadding = 16.dp,
        reserveSystemBarSpace = true,
    ) { closeSheet ->
        PlayerSystemBarsEffect(showBars = showSystemBars)
        QuickSettingsSectionTitle(
            text = stringResource(R.string.bottom_controls_choose_action),
            topPadding = 0.dp,
            bottomPadding = 12.dp,
        )
        Column(
            modifier = Modifier.selectableGroup().tvListFocus(),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            options.forEachIndexed { index, action ->
                val selected = action == selection
                NextSegmentedListItem(
                    selected = selected,
                    isFirstItem = index == 0,
                    isLastItem = index == options.lastIndex,
                    colors = optionColors,
                    leadingContent = {
                        Icon(
                            painter = if (action == null) {
                                rememberVectorPainter(NextIcons.Block)
                            } else {
                                bottomControlPainter(action)
                            },
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    },
                    trailingContent = if (selected) {
                        {
                            Icon(
                                imageVector = NextIcons.Check,
                                contentDescription = null,
                                tint = colors.onPrimaryContainer,
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        if (!isClosing) {
                            isClosing = true
                            if (!selected) {
                                selection = action
                                onSelect(action)
                            }
                            closeSheet()
                        }
                    },
                    content = {
                        Text(
                            text = stringResource(action?.labelRes ?: R.string.none),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                )
            }
        }
    }
}
