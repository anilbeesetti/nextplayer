package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.QuickSettingsSheet
import dev.anilbeesetti.nextplayer.core.ui.components.bottomControlPainter
import dev.anilbeesetti.nextplayer.core.ui.components.labelRes
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.state.PlayerSystemBarsEffect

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
    QuickSettingsSheet(
        onDismiss = onDismiss,
        horizontalPadding = 16.dp,
        reserveSystemBarSpace = true,
    ) { closeSheet ->
        PlayerSystemBarsEffect(showBars = showSystemBars)
        Text(
            text = stringResource(R.string.bottom_controls_choose_action),
            modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().selectableGroup().tvListFocus(),
        ) {
            val columnGap = 8.dp
            val columns = ((maxWidth + columnGap) / (76.dp + columnGap)).toInt().coerceIn(
                1,
                6,
            )
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                options.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(columnGap)) {
                        row.forEach { action ->
                            ControlOptionButton(
                                action = action,
                                selected = action == selection,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (!isClosing) {
                                        isClosing = true
                                        if (action != selection) {
                                            selection = action
                                            onSelect(action)
                                        }
                                        closeSheet()
                                    }
                                },
                            )
                        }
                        repeat(columns - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlOptionButton(
    action: BottomControlAction?,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier.clip(MaterialTheme.shapes.large).selectable(
            selected = selected,
            role = Role.RadioButton,
            onClick = onClick,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier.size(76.dp)
                .border(
                    width = 2.dp,
                    color = if (selected) colors.primary else Color.Transparent,
                    shape = CircleShape,
                )
                .padding(4.dp)
                .background(
                    color = colors.surfaceContainerHighest,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = if (action == null) {
                    rememberVectorPainter(NextIcons.Block)
                } else {
                    bottomControlPainter(action)
                },
                contentDescription = null,
                modifier = Modifier.size(30.dp),
                tint = colors.onSurface,
            )
        }
        Text(
            text = stringResource(action?.labelRes ?: R.string.none),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
    }
}
