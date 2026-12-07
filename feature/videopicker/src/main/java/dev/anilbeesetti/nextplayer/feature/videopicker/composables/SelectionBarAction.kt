package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector

internal data class SelectionBarAction(
    @StringRes val label: Int,
    val icon: ImageVector,
    val onClick: () -> Unit,
)
