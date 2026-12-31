package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListDescriptionStyle
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListTitleStyle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlaylistTargetRow(
    playlist: PlaylistSummary,
    checked: Boolean,
    enabled: Boolean,
    isFirstItem: Boolean,
    isLastItem: Boolean,
    onToggle: () -> Unit,
    showDetails: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val shapes = groupedListItemShapes(
        shapes = mediaListItemShapes(),
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
    )
    SegmentedListItem(
        modifier = Modifier.fillMaxWidth().tvFocusRing(
            shape = shapes.shape,
            width = 2.dp,
        ),
        checked = checked,
        onCheckedChange = { onToggle() },
        enabled = enabled,
        shapes = shapes.copy(selectedShape = shapes.shape),
        contentPadding = PaddingValues(16.dp),
        colors = ListItemDefaults.segmentedColors(
            containerColor = colors.surfaceContainerHigh,
            contentColor = colors.onSurface,
            leadingContentColor = colors.onSurfaceVariant,
            supportingContentColor = colors.onSurfaceVariant,
            selectedContainerColor = colors.surfaceContainerHigh,
            selectedContentColor = colors.onSurface,
            selectedLeadingContentColor = colors.onSurfaceVariant,
            selectedSupportingContentColor = colors.onSurfaceVariant,
        ),
        leadingContent = {
            if (showDetails) {
                PlaylistArtworkImage(
                    artwork = playlist.artwork,
                    collageVideoUris = playlist.collageVideoUris,
                    modifier = Modifier.size(24.dp).clip(MaterialTheme.shapes.extraSmall),
                )
            } else {
                Icon(
                    imageVector = NextIcons.Playlist,
                    contentDescription = null,
                )
            }
        },
        supportingContent = if (showDetails) {
            {
                Text(
                    text = pluralStringResource(
                        R.plurals.playlist_video_count,
                        playlist.itemCount,
                        playlist.itemCount,
                    ),
                    style = mediaListDescriptionStyle,
                )
            }
        } else {
            null
        },
        trailingContent = {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
        },
        content = {
            Text(
                text = playlist.name,
                style = mediaListTitleStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
fun PlaylistTargetDoneButton(enabled: Boolean, onDone: () -> Unit, verticalPadding: Dp = 8.dp) {
    Button(
        onClick = onDone,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth()
            .padding(
                horizontal = 16.dp,
                vertical = verticalPadding,
            )
            .tvFocusRing(),
    ) {
        Text(text = stringResource(R.string.done))
    }
}
