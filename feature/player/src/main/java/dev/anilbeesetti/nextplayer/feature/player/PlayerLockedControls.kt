package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButtonGroup
import dev.anilbeesetti.nextplayer.feature.player.buttons.materialColors
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.playerControlsInsets

@Composable
fun PlayerLockedControls(
    onUnlockControls: () -> Unit,
    modifier: Modifier = Modifier,
    unlockButtonModifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(playerControlsInsets)
            .padding(top = 24.dp),
    ) {
        PlayerButton(
            modifier = unlockButtonModifier,
            containerColor = Color.Black.copy(alpha = 0.5f),
            materialYouColors = PlayerButtonGroup.UTILITIES.materialColors(),
            onClick = onUnlockControls,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_lock),
                contentDescription = stringResource(R.string.controls_unlock),
            )
        }
    }
}
