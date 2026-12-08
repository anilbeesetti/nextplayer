package dev.anilbeesetti.nextplayer.settings.screens.appearance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.VideoTitleEllipsis
import dev.anilbeesetti.nextplayer.core.model.VideoTitleLineLimit
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ConnectedSingleChoiceButtonGroup
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.preferenceTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MediaItemPreferences(
    preferences: ApplicationPreferences,
    onAction: (AppearancePreferencesEvent) -> Unit,
) {
    ListSectionTitle(text = stringResource(R.string.media_item_customization))
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        VideoTitlePreference(
            title = stringResource(R.string.max_video_title_lines),
            description = stringResource(R.string.max_video_title_lines_description),
            icon = NextIcons.Title,
            choices = VideoTitleLineLimit.entries,
            selected = preferences.videoTitleLineLimit,
            isFirstItem = true,
            label = { limit ->
                if (limit == VideoTitleLineLimit.FULL) {
                    stringResource(R.string.video_title_full_length)
                } else {
                    stringResource(
                        R.string.video_title_line_count,
                        limit.maxLines,
                    )
                }
            },
            onSelect = { onAction(AppearancePreferencesEvent.UpdateVideoTitleLineLimit(it)) },
        )
        VideoTitlePreference(
            title = stringResource(R.string.video_title_ellipsis_position),
            description = stringResource(R.string.video_title_ellipsis_description),
            icon = NextIcons.More,
            choices = VideoTitleEllipsis.entries,
            selected = preferences.videoTitleEllipsis,
            isFirstItem = false,
            label = { position ->
                stringResource(
                    when (position) {
                        VideoTitleEllipsis.START -> R.string.video_title_ellipsis_start
                        VideoTitleEllipsis.MIDDLE -> R.string.video_title_ellipsis_middle
                        VideoTitleEllipsis.END -> R.string.video_title_ellipsis_end
                    },
                )
            },
            onSelect = { onAction(AppearancePreferencesEvent.UpdateVideoTitleEllipsis(it)) },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> VideoTitlePreference(
    title: String,
    description: String,
    icon: ImageVector,
    choices: List<T>,
    selected: T,
    isFirstItem: Boolean,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(
            index = if (isFirstItem) 0 else 1,
            count = 2,
        ),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                choices.chunked(3).forEach { row ->
                    ConnectedSingleChoiceButtonGroup(
                        options = row,
                        selectedOption = selected,
                        onSelect = onSelect,
                        label = label,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    )
                }
            }
        },
    ) {
        Text(
            text = title,
            style = preferenceTitleStyle,
        )
    }
}
