package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog

/** Offers, once, to drop the system's extra confirmation before the first deletion. */
@Composable
internal fun ManageMediaHintDialog(
    onOpenSettings: () -> Unit,
    onDontAskAgain: () -> Unit,
    onCancel: () -> Unit,
) {
    NextDialog(
        onDismissRequest = onCancel,
        title = { Text(text = stringResource(R.string.manage_media_hint_title)) },
        content = { Text(text = stringResource(R.string.manage_media_hint_message)) },
        confirmButton = {
            TextButton(onClick = onOpenSettings) {
                Text(text = stringResource(R.string.open_settings))
            }
        },
        dismissButton = {
            TextButton(onClick = onDontAskAgain) {
                Text(text = stringResource(R.string.dont_ask_again))
            }
        },
    )
}
