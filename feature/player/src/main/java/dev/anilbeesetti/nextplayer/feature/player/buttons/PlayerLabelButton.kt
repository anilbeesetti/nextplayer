package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.model.labelRes

@Composable
internal fun DecoderButton(
    mode: DecoderMode?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.select_decoders)
    PlayerLabelButton(
        label = stringResource((mode ?: DecoderMode.HARDWARE).labelRes),
        fontSize = 14.sp,
        modifier = modifier.semantics { contentDescription = description },
        onClick = onClick,
        useBottomRowStyle = true,
        keepPillShape = true,
    )
}

@Composable
internal fun PlayerLabelButton(
    label: String,
    fontSize: TextUnit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    useBottomRowStyle: Boolean = false,
    active: Boolean = false,
    keepPillShape: Boolean = false,
) {
    PlayerButton(
        modifier = modifier,
        enabled = enabled,
        onClick = onClick,
        onLongClick = onLongClick,
        containerColor = if (active) {
            MaterialTheme.colorScheme.primary.copy(alpha = ActiveClassicPlayerButtonAlpha)
        } else {
            PlayerButtonBlackAlpha
        },
        useBottomRowStyle = useBottomRowStyle,
        active = active,
        keepPillShape = keepPillShape,
        contentPadding = PaddingValues(2.dp),
    ) {
        Box(
            modifier = Modifier.size(if (useBottomRowStyle) 36.dp else 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = LocalContentColor.current,
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(
                    maxFontSize = fontSize,
                    minFontSize = 6.sp,
                    stepSize = 0.5.sp,
                ),
            )
        }
    }
}
