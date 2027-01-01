package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp
import androidx.media3.common.Player
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.state.PlaybackSnapshot
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaylistState
import dev.anilbeesetti.nextplayer.feature.player.ui.PlaybackQueueContent
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Where the artwork and the queue panel rest at each stage, in pixels within the player. */
internal class QueueStageGeometry(
    width: Float,
    height: Float,
    topInset: Float,
    blockHeight: Float,
    density: Density,
    artworkAspectRatio: Float = PlaybackArtworkAspectRatio,
) {
    val gap = with(density) { 8.dp.toPx() }
    val rowHeightDp = 72.dp
    private val rowHeight = with(density) { rowHeightDp.toPx() }

    /** In the queue the artwork becomes the mini row's thumbnail. */
    val thumbnail = with(density) {
        Rect(
            16.dp.toPx(),
            12.dp.toPx(),
            (16.dp + 48.dp * artworkAspectRatio).toPx(),
            60.dp.toPx(),
        )
    }
    val queuePanelTop = rowHeight + with(density) { 4.dp.toPx() }

    /** Half way the artwork is a full-width banner, up behind the status bar. */
    val halfArtwork: Rect
    val halfPanelTop: Float

    /** On shorter screens the half stage tightens the controls to give the queue more room. */
    val seekLift: Float
    val transportLift: Float
    val transportCut: Float

    init {
        // Phones get the full width; only very short windows shrink the banner to keep the queue.
        // The title rests two gaps above the artwork's bottom; the block runs on to the transport.
        val room = height - with(density) { 160.dp.toPx() } - blockHeight + gap + topInset
        val artworkHeight = room.coerceIn(
            minOf(
                rowHeight * 2,
                width / artworkAspectRatio,
            ),
            width / artworkAspectRatio,
        )
        val artworkWidth = artworkHeight * artworkAspectRatio
        val left = (width - artworkWidth) / 2
        halfArtwork = Rect(
            left,
            -topInset,
            left + artworkWidth,
            artworkHeight - topInset,
        )
        val loose = halfArtwork.bottom - gap * 2 + blockHeight + gap
        val most = with(density) {
            floatArrayOf(
                12.dp.toPx(),
                12.dp.toPx(),
                16.dp.toPx(),
            )
        }
        val squeeze = ((loose - height * .6f) / most.sum()).coerceIn(
            0f,
            1f,
        )
        seekLift = most[0] * squeeze
        transportLift = seekLift + most[1] * squeeze
        transportCut = most[2] * squeeze
        halfPanelTop = loose - transportLift - transportCut
    }
}

/** The artwork while the queue shows: it grows into a banner and settles as a thumbnail. */
@Composable
internal fun QueueArtworkBanner(
    snapshot: PlaybackSnapshot,
    bounds: () -> Rect,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    landscape: Boolean = false,
) {
    val fade = MaterialTheme.colorScheme.primaryContainer
    Box(
        Modifier.followBounds(bounds).graphicsLayer {
            shape = RoundedCornerShape(
                queueArtworkCorner(
                    progress(),
                    landscape,
                ),
            )
            clip = true
        }.then(modifier).testTag("queue_artwork"),
    ) {
        PlaybackArtwork(
            snapshot,
            Modifier.fillMaxSize(),
            RectangleShape,
        )
        if (!landscape) {
            Spacer(
                Modifier.fillMaxSize().drawWithCache {
                    val bottomFade = Brush.verticalGradient(
                        .5f to Color.Transparent,
                        1f to fade,
                    )
                    onDrawBehind {
                        val strength = queueArtworkFadeStrength(progress())
                        if (strength > 0f) {
                            drawRect(
                                bottomFade,
                                alpha = strength,
                            )
                        }
                    }
                },
            )
        }
    }
}

