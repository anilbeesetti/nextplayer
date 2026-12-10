package dev.anilbeesetti.nextplayer.settings.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.PlayerControlsLayout
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.settings.composables.PreferencePreviewOption

@Composable
internal fun PlayerControlsLayoutPreference(
    selectedLayout: PlayerControlsLayout,
    onSelect: (PlayerControlsLayout) -> Unit,
) {
    PreferenceItem(
        title = stringResource(R.string.player_controls_layout),
        description = stringResource(R.string.player_controls_layout_description),
        icon = NextIcons.NavigationBar,
        enabled = true,
        belowContent = {
            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PlayerControlsLayout.entries.forEach { layout ->
                    val label = when (layout) {
                        PlayerControlsLayout.CENTERED -> R.string.player_controls_layout_centered
                        PlayerControlsLayout.BOTTOM -> R.string.player_controls_layout_bottom
                    }
                    PreferencePreviewOption(
                        label = stringResource(label),
                        selected = layout == selectedLayout,
                        onClick = { onSelect(layout) },
                        modifier = Modifier.weight(1f),
                    ) {
                        PlayerControlsLayoutPreview(layout = layout)
                    }
                }
            }
        },
    )
}

@Composable
private fun BoxScope.PlayerControlsLayoutPreview(layout: PlayerControlsLayout) {
    val colors = MaterialTheme.colorScheme
    val bottomControls = layout == PlayerControlsLayout.BOTTOM
    Column(
        modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            Modifier.width(30.dp).height(4.dp).background(
                colors.onSurfaceVariant,
                CircleShape,
            ),
        )
        if (bottomControls) {
            PreviewActionDots(count = 5)
        }
    }
    if (!bottomControls) {
        PreviewTransport(modifier = Modifier.align(Alignment.Center))
    }
    Column(
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(3.dp).background(
                colors.outlineVariant,
                CircleShape,
            ),
        ) {
            Box(
                Modifier.fillMaxWidth(0.42f).height(3.dp).background(
                    colors.primary,
                    CircleShape,
                ),
            )
        }
        if (bottomControls) {
            PreviewTransport(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
            PreviewActionDots(count = 4)
        }
    }
}

@Composable
private fun PreviewActionDots(count: Int) {
    val color = MaterialTheme.colorScheme.secondaryContainer
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) {
            Box(
                Modifier.size(7.dp).background(
                    color,
                    CircleShape,
                ),
            )
        }
    }
}

@Composable
private fun PreviewTransport(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (icon in listOf(
            R.drawable.ic_skip_prev,
            R.drawable.ic_play,
            R.drawable.ic_skip_next,
        )) {
            val play = icon == R.drawable.ic_play
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = if (play) colors.onPrimaryContainer else colors.onSecondaryContainer,
                modifier = Modifier
                    .size(15.dp)
                    .background(
                        if (play) colors.primaryContainer else colors.secondaryContainer,
                        CircleShape,
                    )
                    .padding(2.dp),
            )
        }
    }
}
