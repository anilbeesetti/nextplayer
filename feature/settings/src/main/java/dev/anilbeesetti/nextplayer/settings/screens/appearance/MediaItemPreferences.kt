package dev.anilbeesetti.nextplayer.settings.screens.appearance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.VideoTitleEllipsis
import dev.anilbeesetti.nextplayer.core.model.VideoTitleLineLimit
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ClickablePreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.RadioTextButton
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.settings.composables.OptionsDialog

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
            icon = NextIcons.Title,
            choices = VideoTitleLineLimit.entries,
            selected = preferences.videoTitleLineLimit,
            isFirstItem = true,
            label = { limit ->
                if (limit == VideoTitleLineLimit.FULL) {
                    stringResource(R.string.video_title_full_length)
                } else {
                    pluralStringResource(
                        R.plurals.video_title_lines,
                        limit.maxLines,
                        limit.maxLines,
                    )
                }
            },
            onSelect = { onAction(AppearancePreferencesEvent.UpdateVideoTitleLineLimit(it)) },
        )
        VideoTitlePreference(
            title = stringResource(R.string.video_title_ellipsis_position),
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

@Composable
private fun <T> VideoTitlePreference(
    title: String,
    icon: ImageVector,
    choices: List<T>,
    selected: T,
    isFirstItem: Boolean,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    ClickablePreferenceItem(
        title = title,
        description = label(selected),
        icon = icon,
        isFirstItem = isFirstItem,
        isLastItem = !isFirstItem,
        onClick = { expanded = true },
    )
    if (expanded) {
        OptionsDialog(
            text = title,
            onDismissClick = { expanded = false },
        ) {
            items(choices) { option ->
                RadioTextButton(
                    text = label(option),
                    selected = option == selected,
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}