/** Draw above the moving artwork and below the header, starting at the screen edge. */
@Composable
internal fun QueueArtworkTopScrim(topInset: Float, progress: () -> Float) {
    val fade = MaterialTheme.colorScheme.primaryContainer
    val density = LocalDensity.current
    val statusBarHeight = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    Spacer(
        Modifier.fillMaxWidth().height(statusBarHeight + 64.dp)
            .offset {
                IntOffset(
                    0,
                    -topInset.roundToInt(),
                )
            }
            .drawWithCache {
                // Sample one smooth curve across the full scrim, including the status bar edge.
                val colors = List(17) { index ->
                    val fraction = index / 16f
                    val opacity = .84f * (
                        1f - smoothStep(
                            0f,
                            1f,
                            fraction,
                        )
                        )
                    fade.copy(alpha = opacity)
                }
                val topFade = Brush.verticalGradient(colors)
                onDrawBehind {
                    val strength = queueArtworkFadeStrength(progress())
                    if (strength > 0f) {
                        drawRect(
                            topFade,
                            alpha = strength,
                        )
                    }
                }
            },
    )
}

private fun queueArtworkFadeStrength(progress: Float): Float {
    val fadeIn = smoothStep(
        .05f,
        .6f,
        progress,
    )
    val fadeOut = smoothStep(
        1f,
        1.4f,
        progress,
    )
    return fadeIn * (1f - fadeOut)
}

/** Landscape goes straight to the thumbnail. Portrait passes through a square banner. */
internal fun queueArtworkCorner(progress: Float, landscape: Boolean): Dp {
    val thumbnailCorner = 12.dp
    if (landscape) {
        return lerp(
            ExpandedPlaybackArtworkCorner,
            thumbnailCorner,
            (progress / 2f).coerceIn(
                0f,
                1f,
            ),
        )
    }
    return if (progress <= 1f) {
        lerp(
            ExpandedPlaybackArtworkCorner,
            0.dp,
            progress.coerceIn(
                0f,
                1f,
            ),
        )
    } else {
        lerp(
            0.dp,
            thumbnailCorner,
            (progress - 1f).coerceAtMost(1f),
        )
    }
}

/** The player folded into one row above the queue; the banner supplies its thumbnail. */
@Composable
internal fun QueueMiniRow(
    player: Player,
    snapshot: PlaybackSnapshot,
    title: String,
    secondary: String,
    controlsEnabled: Boolean,
    progress: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().graphicsLayer {
            val value = progress()
            alpha = smoothStep(
                1.4f,
                2f,
                value,
            )
            translationY = 12.dp.toPx() * (
                1f - smoothStep(
                    1.3f,
                    2f,
                    value,
                )
                )
        }.tvFocusRing(RoundedCornerShape(16.dp)).clickable(onClick = onClick)
            .padding(end = 8.dp).testTag("queue_mini_row"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(16.dp + 48.dp * LocalControlsArtworkAspectRatio.current + 12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                secondary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(4.dp))
        PlaybackCompactTransport(
            player,
            snapshot,
            controlsEnabled,
        )
    }
}

