package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun bottomSheetHorizontalInsets(insets: WindowInsets = WindowInsets.safeDrawing): WindowInsets {
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val sheetMaxWidth = with(LocalDensity.current) { BottomSheetDefaults.SheetMaxWidth.roundToPx() }
    // A centered, width-capped sheet already clears the area outside its surface.
    val gutter = (windowWidth - sheetMaxWidth).coerceAtLeast(0) / 2
    return insets
        .only(WindowInsetsSides.Horizontal)
        .exclude(
            WindowInsets(
                left = gutter,
                right = gutter,
            ),
        )
}
