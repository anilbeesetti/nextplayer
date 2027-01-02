package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerColorTheme

private val PreviewNavigationBarHeight = 24.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun previewStatusBarHeight(): Dp =
    WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()

@Composable
internal fun PlayerControlsPreview(
    showSystemBars: Boolean,
    statusBarHeight: Dp,
    modifier: Modifier = Modifier,
    additionalInsets: WindowInsets? = null,
    content: @Composable () -> Unit,
) {
    val barInsets = if (showSystemBars) {
        WindowInsets(
            top = statusBarHeight,
            bottom = PreviewNavigationBarHeight,
        )
    } else {
        WindowInsets(0)
    }
    CompositionLocalProvider(
        LocalPlayerControlsInsetsOverride provides
            (additionalInsets?.let { barInsets.union(it) } ?: barInsets),
    ) {
        NextPlayerColorTheme(darkTheme = true) {
            Box(modifier.background(Color.Black)) {
                content()
                if (showSystemBars) {
                    if (statusBarHeight > 0.dp) {
                        PreviewStatusBar(
                            height = statusBarHeight,
                            modifier = Modifier.align(Alignment.TopCenter)
                                .clearAndSetSemantics { testTag = "preview-status-bar" },
                        )
                    }
                    PreviewNavigationBar(
                        Modifier.align(Alignment.BottomCenter)
                            .clearAndSetSemantics { testTag = "preview-navigation-bar" },
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewStatusBar(height: Dp, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth()
            .height(height)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "9:41",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (icon in listOf(
                Icons.Filled.SignalCellularAlt,
                Icons.Filled.Wifi,
                Icons.Filled.BatteryFull,
            )) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun PreviewNavigationBar(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().height(PreviewNavigationBarHeight),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(
                width = 108.dp,
                height = 3.dp,
            ).background(
                Color.White,
                CircleShape,
            ),
        )
    }
}
