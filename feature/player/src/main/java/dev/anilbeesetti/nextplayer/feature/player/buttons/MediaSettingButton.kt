package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R

@Composable
fun MediaSettingButton(
    modifier: Modifier = Modifier,
    useBottomRowStyle: Boolean = false,
    onClick: () -> Unit,
) {
    PlayerButton(
        modifier = modifier,
        onClick = onClick,
        containerColor = if (useBottomRowStyle) Color.Transparent else PlayerButtonBlackAlpha,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_settings_slider_white),
            contentDescription = stringResource(R.string.settings),
            modifier = Modifier.size(if (useBottomRowStyle) 24.dp else 22.dp),
        )
    }
}
