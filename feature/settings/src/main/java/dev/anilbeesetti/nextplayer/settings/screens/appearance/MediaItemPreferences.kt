package dev.anilbeesetti.nextplayer.settings.screens.appearance

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.VideoTitleEllipsis
import dev.anilbeesetti.nextplayer.core.model.VideoTitleLineLimit
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ConnectedSingleChoiceButtonGroup
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.settings.composables.ConnectedOptionPreference

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MediaItemPreferences(
    preferences: ApplicationPreferences,
    onAction: (AppearancePreferencesEvent) -> Unit,
) {
    ListSectionTitle(text = stringResource(R.string.media_item_customization))
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        ConnectedOptionPreference(
            title = stringResource(R.string.max_video_title_lines),
            description = stringResource(R.string.max_video_title_lines_description),
            icon = NextIcons.Title,
            index = 0,
            count = 2,
        ) {
            val limits = VideoTitleLineLimit.entries
            val labels = limits.associateWith { limit ->
                if (limit == VideoTitleLineLimit.FULL) {
                    stringResource(R.string.video_title_full_length)
                } else {
                    stringResource(
                        R.string.video_title_line_count,
                        limit.maxLines,
                    )
                }
            }
            val textMeasurer = rememberTextMeasurer()
            val labelStyle = MaterialTheme.typography.labelLarge
            val labelWidth = with(LocalDensity.current) {
                labels.values.maxOf { label ->
                    textMeasurer.measure(
                        text = label,
                        style = labelStyle,
                    ).size.width
                }.toDp()
            }
            val labelPadding = 4.dp
            val minimumButtonWidth = maxOf(
                48.dp,
                labelWidth + labelPadding * 2,
            )
            val minimumWidth = minimumButtonWidth * limits.size +
                ButtonGroupDefaults.ConnectedSpaceBetween * (limits.size - 1)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val rowWidth = maxOf(
                    maxWidth,
                    minimumWidth,
                )
                Box(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .width(rowWidth),
                ) {
                    ConnectedSingleChoiceButtonGroup(
                        options = limits,
                        selectedOption = preferences.videoTitleLineLimit,
                        contentPadding = PaddingValues(horizontal = labelPadding),
                        label = { labels.getValue(it) },
                        onSelect = {
                            onAction(AppearancePreferencesEvent.UpdateVideoTitleLineLimit(it))
                        },
                    )
                }
            }
        }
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
