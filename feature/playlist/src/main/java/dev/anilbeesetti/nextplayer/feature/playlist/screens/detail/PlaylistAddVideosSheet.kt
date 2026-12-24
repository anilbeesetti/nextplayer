package dev.anilbeesetti.nextplayer.feature.playlist.screens.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.ActionState
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistVideoPicker
import dev.anilbeesetti.nextplayer.core.ui.components.bottomSheetHorizontalInsets
import dev.anilbeesetti.nextplayer.core.ui.components.bottomSheetScrimColor
import dev.anilbeesetti.nextplayer.core.ui.components.togglePlaylistVideo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaylistAddVideosSheet(
    videos: List<Video>,
    updateState: ActionState,
    onAdd: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedUris by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val searchState = rememberTextFieldState()
    val isSaving by rememberUpdatedState(updateState.isRunning)
    val isSaved = updateState == ActionState.Success
    val canInteract = !isSaving && !isSaved
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(
            SheetValue.Hidden,
            SheetValue.Expanded,
        ),
        confirmValueChange = { it != SheetValue.Hidden || !isSaving },
    )

    LaunchedEffect(isSaved) {
        if (isSaved) {
            sheetState.hide()
            onDismiss()
        }
    }

    ModalBottomSheet(
        scrimColor = bottomSheetScrimColor(),
        onDismissRequest = { if (canInteract) onDismiss() },
        modifier = Modifier.statusBarsPadding(),
        sheetState = sheetState,
        sheetGesturesEnabled = canInteract,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = canInteract,
            shouldDismissOnClickOutside = canInteract,
        ),
        contentWindowInsets = {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
                .union(bottomSheetHorizontalInsets())
                .union(WindowInsets.ime)
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                start = 24.dp,
                end = 16.dp,
                bottom = 8.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.playlist_add_videos),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Button(
                onClick = { onAdd(selectedUris.toList()) },
                enabled = canInteract && selectedUris.isNotEmpty(),
            ) {
                Text(stringResource(R.string.playlist_add))
            }
        }
        PlaylistVideoPicker(
            videos = videos,
            selectedUris = selectedUris,
            onToggle = { uri ->
                selectedUris = selectedUris.togglePlaylistVideo(uri)
            },
            searchState = searchState,
            enabled = canInteract,
            error = updateState.errorMessage,
            bottomContentPadding = WindowInsets.navigationBars.asPaddingValues()
                .calculateBottomPadding() + 8.dp,
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
    }
}
