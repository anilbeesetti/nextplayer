package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Constraints
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.listen
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.core.model.VideoContentScale
import dev.anilbeesetti.nextplayer.feature.player.extensions.VideoZoomRange
import dev.anilbeesetti.nextplayer.feature.player.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.next
import dev.anilbeesetti.nextplayer.feature.player.extensions.videoZoom
import dev.anilbeesetti.nextplayer.feature.player.service.getVideoZoom
import dev.anilbeesetti.nextplayer.feature.player.service.setVideoZoom
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@UnstableApi
@Composable
fun rememberVideoZoomAndContentScaleState(
    player: Player,
    initialContentScale: VideoContentScale,
    enableZoomGesture: Boolean,
    enablePanGesture: Boolean,
    onContentScaleChanged: (VideoContentScale) -> Unit = {},
): VideoZoomAndContentScaleState {
    val coroutineScope = rememberCoroutineScope()
    val videoZoomAndContentScaleState = remember(
        player,
        initialContentScale,
        enableZoomGesture,
        enablePanGesture,
    ) {
        VideoZoomAndContentScaleState(
            player = player,
            initialContentScale = initialContentScale,
            enableZoomGesture = enableZoomGesture,
            enablePanGesture = enablePanGesture,
            onContentScaleChanged = onContentScaleChanged,
            coroutineScope = coroutineScope,
        )
    }
    LaunchedEffect(videoZoomAndContentScaleState) { videoZoomAndContentScaleState.observe() }
    return videoZoomAndContentScaleState
}

@Stable
class VideoZoomAndContentScaleState(
    private val player: Player,
    initialContentScale: VideoContentScale,
    private val enableZoomGesture: Boolean = true,
    private val enablePanGesture: Boolean = true,
    private val onContentScaleChanged: (VideoContentScale) -> Unit,
    private val coroutineScope: CoroutineScope,
) {
    companion object Companion {
        private const val CONTENT_SCALE_INDICATOR_DURATION_MS = 1000L
    }

    var videoContentScale: VideoContentScale by mutableStateOf(value = initialContentScale)
        private set

    var zoom: Float by mutableFloatStateOf(player.currentMediaItem?.mediaMetadata?.videoZoom ?: 1f)
        private set

    var isZoomReady by mutableStateOf(player !is MediaController || player.currentMediaItem == null)
        private set

    var offset: Offset by mutableStateOf(Offset.Zero)
        private set

    var isZooming: Boolean by mutableStateOf(value = false)
        private set

    var showContentScaleIndicator: Boolean by mutableStateOf(value = false)
        private set

    private var showContentScaleJob: Job? = null
    private var restoreZoomJob: Job? = null

    fun onVideoContentScaleChanged(newContentScale: VideoContentScale) {
        cancelZoomRestore()
        videoContentScale = newContentScale
        zoom = 1f
        offset = Offset.Zero
        saveZoom()
        onContentScaleChanged(videoContentScale)
        showContentScaleIndicator()
    }

    private fun showContentScaleIndicator() {
        showContentScaleJob?.cancel()
        showContentScaleIndicator = true
        showContentScaleJob = coroutineScope.launch {
            delay(timeMillis = CONTENT_SCALE_INDICATOR_DURATION_MS)
            showContentScaleIndicator = false
            showContentScaleJob = null
        }
    }

    fun switchToNextVideoContentScale() {
        onVideoContentScaleChanged(videoContentScale.next())
    }

    fun onZoomPanGesture(constraints: Constraints, panChange: Offset, zoomChange: Float) {
        if (player.duration == C.TIME_UNSET) return
        if (!enableZoomGesture || !isZoomReady) return

        if (!isZooming) cancelZoomRestore()
        isZooming = true
        zoom = (zoom * zoomChange).coerceIn(VideoZoomRange)

        val extraWidth = (zoom - 1) * constraints.maxWidth
        val extraHeight = (zoom - 1) * constraints.maxHeight

        val maxX = abs(x = extraWidth / 2)
        val maxY = abs(x = extraHeight / 2)

        if (enablePanGesture) {
            offset = Offset(
                x = (offset.x + zoom * panChange.x).coerceIn(
                    minimumValue = -maxX,
                    maximumValue = maxX,
                ),
                y = (offset.y + zoom * panChange.y).coerceIn(
                    minimumValue = -maxY,
                    maximumValue = maxY,
                ),
            )
        }
    }

    fun onZoomPanGestureEnd() {
        if (!isZooming) return
        isZooming = false
        saveZoom()
    }

    suspend fun observe() {
        restoreZoom()
        try {
            player.listen { events ->
                if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                    isZooming = false
                    offset = Offset.Zero
                    restoreZoom()
                }
            }
        } finally {
            restoreZoomJob?.cancel()
        }
    }

    private fun restoreZoom() {
        restoreZoomJob?.cancel()
        val item = player.currentMediaItem
        zoom = item?.mediaMetadata?.videoZoom ?: 1f
        if (player !is MediaController || item == null) {
            isZoomReady = true
            return
        }
        restoreZoomJob = coroutineScope.launch {
            // Media3 can suppress timeline updates when only metadata extras changed.
            val savedZoom = player.getVideoZoom(item.mediaId)
            if (player.currentMediaItem?.mediaId == item.mediaId) {
                if (savedZoom != null) zoom = savedZoom
                isZoomReady = true
            }
        }
    }

    private fun cancelZoomRestore() {
        restoreZoomJob?.cancel()
        isZoomReady = true
    }

    private fun saveZoom() {
        val item = player.currentMediaItem ?: return
        if (player is MediaController) {
            player.setVideoZoom(
                item.mediaId,
                zoom,
            )
        } else {
            player.replaceMediaItem(
                player.currentMediaItemIndex,
                item.copy(videoZoom = zoom),
            )
        }
    }
}
