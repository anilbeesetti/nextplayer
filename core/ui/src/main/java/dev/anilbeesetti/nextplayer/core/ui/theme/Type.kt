package dev.anilbeesetti.nextplayer.core.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.anilbeesetti.nextplayer.core.model.TypographyStyle
import dev.anilbeesetti.nextplayer.core.ui.R

private val MaterialTypography = Typography()

val mediaListTitleStyle: TextStyle
    @Composable get() = MaterialTheme.typography.bodyLarge.copy(
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp,
    )

val mediaListDescriptionStyle: TextStyle
    @Composable get() = MaterialTheme.typography.bodyMedium

val listActionLabelStyle: TextStyle
    @Composable get() = MaterialTheme.typography.labelLarge.copy(
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        fontWeight = FontWeight.Medium,
    )

fun supportsExpressiveTypography(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

fun typographyFor(style: TypographyStyle): Typography = when (style) {
    TypographyStyle.DEFAULT -> MaterialTypography
    TypographyStyle.EXPRESSIVE -> ExpressiveTypography
}

private val ExpressiveTypography = if (supportsExpressiveTypography()) {
    val googleSansFlex = FontFamily(
        listOf(
            FontWeight.Normal,
            FontWeight.Medium,
            FontWeight.SemiBold,
            FontWeight.Bold,
        ).map(::roundedSansFont),
    )
    with(MaterialTypography) {
        copy(
            displayLarge = displayLarge.copy(fontFamily = googleSansFlex),
            displayMedium = displayMedium.copy(fontFamily = googleSansFlex),
            displaySmall = displaySmall.copy(fontFamily = googleSansFlex),
            headlineLarge = headlineLarge.copy(fontFamily = googleSansFlex),
            headlineMedium = headlineMedium.copy(fontFamily = googleSansFlex),
            headlineSmall = headlineSmall.copy(fontFamily = googleSansFlex),
            titleLarge = titleLarge.copy(fontFamily = googleSansFlex),
            titleMedium = titleMedium.copy(fontFamily = googleSansFlex),
            titleSmall = titleSmall.copy(fontFamily = googleSansFlex),
            bodyLarge = bodyLarge.copy(fontFamily = googleSansFlex),
            bodyMedium = bodyMedium.copy(fontFamily = googleSansFlex),
            bodySmall = bodySmall.copy(fontFamily = googleSansFlex),
            labelLarge = labelLarge.copy(fontFamily = googleSansFlex),
            labelMedium = labelMedium.copy(fontFamily = googleSansFlex),
            labelSmall = labelSmall.copy(fontFamily = googleSansFlex),
            displayLargeEmphasized = displayLargeEmphasized.copy(fontFamily = googleSansFlex),
            displayMediumEmphasized = displayMediumEmphasized.copy(fontFamily = googleSansFlex),
            displaySmallEmphasized = displaySmallEmphasized.copy(fontFamily = googleSansFlex),
            headlineLargeEmphasized = headlineLargeEmphasized.copy(fontFamily = googleSansFlex),
            headlineMediumEmphasized = headlineMediumEmphasized.copy(fontFamily = googleSansFlex),
            headlineSmallEmphasized = headlineSmallEmphasized.copy(fontFamily = googleSansFlex),
            titleLargeEmphasized = titleLargeEmphasized.copy(fontFamily = googleSansFlex),
            titleMediumEmphasized = titleMediumEmphasized.copy(fontFamily = googleSansFlex),
            titleSmallEmphasized = titleSmallEmphasized.copy(fontFamily = googleSansFlex),
            bodyLargeEmphasized = bodyLargeEmphasized.copy(fontFamily = googleSansFlex),
            bodyMediumEmphasized = bodyMediumEmphasized.copy(fontFamily = googleSansFlex),
            bodySmallEmphasized = bodySmallEmphasized.copy(fontFamily = googleSansFlex),
            labelLargeEmphasized = labelLargeEmphasized.copy(fontFamily = googleSansFlex),
            labelMediumEmphasized = labelMediumEmphasized.copy(fontFamily = googleSansFlex),
            labelSmallEmphasized = labelSmallEmphasized.copy(fontFamily = googleSansFlex),
        )
    }
} else {
    MaterialTypography
}

// The theme family has discrete weights. Resolve an intermediate weight on the font's variable axis.
fun TextStyle.withExactExpressiveFontWeight(): TextStyle {
    val weight = fontWeight ?: return this
    if (fontFamily == null ||
        fontFamily != ExpressiveTypography.headlineSmall.fontFamily
    ) {
        return this
    }
    return copy(fontFamily = FontFamily(roundedSansFont(weight)))
}

private fun roundedSansFont(weight: FontWeight): Font = Font(
    resId = R.font.google_sans_flex,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.Setting(
            "ROND",
            100f,
        ),
    ),
)
