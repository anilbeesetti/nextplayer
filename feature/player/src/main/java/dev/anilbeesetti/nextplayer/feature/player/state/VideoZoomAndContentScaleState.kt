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
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.listen
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.core.model.VideoContentScale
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
    onEvent: (VideoZoomEvent) -> Unit = {},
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
            onEvent = onEvent,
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
    private val onEvent: (VideoZoomEvent) -> Unit,
    private val coroutineScope: CoroutineScope,
) {
    companion object Companion {
        private const val MIN_ZOOM = 0.25f
        private const val MAX_ZOOM = 4f
        private const val CONTENT_SCALE_INDICATOR_DURATION_MS = 1000L
    }

    var videoContentScale: VideoContentScale by mutableStateOf(value = initialContentScale)
        private set

    var zoom: Float by mutableFloatStateOf(value = 1f)
        private set

    var offset: Offset by mutableStateOf(Offset.Zero)
        private set

    var isZooming: Boolean by mutableStateOf(value = false)
        private set

    var showContentScaleIndicator: Boolean by mutableStateOf(value = false)
        private set

    private var showContentScaleJob: Job? = null
    private var zoomRevision = 0L
    private var isZoomReady = player !is MediaController

    fun onVideoContentScaleChanged(newContentScale: VideoContentScale) {
        videoContentScale = newContentScale
        zoom = 1f
        offset = Offset.Zero
        onEvent(VideoZoomEvent.ContentScaleChanged(contentScale = videoContentScale))
        updateVideoScaleMetadataAndSendEvent()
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

        isZooming = true
        zoomRevision++
        zoom = (zoom * zoomChange).coerceIn(
            minimumValue = MIN_ZOOM,
            maximumValue = MAX_ZOOM,
        )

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
        updateVideoScaleMetadataAndSendEvent()
    }

    suspend fun observe(): Unit = coroutineScope {
        var refresh: Job? = null

        fun refreshZoom() {
            refresh?.cancel()
            val fallback = player.currentMediaItem?.mediaMetadata?.videoZoom ?: 1f
            if (player is MediaController) {
                isZooming = false
                isZoomReady = false
                val revision = zoomRevision
                refresh = launch {
                    val savedZoom = player.getVideoZoom()
                    if (zoomRevision == revision) zoom = savedZoom ?: fallback
                    isZoomReady = true
                }
            } else {
                zoom = fallback
            }
        }

        refreshZoom()
        player.listen { events ->
            if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION) ||
                (player !is MediaController && events.contains(Player.EVENT_MEDIA_METADATA_CHANGED))
            ) {
                refreshZoom()
            }
        }
    }

    private fun updateVideoScaleMetadataAndSendEvent(zoom: Float = this.zoom) {
        val currentMediaItem = player.currentMediaItem ?: return
        zoomRevision++
        if (player is MediaController) {
            player.setVideoZoom(zoom)
        } else {
            player.replaceMediaItem(
                player.currentMediaItemIndex,
                currentMediaItem.copy(videoZoom = zoom),
            )
        }
        onEvent(
            VideoZoomEvent.ZoomChanged(
                mediaItem = currentMediaItem,
                zoom = zoom,
            ),
        )
    }
}

sealed interface VideoZoomEvent {
    data class ContentScaleChanged(val contentScale: VideoContentScale) : VideoZoomEvent
    data class ZoomChanged(val mediaItem: MediaItem, val zoom: Float) : VideoZoomEvent
}
