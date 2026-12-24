package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import dev.anilbeesetti.nextplayer.core.ui.theme.LocalDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun bottomSheetScrimColor(): Color {
    val default = BottomSheetDefaults.ScrimColor
    return if (LocalDarkTheme.current) Color.White.copy(alpha = default.alpha) else default
}
