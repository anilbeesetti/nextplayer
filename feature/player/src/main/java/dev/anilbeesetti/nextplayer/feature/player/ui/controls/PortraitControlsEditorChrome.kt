package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@Composable
internal fun PortraitControlsEditorChrome(
    revealControls: Modifier,
    cancelModifier: Modifier,
    actionsEnabled: Boolean,
    canApply: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onCancel: () -> Unit,
    onApply: () -> Unit,
    onSettings: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    preview: @Composable (Modifier) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = revealControls.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                modifier = cancelModifier,
                onClick = onCancel,
                enabled = actionsEnabled,
            ) {
                Text(stringResource(R.string.cancel))
            }
            Text(
                text = stringResource(R.string.portrait_player_layout),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Button(
                onClick = onApply,
                enabled = actionsEnabled && canApply,
            ) {
                Text(stringResource(R.string.apply))
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            Box(
                revealControls.matchParentSize().padding(horizontal = 8.dp).border(
                    1.dp,
                    Color.White.copy(alpha = 0.2f),
                    RoundedCornerShape(24.dp),
                ),
            )
            preview(Modifier.fillMaxSize().clipToBounds())
        }
        Row(revealControls.fillMaxWidth().padding(horizontal = 32.dp)) {
            PortraitEditorAction(
                icon = NextIcons.Settings,
                label = stringResource(R.string.settings),
                enabled = actionsEnabled,
                modifier = Modifier.weight(1f),
                onClick = onSettings,
            )
            PortraitEditorAction(
                icon = Icons.AutoMirrored.Rounded.Undo,
                label = stringResource(R.string.undo),
                enabled = actionsEnabled && canUndo,
                modifier = Modifier.weight(1f),
                onClick = onUndo,
            )
            PortraitEditorAction(
                icon = Icons.AutoMirrored.Rounded.Redo,
                label = stringResource(R.string.redo),
                enabled = actionsEnabled && canRedo,
                modifier = Modifier.weight(1f),
                onClick = onRedo,
            )
        }
    }
}

@Composable
private fun PortraitEditorAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilledTonalIconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
            )
        }
        Text(
            text = label,
            modifier = Modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = if (enabled) 1f else 0.38f),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
