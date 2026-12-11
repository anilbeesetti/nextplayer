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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.settings.composables.PreferencePreviewOption

@Composable
internal fun SeekbarLayoutPreference(
    selectedLayout: SeekbarLayout,
    onSelect: (SeekbarLayout) -> Unit,
) {
    PreferenceItem(
        title = stringResource(R.string.player_seekbar_layout),
        description = stringResource(R.string.player_seekbar_layout_description),
        icon = NextIcons.Timer,
        enabled = true,
        belowContent = {
            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SeekbarLayout.entries.forEach { layout ->
                    val label = when (layout) {
                        SeekbarLayout.TIME_ABOVE -> R.string.player_seekbar_time_above
                        SeekbarLayout.TIME_ON_SIDES -> R.string.player_seekbar_time_on_sides
                    }
                    PreferencePreviewOption(
                        label = stringResource(label),
                        selected = layout == selectedLayout,
                        onClick = { onSelect(layout) },
                        modifier = Modifier.weight(1f),
                    ) {
                        val previewModifier = Modifier.align(
                            Alignment.Center,
                        ).fillMaxWidth().padding(8.dp)
                        when (layout) {
                            SeekbarLayout.TIME_ABOVE -> Column(
                                modifier = previewModifier,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                PreviewTimePill("00:42 / 01:40")
                                PreviewSeekbar()
                            }

                            SeekbarLayout.TIME_ON_SIDES -> Row(
                                modifier = previewModifier,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PreviewTimePill("00:42")
                                PreviewSeekbar(modifier = Modifier.weight(1f))
                                PreviewTimePill("01:40")
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun PreviewTimePill(text: String) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = text,
        modifier = Modifier
            .clearAndSetSemantics {}
            .background(
                colors.secondaryContainer,
                CircleShape,
            )
            .padding(
                horizontal = 6.dp,
                vertical = 2.dp,
            ),
        style = MaterialTheme.typography.labelSmall,
        color = colors.onSecondaryContainer,
        maxLines = 1,
    )
}

@Composable
private fun PreviewSeekbar(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.fillMaxWidth().height(3.dp).background(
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
}
