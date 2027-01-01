package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@Composable
internal fun PortraitControlsEditorChrome(
    windowWidth: Dp,
    windowHeight: Dp,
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
    previewFrameModifier: Modifier = Modifier,
    preview: @Composable (Modifier) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = revealControls.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                modifier = cancelModifier,
                onClick = onCancel,
                enabled = actionsEnabled,
            ) {
                Text(stringResource(R.string.cancel))
            }
            Button(
                onClick = onApply,
                enabled = actionsEnabled && canApply,
            ) {
                Text(stringResource(R.string.apply))
            }
        }
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val portraitWidth = minOf(
                windowWidth,
                windowHeight,
            )
            val portraitHeight = maxOf(
                windowWidth,
                windowHeight,
            )
            val aspectRatio = portraitWidth / portraitHeight
            val previewWidth = minOf(
                maxWidth,
                maxHeight * aspectRatio,
            )
            if (previewWidth > 0.dp) {
                val density = LocalDensity.current
                val frameShape = RoundedCornerShape(24.dp)
                val frameBackground = if (previewFrameModifier == Modifier) {
                    Modifier
                } else {
                    Modifier.background(Color.Black)
                }
                Box(
                    previewFrameModifier.width(previewWidth).aspectRatio(aspectRatio)
                        .clip(frameShape)
                        .then(frameBackground)
                        .testTag("portrait-controls-preview"),
                ) {
                    // Keep the playback layout's dp width and measure touch targets in preview pixels.
                    CompositionLocalProvider(
                        LocalDensity provides Density(
                            density = density.density * (previewWidth / portraitWidth),
                            fontScale = density.fontScale,
                        ),
                    ) {
                        preview(Modifier.fillMaxSize())
                    }
                    Box(
                        revealControls.matchParentSize().border(
                            1.dp,
                            Color.White.copy(alpha = 0.2f),
                            frameShape,
                        ),
                    )
                }
            }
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
