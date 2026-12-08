package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R

@Composable
fun WatchHistoryConfirmationDialog(
    enableHistory: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title = stringResource(
        id = if (enableHistory) {
            R.string.turn_on_watch_history
        } else {
            R.string.turn_off_watch_history
        },
    )
    ExpressiveDialog(
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Text(
            text = stringResource(
                id = if (enableHistory) {
                    R.string.turn_on_watch_history_confirmation
                } else {
                    R.string.turn_off_watch_history_confirmation
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                8.dp,
                Alignment.End,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusRing(),
            ) { Text(text = stringResource(R.string.cancel)) }
            Button(
                onClick = onConfirm,
                modifier = Modifier.tvFocusRing(),
                colors = if (enableHistory) {
                    ButtonDefaults.buttonColors()
                } else {
                    destructiveButtonColors()
                },
            ) { Text(text = title) }
        }
    }
}
