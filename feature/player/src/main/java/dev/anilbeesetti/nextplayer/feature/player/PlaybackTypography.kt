package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.lerp
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.anilbeesetti.nextplayer.core.ui.theme.withExactExpressiveFontWeight

internal const val ExpandedPlaybackSubtitleAlpha = 0.85f
internal val ExpandedPlaybackMetadataGap = 2.dp

internal val Typography.compactPlaybackTitle
    get() = titleSmall.copy(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    )

internal val Typography.compactPlaybackSubtitle
    get() = bodySmall.copy(
        fontSize = 13.sp,
        letterSpacing = 0.sp,
    )

internal val Typography.expandedPlaybackTitle
    get() = headlineSmall.copy(
        fontWeight = FontWeight.Bold,
        lineHeightStyle = LineHeightStyle.Default,
    )

internal val Typography.expandedPlaybackSubtitle
    get() = titleMedium.copy(
        fontSize = 18.sp,
        letterSpacing = 0.sp,
        lineHeightStyle = LineHeightStyle.Default,
    )

internal fun Typography.playbackTitleAt(progress: Float): TextStyle {
    val compact = compactPlaybackTitle
    val expanded = expandedPlaybackTitle
    if (progress <= 0f) return compact
    if (progress >= 1f) return expanded
    val style = lerp(
        compact,
        expanded,
        progress,
    )
    return if (compact.fontWeight !=
        expanded.fontWeight
    ) {
        style.withExactExpressiveFontWeight()
    } else {
        style
    }
}
