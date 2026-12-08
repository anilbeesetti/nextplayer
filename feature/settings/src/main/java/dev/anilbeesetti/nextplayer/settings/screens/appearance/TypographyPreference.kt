package dev.anilbeesetti.nextplayer.settings.screens.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.TypographyStyle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceControlHeader
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.supportsExpressiveTypography
import dev.anilbeesetti.nextplayer.core.ui.theme.typographyFor

@Composable
internal fun TypographyPreference(
    selectedStyle: TypographyStyle,
    onSelect: (TypographyStyle) -> Unit,
) {
    val supportsExpressive = supportsExpressiveTypography()
    val effectiveStyle = if (supportsExpressive) selectedStyle else TypographyStyle.DEFAULT
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column {
            Box(
                modifier = Modifier.padding(
                    start = 16.dp,
                    top = 16.dp,
                    end = 16.dp,
                ),
            ) {
                PreferenceControlHeader(
                    title = stringResource(R.string.typography_app_font),
                    description = stringResource(
                        if (supportsExpressive) {
                            R.string.typography_description
                        } else {
                            R.string.typography_expressive_unavailable
                        },
                    ),
                    icon = NextIcons.Font,
                    iconAlignment = Alignment.Top,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TypographyStyle.entries.forEach { style ->
                    val selected = style == effectiveStyle
                    val enabled = supportsExpressive || style == TypographyStyle.DEFAULT
                    val interactionSource = remember { MutableInteractionSource() }
                    val colors = MaterialTheme.colorScheme
                    val shape = MaterialTheme.shapes.medium
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusRing(shape = shape)
                            .clip(shape)
                            .selectable(
                                selected = selected,
                                enabled = enabled,
                                role = Role.RadioButton,
                                onClick = { onSelect(style) },
                                interactionSource = interactionSource,
                                indication = null,
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp)
                                .clip(shape)
                                .background(colors.surfaceContainerLowest)
                                .indication(
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = false),
                                )
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) colors.primary else colors.outlineVariant,
                                    shape = shape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Aa",
                                modifier = Modifier.clearAndSetSemantics {},
                                style = typographyFor(style).displaySmall,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = stringResource(
                                when (style) {
                                    TypographyStyle.DEFAULT -> R.string.system
                                    TypographyStyle.EXPRESSIVE -> R.string.typography_expressive
                                },
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.primary else colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
