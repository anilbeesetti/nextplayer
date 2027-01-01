package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.common.extensions.isPipFeatureSupported
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SavedPlayerLayout
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.currentBottomControlsOrientation
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls
import dev.anilbeesetti.nextplayer.feature.player.state.rememberChaptersState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVisiblePlaybackProgress
import dev.anilbeesetti.nextplayer.feature.player.ui.preview.rememberPreviewPlayer

@OptIn(UnstableApi::class)
@Composable
fun CustomizeControlsScreen(
    preferences: PlayerPreferences,
    onSave: (SavedPlayerLayout) -> Unit,
    onApply: (SavedPlayerLayout) -> Unit = {},
    onDelete: (String) -> Unit,
    onNavigateUp: () -> Unit,
    layoutOrientation: BottomControlsOrientation? = null,
    pickerScaffold: (@Composable (content: @Composable (Modifier) -> Unit) -> Unit)? = null,
) {
    val context = LocalContext.current
    val player = rememberPreviewPlayer()
    val progress = rememberVisiblePlaybackProgress(
        player,
        visible = false,
    )
    val chapters = rememberChaptersState(
        player,
        progress,
    )
    val orientation = currentBottomControlsOrientation()
    CompositionLocalProvider(
        LocalUseMaterialYouControls provides preferences.useMaterialYouControls,
        LocalIncludeSystemBarInsets provides true,
        LocalAvoidControlsDisplayCutout provides preferences.avoidControlsDisplayCutout,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val previewRotated = layoutOrientation != null && layoutOrientation != orientation
            val previewWidth = if (previewRotated) maxHeight else maxWidth
            val previewHeight = if (previewRotated) maxWidth else maxHeight
            PlayerLayoutStudio(
                orientation = orientation,
                previewAspectRatio = if (previewHeight > 0.dp) previewWidth / previewHeight else 1f,
                previewWindowWidth = previewWidth,
                previewTitle = stringResource(R.string.media_name),
                previewDecoderMode = null,
                activeScreen = true,
                preferences = preferences,
                progressState = progress,
                chaptersState = chapters,
                isPipSupported = context.isPipFeatureSupported,
                isTv = context.isTelevision,
                onSave = onSave,
                onApply = onApply,
                onDelete = onDelete,
                onDismiss = onNavigateUp,
                layoutOrientation = layoutOrientation,
                pickerScaffold = pickerScaffold,
            )
        }
    }
}
