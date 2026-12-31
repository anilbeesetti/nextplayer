package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ConnectedSingleChoiceButtonGroup
import dev.anilbeesetti.nextplayer.core.ui.components.QuickSettingsLayoutSection
import dev.anilbeesetti.nextplayer.core.ui.components.QuickSettingsSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.QuickSettingsSheet
import dev.anilbeesetti.nextplayer.core.ui.components.QuickSettingsSortSection
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.videopicker.extensions.name

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaPickerQuickSettingsSheet(
    applicationPreferences: ApplicationPreferences,
    onDismiss: () -> Unit,
    updatePreferences: ((ApplicationPreferences) -> ApplicationPreferences) -> Unit,
    onSortChange: (Sort) -> Unit,
) {
    var preferences by remember { mutableStateOf(value = applicationPreferences) }

    fun applyChange(change: (ApplicationPreferences) -> ApplicationPreferences) {
        preferences = change(preferences)
        updatePreferences(change)
    }

    val sort = Sort(
        preferences.sortBy,
        preferences.sortOrder,
    )
    QuickSettingsSheet(onDismiss = onDismiss) { closeSheet ->
        QuickSettingsSortSection(
            sort = sort,
            onOrderChange = { order ->
                onSortChange(sort.copy(order = order))
                applyChange { it.copy(sortOrder = order) }
            },
            onSortByChange = { sortBy ->
                if (sortBy != preferences.sortBy) onSortChange(sort.copy(by = sortBy))
                applyChange { it.copy(sortBy = sortBy) }
                closeSheet()
            },
        )
        QuickSettingsSectionTitle(text = stringResource(R.string.media_view_mode))
        ConnectedSingleChoiceButtonGroup(
            options = MediaViewMode.entries,
            selectedOption = preferences.mediaViewMode,
            onSelect = { mode -> applyChange { it.copy(mediaViewMode = mode) } },
            label = { it.name() },
            colors = ToggleButtonDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        )
        QuickSettingsLayoutSection(
            layoutMode = preferences.mediaLayoutMode,
            onLayoutModeChange = { mode -> applyChange { it.copy(mediaLayoutMode = mode) } },
        )
        QuickSettingsSectionTitle(text = stringResource(R.string.fields))
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(align = Alignment.Top),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FieldChip(
                label = stringResource(id = R.string.duration),
                selected = preferences.showDurationField,
                onClick = {
                    applyChange { it.copy(showDurationField = !it.showDurationField) }
                },
            )
            FieldChip(
                label = stringResource(id = R.string.folder_duration),
                selected = preferences.showFolderDurationField,
                onClick = {
                    applyChange { it.copy(showFolderDurationField = !it.showFolderDurationField) }
                },
            )
            FieldChip(
                label = stringResource(id = R.string.extension),
                selected = preferences.showExtensionField,
                onClick = {
                    applyChange { it.copy(showExtensionField = !it.showExtensionField) }
                },
            )
            FieldChip(
                label = stringResource(id = R.string.path),
                selected = preferences.showPathField,
                onClick = {
                    applyChange { it.copy(showPathField = !it.showPathField) }
                },
            )
            FieldChip(
                label = stringResource(id = R.string.played_progress),
                selected = preferences.showPlayedProgress,
                onClick = {
                    applyChange { it.copy(showPlayedProgress = !it.showPlayedProgress) }
                },
            )
            FieldChip(
                label = stringResource(id = R.string.resolution),
                selected = preferences.showResolutionField,
                onClick = {
                    applyChange { it.copy(showResolutionField = !it.showResolutionField) }
                },
            )
            FieldChip(
                label = stringResource(id = R.string.size),
                selected = preferences.showSizeField,
                onClick = {
                    applyChange { it.copy(showSizeField = !it.showSizeField) }
                },
            )
            FieldChip(
                label = stringResource(id = R.string.thumbnail),
                selected = preferences.showThumbnailField,
                onClick = {
                    applyChange { it.copy(showThumbnailField = !it.showThumbnailField) }
                },
            )
        }
    }
}

@Composable
fun FieldChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedIcon: ImageVector = NextIcons.CheckBox,
    unselectedIcon: ImageVector = NextIcons.CheckBoxOutline,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label) },
        shapes = FilterChipDefaults.shapes(),
        leadingIcon = {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = null,
                modifier = Modifier.size(FilterChipDefaults.IconSize),
            )
        },
        modifier = modifier,
    )
}

@Preview
@Composable
fun QuickSettingsPreview() {
    Surface {
        MediaPickerQuickSettingsSheet(
            applicationPreferences = ApplicationPreferences(),
            onDismiss = {},
            updatePreferences = {},
            onSortChange = {},
        )
    }
}
