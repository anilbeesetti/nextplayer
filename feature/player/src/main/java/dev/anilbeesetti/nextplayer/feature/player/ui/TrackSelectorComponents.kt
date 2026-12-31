package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.TertiaryLeadingActionButton
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TrackSelectorRow(
    text: String,
    selected: Boolean,
    isFirstItem: Boolean,
    onClick: () -> Unit,
    isLastItem: Boolean = false,
    description: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    NextSegmentedListItem(
        modifier = modifier.fillMaxWidth().semantics { role = Role.RadioButton },
        selected = selected,
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        colors = ListItemDefaults.segmentedColors(
            contentColor = colors.onSurface,
            selectedContainerColor = colors.secondaryContainer,
            selectedContentColor = colors.onSecondaryContainer,
        ),
        contentPadding = PaddingValues(
            horizontal = 16.dp,
            vertical = 12.dp,
        ),
        trailingContent = {
            RadioButton(
                selected = selected,
                onClick = null,
            )
        },
        content = { Text(text = text) },
        supportingContent = description?.let { { Text(text = it) } },
        onClick = onClick,
    )
}

@Composable
internal fun AddLocalTrackButton(descriptionRes: Int, onClick: () -> Unit) {
    val description = stringResource(descriptionRes)
    TertiaryLeadingActionButton(
        label = stringResource(R.string.add),
        icon = NextIcons.Add,
        onClick = onClick,
        shape = CircleShape,
        modifier = Modifier.semantics { contentDescription = description },
    )
}

internal enum class DisableTrackOption {
    HIDDEN,
    FIRST,
    LAST,
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun PlaybackTrackOptions(
    tracks: List<Tracks.Group>,
    disableOption: DisableTrackOption,
    onSelect: (Int) -> Unit,
    name: @Composable (Tracks.Group, Int) -> String,
    trackModifier: (Int) -> Modifier = { Modifier },
) {
    if (disableOption == DisableTrackOption.FIRST) {
        DisableTrackRow(
            tracks,
            isFirstItem = true,
            isLastItem = tracks.isEmpty(),
            onSelect,
        )
    }
    tracks.forEachIndexed { index, track ->
        TrackSelectorRow(
            text = name(
                track,
                index,
            ),
            selected = track.isSelected,
            isFirstItem = index == 0 && disableOption != DisableTrackOption.FIRST,
            isLastItem = index == tracks.lastIndex && disableOption != DisableTrackOption.LAST,
            modifier = trackModifier(index),
            onClick = { onSelect(index) },
        )
    }
    if (disableOption == DisableTrackOption.LAST) {
        DisableTrackRow(
            tracks,
            isFirstItem = tracks.isEmpty(),
            isLastItem = true,
            onSelect,
        )
    }
}

@Composable
private fun DisableTrackRow(
    tracks: List<Tracks.Group>,
    isFirstItem: Boolean,
    isLastItem: Boolean,
    onSelect: (Int) -> Unit,
) {
    TrackSelectorRow(
        text = stringResource(R.string.disable),
        selected = tracks.none { it.isSelected },
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        onClick = { onSelect(-1) },
    )
}
