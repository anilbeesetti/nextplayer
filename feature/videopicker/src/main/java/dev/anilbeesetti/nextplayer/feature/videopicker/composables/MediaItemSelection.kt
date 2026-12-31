package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import dev.anilbeesetti.nextplayer.core.ui.components.selectableMediaListColors

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun mediaPickerItemColors(
    recentlyPlayed: Boolean,
    defaultContentColor: Color = ListItemDefaults.segmentedColors().contentColor,
    showBackground: Boolean = false,
): ListItemColors {
    val highlight = MaterialTheme.colorScheme.primary
    return selectableMediaListColors(
        containerColor = if (showBackground) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            Color.Unspecified
        },
        contentColor = if (recentlyPlayed) highlight else defaultContentColor,
        supportingContentColor = if (recentlyPlayed) {
            highlight
        } else {
            ListItemDefaults.colors().supportingContentColor
        },
    )
}
