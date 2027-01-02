package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@Composable
internal fun ControlsEditorChrome(
    windowWidth: Dp,
    windowHeight: Dp,
    orientation: BottomControlsOrientation,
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
    val isPortrait = orientation == BottomControlsOrientation.PORTRAIT
    val shortSide = minOf(
        windowWidth,
        windowHeight,
    )
    val longSide = maxOf(
        windowWidth,
        windowHeight,
    )
    val playbackWidth = if (isPortrait) shortSide else longSide
    val playbackHeight = if (isPortrait) longSide else shortSide
    val aspectRatio = playbackWidth / playbackHeight
    val previewTag = if (isPortrait) "portrait-controls-preview" else "landscape-controls-preview"

    @Composable
    fun CancelButton(modifier: Modifier = Modifier) {
        FilledTonalButton(
            modifier = modifier.then(cancelModifier).tvFocusRing(),
            onClick = onCancel,
            enabled = actionsEnabled,
        ) {
            Text(stringResource(R.string.cancel))
        }
    }

    @Composable
    fun ApplyButton(modifier: Modifier = Modifier) {
        Button(
            modifier = modifier.tvFocusRing(),
            onClick = onApply,
            enabled = actionsEnabled && canApply,
        ) {
            Text(stringResource(R.string.apply))
        }
    }

    @Composable
    fun Preview(modifier: Modifier) {
        BoxWithConstraints(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            val previewWidth = minOf(
                maxWidth,
                maxHeight * aspectRatio,
            )
            if (previewWidth > 0.dp) {
                val density = LocalDensity.current
                val frameShape = RoundedCornerShape(24.dp)
                Box(
                    previewFrameModifier.width(previewWidth).aspectRatio(aspectRatio)
                        .clip(frameShape)
                        .testTag(previewTag),
                ) {
                    // Keep the playback layout's dp width and measure touch targets in preview pixels.
                    CompositionLocalProvider(
                        LocalDensity provides Density(
                            density = density.density * (previewWidth / playbackWidth),
                            fontScale = density.fontScale,
                        ),
                    ) {
                        preview(Modifier.fillMaxSize())
                    }
                    Box(
                        revealControls.matchParentSize().border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            frameShape,
                        ),
                    )
                }
            }
        }
    }

    @Composable
    fun HistoryActions(modifier: Modifier, inlineLabels: Boolean) {
        ControlsEditorAction(
            icon = NextIcons.Settings,
            label = stringResource(R.string.settings),
            enabled = actionsEnabled,
            modifier = modifier,
            inlineLabel = inlineLabels,
            onClick = onSettings,
        )
        ControlsEditorAction(
            icon = Icons.AutoMirrored.Rounded.Undo,
            label = stringResource(R.string.undo),
            enabled = actionsEnabled && canUndo,
            modifier = modifier,
            inlineLabel = inlineLabels,
            onClick = onUndo,
        )
        ControlsEditorAction(
            icon = Icons.AutoMirrored.Rounded.Redo,
            label = stringResource(R.string.redo),
            enabled = actionsEnabled && canRedo,
            modifier = modifier,
            inlineLabel = inlineLabels,
            onClick = onRedo,
        )
    }

    if (windowWidth > windowHeight) {
        Row(
            modifier = Modifier.fillMaxSize().safeDrawingPadding()
                .padding(
                    horizontal = 16.dp,
                    vertical = 8.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Preview(Modifier.weight(1f).fillMaxSize())
            Column(
                modifier = revealControls.width(148.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CancelButton(Modifier.fillMaxWidth())
                ApplyButton(Modifier.fillMaxWidth())
                HistoryActions(
                    Modifier.fillMaxWidth(),
                    inlineLabels = true,
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding()
                .padding(vertical = if (isPortrait) 8.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(if (isPortrait) 12.dp else 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = revealControls.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CancelButton()
                ApplyButton()
            }
            Preview(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp))
            Row(
                revealControls
                    .then(if (isPortrait) Modifier else Modifier.widthIn(max = 420.dp))
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
            ) {
                HistoryActions(
                    Modifier.weight(1f),
                    inlineLabels = false,
                )
            }
        }
    }
}

@Composable
private fun ControlsEditorAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    modifier: Modifier,
    inlineLabel: Boolean,
    onClick: () -> Unit,
) {
    if (inlineLabel) {
        FilledTonalButton(
            modifier = modifier.tvFocusRing(),
            onClick = onClick,
            enabled = enabled,
            contentPadding = PaddingValues(
                horizontal = 12.dp,
                vertical = 8.dp,
            ),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                modifier = Modifier.padding(start = 8.dp).clearAndSetSemantics {},
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        return
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilledTonalIconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(48.dp).tvFocusRing(),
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
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
