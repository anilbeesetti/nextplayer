package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import dev.anilbeesetti.nextplayer.core.ui.R

@Composable
fun DoneButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        enabled = enabled,
        onClick = onClick,
        modifier = modifier.tvFocusRing(shape = RoundedCornerShape(percent = 50)),
    ) { Text(text = stringResource(R.string.done)) }
}

@Composable
fun CancelButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    FilledTonalButton(
        enabled = enabled,
        onClick = onClick,
        modifier = modifier.tvFocusRing(shape = RoundedCornerShape(percent = 50)),
    ) { Text(text = stringResource(R.string.cancel)) }
}

@Composable
fun destructiveButtonColors(): ButtonColors {
    val colors = MaterialTheme.colorScheme
    val useErrorContainer = colors.surface.luminance() < 0.5f
    return ButtonDefaults.buttonColors(
        containerColor = if (useErrorContainer) colors.errorContainer else colors.error,
        contentColor = if (useErrorContainer) colors.onErrorContainer else colors.onError,
    )
}
