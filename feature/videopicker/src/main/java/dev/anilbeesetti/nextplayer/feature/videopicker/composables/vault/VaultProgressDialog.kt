package dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VaultProgressDialog(message: String) {
    ExpressiveDialog(
        title = message,
        onDismissRequest = {},
        dialogProperties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}
