package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerColorTheme
import dev.anilbeesetti.nextplayer.core.ui.theme.useDarkTheme

internal val LocalPlayerLayoutEditorPreferences =
    compositionLocalOf<ApplicationPreferences?> { null }

@Composable
internal fun PlayerLayoutEditorTheme(content: @Composable () -> Unit) {
    val preferences = LocalPlayerLayoutEditorPreferences.current
    if (preferences == null) {
        content()
        return
    }
    val darkTheme = preferences.themeConfig.useDarkTheme()
    val window = LocalActivity.current?.window
    if (window != null) {
        val controller = remember(window) {
            WindowCompat.getInsetsController(
                window,
                window.decorView,
            )
        }
        DisposableEffect(controller) {
            val lightStatusBars = controller.isAppearanceLightStatusBars
            val lightNavigationBars = controller.isAppearanceLightNavigationBars
            onDispose {
                controller.isAppearanceLightStatusBars = lightStatusBars
                controller.isAppearanceLightNavigationBars = lightNavigationBars
            }
        }
        SideEffect {
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    NextPlayerColorTheme(
        darkTheme = darkTheme,
        highContrastDarkTheme = preferences.useHighContrastDarkTheme,
        content = content,
    )
}
