package dev.anilbeesetti.nextplayer.settings.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceControlHeader

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ConnectedOptionPreference(
    title: String,
    description: String,
    icon: ImageVector,
    index: Int,
    count: Int,
    options: @Composable () -> Unit,
) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(
            index = index,
            count = count,
        ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceControlHeader(
                title = title,
                description = description,
                icon = icon,
                iconAlignment = Alignment.Top,
            )
            options()
        }
    }
}
