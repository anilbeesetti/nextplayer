package dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing

@Composable
internal fun VaultBiometricSetupDialog(onComplete: (Boolean) -> Unit) {
    if (!rememberVaultBiometricAvailable()) {
        LaunchedEffect(key1 = Unit) { onComplete(false) }
        return
    }

    var authenticating by rememberSaveable { mutableStateOf(value = false) }
    ExpressiveDialog(
        title = stringResource(R.string.vault_biometric_setup_title),
        onDismissRequest = { onComplete(false) },
    ) {
        Text(
            text = stringResource(R.string.vault_biometric_setup_description),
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
                onClick = { onComplete(false) },
                modifier = Modifier.tvFocusRing(),
            ) {
                Text(text = stringResource(R.string.not_now))
            }
            Button(
                onClick = { authenticating = true },
                modifier = Modifier.tvFocusRing(),
                enabled = !authenticating,
            ) {
                Text(text = stringResource(R.string.enable))
            }
        }
    }

    if (authenticating) {
        VaultBiometricPrompt(
            title = stringResource(R.string.enable_biometric_unlock),
            negativeButtonText = stringResource(R.string.cancel),
            onResult = { authenticated ->
                authenticating = false
                if (authenticated) onComplete(true)
            },
        )
    }
}
