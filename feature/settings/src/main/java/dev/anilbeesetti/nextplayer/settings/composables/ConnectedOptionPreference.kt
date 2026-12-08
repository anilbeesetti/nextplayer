package dev.anilbeesetti.nextplayer.settings.composables

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceItem

@Composable
internal fun ConnectedOptionPreference(
    title: String,
    description: String,
    icon: ImageVector,
    index: Int,
    count: Int,
    options: @Composable () -> Unit,
) {
    PreferenceItem(
        title = title,
        description = description,
        icon = icon,
        enabled = true,
        isFirstItem = index == 0,
        isLastItem = index == count - 1,
        belowContent = {
            Spacer(Modifier.height(8.dp))
            options()
        },
    )
}