/** The queue under the player; its handle drags it and the list hands it scrolls first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QueuePanel(
    player: Player,
    sheet: PlaybackQueueSheet,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
    canChangeSpeed: Boolean = player.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH),
) {
    val toolbarVisible by remember(sheet) {
        derivedStateOf { sheet.stage == QueueStage.QUEUE && sheet.atRest }
    }
    val toolbarBottomPadding = bottomInset + QueueToolbarBottomMargin
    val toolbarBottomPaddingPx = with(LocalDensity.current) { toolbarBottomPadding.roundToPx() }
    val bottomInsetPx = with(LocalDensity.current) { bottomInset.roundToPx() }
    val queue = rememberPlaylistState(player)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val drag = rememberDraggableState { sheet.dragBy(it) }
    val reordering = remember { mutableStateOf(false) }
    val connection = remember(sheet) { QueueScrollConnection(sheet) { reordering.value } }
    Surface(
        // The panel always reaches the bottom, so its last rows and Undo stay on screen.
        modifier.layout { measurable, constraints ->
            val top = sheet.panelTop.roundToInt().coerceIn(
                0,
                constraints.maxHeight,
            )
            val placeable = measurable.measure(
                Constraints.fixed(
                    constraints.maxWidth,
                    constraints.maxHeight - top + bottomInsetPx,
                ),
            )
            layout(
                constraints.maxWidth,
                constraints.maxHeight,
            ) {
                placeable.place(
                    0,
                    top,
                )
            }
        }.testTag("playback_queue"),
        shape = RoundedCornerShape(
            topStart = 28.dp,
            topEnd = 28.dp,
        ),
        color = BottomSheetDefaults.ContainerColor,
    ) {
        Box {
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxWidth().draggable(
                        drag,
                        Orientation.Vertical,
                        enabled = !reordering.value,
                        onDragStopped = { sheet.settle(it) },
                    ).padding(bottom = 8.dp),
                ) {
                    BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.queue_next_up),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.headlineSmallEmphasized.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            pluralStringResource(
                                R.plurals.queue_videos_count,
                                queue.mediaItemCount,
                                queue.mediaItemCount,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                PlaybackQueueContent(
                    player,
                    Modifier.weight(1f).nestedScroll(connection),
                    bottomInset = if (toolbarVisible) {
                        toolbarBottomPadding + QueueToolbarHeight
                    } else {
                        bottomInset
                    },
                    groupRows = false,
                    onReorderDragChanged = { reordering.value = it },
                    lazyListState = listState,
                )
            }
            AnimatedVisibility(
                visible = toolbarVisible,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(
                        start = 8.dp,
                        end = 8.dp,
                        bottom = toolbarBottomPadding,
                    ),
                enter = slideInVertically(
                    animationSpec = tween(
                        160,
                        easing = FastOutSlowInEasing,
                    ),
                    initialOffsetY = { it + toolbarBottomPaddingPx },
                ),
                exit = slideOutVertically(
                    animationSpec = tween(120),
                    targetOffsetY = { it + toolbarBottomPaddingPx },
                ),
            ) {
                PlaybackQueueToolbar(
                    player = player,
                    hasCurrentItem = queue.currentQueueIndex in 0 until queue.mediaItemCount,
                    canClearQueue = queue.canEditQueue && queue.mediaItemCount > 1,
                    hasQueue = queue.mediaItemCount > 0,
                    canChangeSpeed = canChangeSpeed,
                    onLocateCurrent = {
                        val index = queue.currentQueueIndex
                        if (index in 0 until queue.mediaItemCount) {
                            scope.launch { listState.animateScrollToItem(index) }
                        }
                    },
                    onClearQueue = queue::clearExceptCurrentItem,
                    queueVideoUris = queue::queueVideoUris,
                )
            }
        }
    }
}

/** The list scrolls back to the top before a downward drag lowers the queue. */
private class QueueScrollConnection(
    private val sheet: PlaybackQueueSheet,
    private val isReordering: () -> Boolean,
) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        if (!isReordering() && available.y < 0f && source == NestedScrollSource.UserInput) {
            Offset(
                0f,
                sheet.raiseBy(available.y),
            )
        } else {
            Offset.Zero
        }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = if (!isReordering() && available.y > 0f && source == NestedScrollSource.UserInput) {
        Offset(
            0f,
            sheet.dragBy(available.y),
        )
    } else {
        Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (isReordering() || sheet.atRest) return Velocity.Zero
        sheet.settle(available.y)
        return available
    }
}

private fun Modifier.followBounds(bounds: () -> Rect): Modifier = this
    .offset {
        IntOffset(
            bounds().left.roundToInt(),
            bounds().top.roundToInt(),
        )
    }
    .layout { measurable, _ ->
        val rect = bounds()
        val placeable = measurable.measure(
            Constraints.fixed(
                rect.width.roundToInt().coerceAtLeast(0),
                rect.height.roundToInt().coerceAtLeast(0),
            ),
        )
        layout(
            placeable.width,
            placeable.height,
        ) {
            placeable.place(
                0,
                0,
            )
        }
    }
