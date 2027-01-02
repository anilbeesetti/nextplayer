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
import dev.anilbeesetti.nextplayer.feature.player.state.rememberRotationState

@Composable
fun RotateButton(modifier: Modifier = Modifier, useBottomRowStyle: Boolean = false) {
    val rotationState = rememberRotationState()
    PlayerButton(
        modifier = modifier,
        enabled = rotationState != null,
        onClick = { rotationState?.rotate() },
        containerColor = if (useBottomRowStyle) Color.Transparent else PlayerButtonBlackAlpha,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_screen_rotate_white),
            contentDescription = stringResource(R.string.screen_rotation),
            modifier = Modifier.size(if (useBottomRowStyle) 24.dp else 22.dp),
        )
    }
}
