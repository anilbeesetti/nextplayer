package dev.anilbeesetti.nextplayer.settings.screens.appearance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.VideoTitleEllipsis
import dev.anilbeesetti.nextplayer.core.model.VideoTitleLineLimit
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ConnectedSingleChoiceButtonGroup
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionContentSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSlider
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.settings.composables.ConnectedOptionPreference
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MediaItemPreferences(
    preferences: ApplicationPreferences,
    onAction: (AppearancePreferencesEvent) -> Unit,
) {
    ListSectionTitle(
        modifier = Modifier.padding(bottom = ListSectionContentSpacing),
        text = stringResource(R.string.media_item_customization),
    )
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        val lineLimit = preferences.videoTitleLineLimit
        val maxLines = if (lineLimit == VideoTitleLineLimit.FULL) 0 else lineLimit.maxLines
        PreferenceSlider(
            title = stringResource(R.string.max_video_title_lines),
            description = stringResource(R.string.max_video_title_lines_description),
            icon = NextIcons.Title,
            isFirstItem = true,
            value = maxLines.toFloat(),
            valueRange = 0f..5f,
            steps = 4,
            onValueChange = { value ->
                val lines = value.roundToInt()
                val limit = if (lines == 0) {
                    VideoTitleLineLimit.FULL
                } else {
                    VideoTitleLineLimit.entries.first { it.maxLines == lines }
                }
                onAction(AppearancePreferencesEvent.UpdateVideoTitleLineLimit(limit))
            },
            trailingContent = {
                Text(
                    text = stringResource(
                        R.string.video_title_line_count,
                        maxLines,
                    ),
                )
            },
        )
        ConnectedOptionPreference(
            title = stringResource(R.string.video_title_ellipsis_position),
            description = stringResource(R.string.video_title_ellipsis_description),
            icon = NextIcons.More,
            index = 1,
            count = 2,
        ) {
            ConnectedSingleChoiceButtonGroup(
                options = VideoTitleEllipsis.entries,
                selectedOption = preferences.videoTitleEllipsis,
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
}
