package dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSwitch
import dev.anilbeesetti.nextplayer.core.ui.components.QuickSettingsSheet
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@Composable
internal fun VaultSettingsSheet(
    biometricEnabled: Boolean,
    onBiometricEnabledChange: (Boolean) -> Unit,
    onChangePin: () -> Unit,
    onDismiss: () -> Unit,
) {
    val available = rememberVaultBiometricAvailable()
    var authenticating by rememberSaveable { mutableStateOf(value = false) }
    var changePinRequested by remember { mutableStateOf(false) }

    QuickSettingsSheet(
        onDismiss = {
            onDismiss()
            if (changePinRequested) onChangePin()
        },
        horizontalPadding = 16.dp,
    ) { closeSheet ->
        Text(
            text = stringResource(R.string.vault_settings),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp).semantics { heading() },
        )
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            PreferenceSwitch(
                title = stringResource(R.string.unlock_with_biometrics),
                icon = NextIcons.Fingerprint,
                description = stringResource(
                    id = if (available || biometricEnabled) {
                        R.string.vault_biometric_description
                    } else {
                        R.string.vault_biometric_unavailable
                    },
                ),
                isChecked = biometricEnabled,
                enabled = !authenticating && !changePinRequested && (biometricEnabled || available),
                isFirstItem = true,
                onClick = {
                    if (biometricEnabled) onBiometricEnabledChange(false) else authenticating = true
                },
            )
            PreferenceItem(
                title = stringResource(R.string.vault_change_pin),
                description = stringResource(R.string.vault_current_pin_description),
                icon = NextIcons.Lock,
                enabled = !authenticating && !changePinRequested,
                isLastItem = true,
                onClick = {
                    changePinRequested = true
                    closeSheet()
                },
            )
        }
    }

    if (authenticating) {
        VaultBiometricPrompt(
            title = stringResource(R.string.enable_biometric_unlock),
            negativeButtonText = stringResource(R.string.cancel),
            onResult = { authenticated ->
                authenticating = false
                if (authenticated) onBiometricEnabledChange(true)
            },
        )
    }
}
