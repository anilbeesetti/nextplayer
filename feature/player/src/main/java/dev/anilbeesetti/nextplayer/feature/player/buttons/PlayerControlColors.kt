package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

internal enum class PlayerButtonGroup {
    TITLE,
    SHORTCUTS,
    TIMELINE,
    UTILITIES,
}

internal val LocalPlayerButtonGroup = compositionLocalOf<PlayerButtonGroup?> { null }

@Composable
internal fun playbackTransportColors(playPause: Boolean): IconButtonColors {
    val scheme = MaterialTheme.colorScheme
    return IconButtonDefaults.filledIconButtonColors(
        containerColor = if (playPause) scheme.tertiaryFixedDim else scheme.secondaryFixedDim,
        contentColor = if (playPause) scheme.onTertiaryFixed else scheme.onSecondaryFixed,
    )
}

@Composable
internal fun PlayerButtonGroup.materialColors(active: Boolean = false): IconButtonColors {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        PlayerButtonGroup.TITLE -> IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (active) scheme.inverseSurface else scheme.surfaceContainerHigh,
            contentColor = if (active) scheme.inverseOnSurface else scheme.onSurface,
        )

        PlayerButtonGroup.SHORTCUTS -> IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (active) scheme.tertiary else scheme.tertiaryContainer,
            contentColor = if (active) scheme.onTertiary else scheme.onTertiaryContainer,
        )

        PlayerButtonGroup.TIMELINE -> IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (active) scheme.primary else scheme.primaryContainer,
            contentColor = if (active) scheme.onPrimary else scheme.onPrimaryContainer,
        )

        PlayerButtonGroup.UTILITIES -> IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (active) scheme.secondary else scheme.secondaryContainer,
            contentColor = if (active) scheme.onSecondary else scheme.onSecondaryContainer,
        )
    }
}
