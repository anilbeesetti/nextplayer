package dev.anilbeesetti.nextplayer.settings.composables

import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSlider
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@Composable
internal fun SeekIncrementPreference(
    seekIncrement: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isLastItem: Boolean = false,
) {
    val reset = { onValueChange(PlayerPreferences.DEFAULT_SEEK_INCREMENT) }
    PreferenceSlider(
        modifier = modifier,
        title = stringResource(R.string.seek_increment),
        description = stringResource(
            R.string.seconds,
            seekIncrement,
        ),
        icon = NextIcons.Replay,
        isLastItem = isLastItem,
        value = seekIncrement.toFloat(),
        valueRange = 1.0f..60.0f,
        onValueChange = { onValueChange(it.toInt()) },
        onReset = reset,
        trailingContent = {
            FilledIconButton(onClick = reset) {
                Icon(
                    imageVector = NextIcons.History,
                    contentDescription = stringResource(R.string.reset_seek_increment),
                )
            }
        },
    )
}
