package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlSlot
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.canEdit
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.BottomControlSlotButton
import dev.anilbeesetti.nextplayer.core.ui.components.BottomControlsPalette
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy

@Composable
internal fun LandscapeControlsEditor(
    title: String,
    layout: BottomControlsLayout,
    onEdit: (BottomControlsEdit) -> Unit,
    onDismiss: () -> Unit,
    onMore: () -> Unit,
) {
    val orientation = BottomControlsOrientation.LANDSCAPE
    var selectedSlot by remember { mutableStateOf<BottomControlSlot?>(null) }

    fun assign(slot: BottomControlSlot, action: BottomControlAction?) {
        onEdit(
            BottomControlsEdit.Assign(
                orientation,
                slot,
                action,
            ),
        )
        selectedSlot = null
    }

    val slotButton: @Composable (BottomControlsArea, Int) -> Unit = { area, index ->
        val slot = BottomControlSlot(
            area,
            index,
        )
        BottomControlSlotButton(
            slot = slot,
            action = layout.slots(area)[index],
            orientation = orientation,
            isSelected = slot == selectedSlot,
            onClick = { selectedSlot = slot },
            onDrop = {
                assign(
                    slot,
                    it,
                )
            },
            size = 40.dp,
            inset = 0.dp,
            highlighted = true,
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(
                MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f),
            ),
        ) {
            ControlsTopView(
                title = title,
                videoDecoderMode = null,
                inlineActionCount = 0,
                onBackClick = onDismiss,
                onMoreClick = onMore,
                titleSlotContent = {
                    repeat(BottomControlsArea.TITLE.slotCount) {
                        slotButton(
                            BottomControlsArea.TITLE,
                            it,
                        )
                    }
                },
            )

            val insets = bottomControlsInsets.asPaddingValues()
            Box(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(insets.copy(top = 0.dp))
                    .padding(
                        start = BottomControlsHorizontalPadding,
                        end = BottomControlsHorizontalPadding,
                        bottom = if (insets.calculateBottomPadding() == 0.dp) 16.dp else 0.dp,
                    )
                    .height(BottomPlayPauseSize),
            ) {
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FixedControlIcon(
                        icon = R.drawable.ic_lock_open,
                        label = R.string.controls_lock,
                        modifier = Modifier.size(40.dp).padding(8.dp),
                    )
                    slotButton(
                        BottomControlsArea.BEFORE_PLAYBACK,
                        1,
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(BottomTransportSpacing),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FixedControlIcon(
                        icon = R.drawable.ic_skip_prev,
                        label = R.string.player_controls_previous,
                        modifier = Modifier.size(48.dp).padding(10.dp),
                    )
                    FixedControlIcon(
                        icon = R.drawable.ic_play,
                        label = R.string.play_pause,
                        modifier = Modifier.size(BottomPlayPauseSize).padding(8.dp),
                    )
                    FixedControlIcon(
                        icon = R.drawable.ic_skip_next,
                        label = R.string.player_controls_next,
                        modifier = Modifier.size(48.dp).padding(10.dp),
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(BottomControlsArea.AFTER_PLAYBACK.slotCount) {
                        slotButton(
                            BottomControlsArea.AFTER_PLAYBACK,
                            it,
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.align(Alignment.Center)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(0.76f)
                    .fillMaxHeight(0.56f),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = 16.dp,
                        vertical = 8.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.customize_landscape_controls),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (selectedSlot == null) {
                                    R.string.bottom_controls_edit_hint
                                } else {
                                    R.string.bottom_controls_choose_action
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        BottomControlsPalette(
                            orientation = orientation,
                            onClick = { action ->
                                val slot = selectedSlot
                                if (slot != null) {
                                    assign(
                                        slot,
                                        action,
                                    )
                                } else {
                                    selectedSlot =
                                        layout.slotOf(action)?.takeIf(orientation::canEdit)
                                }
                            },
                        )
                    }
                    val slot = selectedSlot
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (slot != null && layout.slots(slot.area)[slot.index] != null) {
                            TextButton(onClick = {
                                assign(
                                    slot,
                                    null,
                                )
                            }) {
                                Text(stringResource(R.string.remove))
                            }
                        }
                        Button(onClick = onDismiss) { Text(stringResource(R.string.done)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FixedControlIcon(icon: Int, label: Int, modifier: Modifier) {
    Icon(
        painter = painterResource(icon),
        contentDescription = stringResource(label),
        modifier = modifier,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
