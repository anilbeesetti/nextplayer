package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberSettingsSheetDismissal(): SettingsSheetDismissal {
    val scope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(
            SheetValue.Hidden,
            SheetValue.Expanded,
        ),
    )
    return remember(
        scope,
        sheetState,
    ) {
        SettingsSheetDismissal(
            scope,
            sheetState,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
internal class SettingsSheetDismissal(
    private val scope: CoroutineScope,
    val sheetState: SheetState,
) {
    var isClosing by mutableStateOf(false)
        private set

    fun close(onDismiss: () -> Unit, beforeHide: () -> Unit = {}) {
        if (isClosing) return
        isClosing = true
        beforeHide()
        scope.launch {
            try {
                sheetState.hide()
                if (!sheetState.isVisible) onDismiss()
            } finally {
                isClosing = false
            }
        }
    }
}
