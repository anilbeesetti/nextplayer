package dev.anilbeesetti.nextplayer.feature.player.ui

import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.util.lerp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberRepeatButtonState
import androidx.media3.ui.compose.state.rememberShuffleButtonState
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.NextListItemIconButton
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistReorderHandle
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.LocalQueueArtworkAspectRatio
import dev.anilbeesetti.nextplayer.feature.player.buttons.RepeatPlaybackIcon
import dev.anilbeesetti.nextplayer.feature.player.buttons.ShufflePlaybackIcon
import dev.anilbeesetti.nextplayer.feature.player.service.setQueueShuffleEnabled
import dev.anilbeesetti.nextplayer.feature.player.state.RemovedQueueItem
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaylistState
import dev.anilbeesetti.nextplayer.feature.player.utils.playlistQueueKey
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.calvin.reorderable.DragGestureDetector
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import sh.calvin.reorderable.rememberScroller

private val QueueRowHorizontalInset = 16.dp
private val QueueCurrentItemCorner = CornerSize(60.dp)
private val QueueNextUpShape = RoundedCornerShape(10.dp)
private val QueueShuffleTravel = 6.dp
private val QueueShuffleMotion = tween<Float>(
    durationMillis = 200,
    easing = FastOutSlowInEasing,
)

@OptIn(UnstableApi::class)
@Composable
fun BoxScope.PlaylistView(
    modifier: Modifier = Modifier,
    show: Boolean,
    player: Player,
    renamedVideoTitles: Map<Uri, String>,
) {
    OverlayView(
        modifier = modifier,
        show = show,
        title = stringResource(R.string.now_playing),
        titleAction = { QueuePlaybackActions(player) },
    ) {
        PlaybackQueueContent(
            player = player,
            renamedVideoTitles = renamedVideoTitles,
        )
    }
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlaybackQueueContent(
    player: Player,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
    renamedVideoTitles: Map<Uri, String> = emptyMap(),
    groupRows: Boolean = true,
    onReorderDragChanged: ((Boolean) -> Unit)? = null,
    lazyListState: LazyListState = rememberLazyListState(),
) {
    val hapticFeedback = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme
    val cornerMotion = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val innerCorners = if (groupRows) MaterialTheme.shapes.small else QueueNextUpShape
    val outerCorners = MaterialTheme.shapes.large
    val rowColors = ListItemDefaults.segmentedColors(
        containerColor = if (groupRows) Color.Unspecified else colorScheme.surfaceContainerLowest,
        contentColor = if (groupRows) Color.Unspecified else colorScheme.onSurface,
        selectedContainerColor = colorScheme.primaryContainer,
        selectedContentColor = colorScheme.onPrimaryContainer,
    )
    val currentRowColors = rowColors.copy(
        draggedContainerColor = colorScheme.primaryContainer,
        draggedContentColor = colorScheme.onPrimaryContainer,
    )
    val context = LocalContext.current
    val hasTouchscreen = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    }
    val playlistState = rememberPlaylistState(player = player)
    val isShuffled = playlistState.isShuffled
    var animatedShuffle by remember(playlistState) { mutableStateOf(isShuffled) }
    val shuffleMotion = remember(playlistState) { Animatable(0f) }
    val settlingShuffle by remember(shuffleMotion) {
        derivedStateOf { shuffleMotion.value != 0f }
    }
    val shuffling = animatedShuffle != isShuffled || settlingShuffle
    var draggedRowKey by remember(playlistState) { mutableStateOf<String?>(null) }
    LaunchedEffect(
        lazyListState,
        draggedRowKey,
    ) {
        val key = draggedRowKey ?: return@LaunchedEffect
        var lastVisibleAnchor: Pair<Int, Int>? = null
        snapshotFlow { lazyListState.layoutInfo }.collect { layout ->
            if (layout.visibleItemsInfo.any { it.key == key }) {
                lastVisibleAnchor = lazyListState.firstVisibleItemIndex to
                    lazyListState.firstVisibleItemScrollOffset
            } else if (draggedRowKey == key && playlistState.isReordering &&
                !playlistState.isMovePending
            ) {
                // Keep the backing item available if a remeasure moves it outside the viewport.
                lastVisibleAnchor?.let { (index, offset) ->
                    lastVisibleAnchor = null
                    lazyListState.requestScrollToItem(
                        index,
                        offset,
                    )
                }
            }
        }
    }
    val edgeScrollState = remember(lazyListState) {
        object : ScrollableState by lazyListState {
            override suspend fun scroll(
                scrollPriority: MutatePriority,
                block: suspend ScrollScope.() -> Unit,
            ) = coroutineScope {
                // Keep retries frame-bound, even if a viewport restore cancels the scroll immediately.
                withFrameNanos {}
                launch {
                    lazyListState.scroll(
                        scrollPriority,
                        block,
                    )
                }.join()
            }
        }
    }
    val reorderableLazyListState = rememberReorderableLazyListState(
        lazyListState = lazyListState,
        // Next Up's floating toolbar covers the bottom of the scrollable viewport.
        scrollThresholdPadding = PaddingValues(bottom = bottomInset),
        scroller = rememberScroller(
            scrollableState = edgeScrollState,
            // Match the library's default edge-scroll speed.
            pixelAmountProvider = { lazyListState.layoutInfo.viewportSize.height * 0.05f },
        ),
    ) { from, to ->
        if (playlistState.previewMove(
                from.index,
                to.index,
            )
        ) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }

    LaunchedEffect(
        playlistState,
        isShuffled,
    ) {
        val currentIndex = playlistState.currentQueueIndex
        val firstVisibleKey = lazyListState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.index == lazyListState.firstVisibleItemIndex }?.key
        val alreadyAnchored = firstVisibleKey == playlistState.currentRowKey &&
            lazyListState.firstVisibleItemScrollOffset == 0
        if (!alreadyAnchored && currentIndex in 0 until playlistState.mediaItemCount) {
            lazyListState.requestScrollToItem(currentIndex)
        }
        if (animatedShuffle != isShuffled) {
            shuffleMotion.snapTo(if (isShuffled) 1f else -1f)
            animatedShuffle = isShuffled
            shuffleMotion.animateTo(
                0f,
                QueueShuffleMotion,
            )
        }
    }

    val removedItem = playlistState.removedQueueItem
    LaunchedEffect(removedItem) {
        if (removedItem != null) {
            delay((removedItem.deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0))
            playlistState.expireQueueRemoval(removedItem)
        }
    }

    Box(modifier) {
        if (playlistState.mediaItemCount == 0) {
            NextEmptyState(
                icon = NextIcons.Video,
                title = stringResource(R.string.no_videos_in_queue),
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val currentItemKey = playlistState.currentRowKey
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val thumbnailWidth = min(
                    100.dp,
                    maxWidth * 0.25f,
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize().clipToBounds(),
                    state = lazyListState,
                    contentPadding = PaddingValues(
                        start = QueueRowHorizontalInset,
                        end = QueueRowHorizontalInset,
                        bottom = 16.dp + bottomInset,
                    ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(
                        count = playlistState.mediaItemCount,
                        key = playlistState::getRowKey,
                    ) { index ->
                        val mediaItem = playlistState.getMediaItemAt(index)
                        val rowKey = playlistState.getRowKey(index)
                        val isCurrentItem = rowKey == currentItemKey
                        val isFirstItem = index == 0
                        val isLastItem = index == playlistState.mediaItemCount - 1
                        val canEdit = playlistState.canEditQueue
                        ReorderableItem(
                            state = reorderableLazyListState,
                            key = rowKey,
                            // Incoming rows can come from far outside the viewport. Settle them
                            // in place instead of animating them in from their old positions.
                            animateItemModifier = if (shuffling) {
                                Modifier.graphicsLayer {
                                    if (!isCurrentItem) {
                                        translationY =
                                            QueueShuffleTravel.toPx() * shuffleMotion.value
                                    }
                                }
                            } else {
                                Modifier.animateItem()
                            },
                        ) {
                            val uri = mediaItem.localConfiguration?.uri
                            val progress by animateFloatAsState(
                                targetValue = if (isCurrentItem) 1f else 0f,
                                animationSpec = cornerMotion,
                                label = "Queue row corners",
                            )
                            val top = if (groupRows && isFirstItem) outerCorners else innerCorners
                            val bottom = if (groupRows && isLastItem) outerCorners else innerCorners
                            val shape = remember(
                                top,
                                bottom,
                                progress,
                            ) {
                                RoundedCornerShape(
                                    topStart = top.topStart.toCurrentCorner(progress),
                                    topEnd = top.topEnd.toCurrentCorner(progress),
                                    bottomStart = bottom.bottomStart.toCurrentCorner(progress),
                                    bottomEnd = bottom.bottomEnd.toCurrentCorner(progress),
                                )
                            }
                            PlaylistItemView(
                                mediaItem = mediaItem,
                                thumbnailWidth = thumbnailWidth,
                                renamedTitle = renamedVideoTitles[uri],
                                shape = shape,
                                colors = if (isCurrentItem) currentRowColors else rowColors,
                                isCurrentItem = isCurrentItem,
                                canReorder = canEdit && !playlistState.isMovePending &&
                                    playlistState.mediaItemCount > 1,
                                dragFromHandle = onReorderDragChanged != null,
                                onReorderDragChanged = { dragging ->
                                    draggedRowKey = if (dragging) rowKey else null
                                    onReorderDragChanged?.invoke(dragging)
                                },
                                showRemoveButton =
                                    !hasTouchscreen && canEdit && playlistState.mediaItemCount > 1,
                                allowSwipe = hasTouchscreen && canEdit &&
                                    playlistState.isUpcomingItem(index),
                                onSwipeRemove = {
                                    playlistState.swipeRemoveItem(mediaItem.playlistQueueKey)
                                },
                                onDrop = playlistState::commitMove,
                                onCancelReorder = playlistState::cancelMove,
                                onClick = { playlistState.seekToItem(index = index) },
                                onDelete = { playlistState.removeItem(index = index) },
                            )
                        }
                    }
                }
                QueueRemovalUndo(
                    item = removedItem,
                    renamedVideoTitles = renamedVideoTitles,
                    canUndo = playlistState.canEditQueue && !playlistState.isReordering,
                    onUndo = playlistState::undoQueueRemoval,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .then(
                            if (groupRows) {
                                Modifier.navigationBarsPadding()
                            } else {
                                Modifier.padding(bottom = bottomInset)
                            },
                        )
                        .padding(16.dp),
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QueuePlaybackActions(player: Player) {
    val shuffle = rememberShuffleButtonState(player)
    val repeat = rememberRepeatButtonState(player)
    val repeatMode = repeat.repeatModeState
    val repeating = repeatMode != Player.REPEAT_MODE_OFF
    val colors = MaterialTheme.colorScheme

    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        FilledTonalIconToggleButton(
            checked = shuffle.shuffleOn,
            onCheckedChange = player::setQueueShuffleEnabled,
            shapes = IconButtonDefaults.toggleableShapes(),
            enabled = shuffle.isEnabled,
            modifier = Modifier.tvFocusRing(),
            colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                containerColor = colors.surfaceContainerHighest,
                contentColor = colors.onSurfaceVariant,
                checkedContainerColor = colors.primary,
                checkedContentColor = colors.onPrimary,
            ),
        ) {
            ShufflePlaybackIcon(shuffleOn = shuffle.shuffleOn)
        }
        FilledTonalIconButton(
            onClick = repeat::onClick,
            shapes = IconButtonDefaults.shapes(),
            enabled = repeat.isEnabled,
            modifier = Modifier.tvFocusRing(),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = if (repeating) colors.primary else colors.surfaceContainerHighest,
                contentColor = if (repeating) colors.onPrimary else colors.onSurfaceVariant,
            ),
        ) {
            RepeatPlaybackIcon(repeatMode = repeatMode)
        }
    }
}

private fun CornerSize.toCurrentCorner(progress: Float): CornerSize {
    if (progress == 0f) return this
    if (progress == 1f) return QueueCurrentItemCorner
    val restingCorner = this
    return object : CornerSize {
        override fun toPx(shapeSize: Size, density: Density): Float = lerp(
            restingCorner.toPx(
                shapeSize,
                density,
            ),
            QueueCurrentItemCorner.toPx(
                shapeSize,
                density,
            ),
            progress,
        ).coerceAtLeast(0f)
    }
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReorderableCollectionItemScope.PlaylistItemView(
    mediaItem: MediaItem,
    thumbnailWidth: Dp,
    renamedTitle: String?,
    shape: Shape,
    colors: ListItemColors,
    isCurrentItem: Boolean,
    canReorder: Boolean,
    dragFromHandle: Boolean,
    onReorderDragChanged: (Boolean) -> Unit,
    showRemoveButton: Boolean,
    allowSwipe: Boolean,
    onSwipeRemove: () -> Boolean,
    onDrop: () -> Unit,
    onCancelReorder: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hapticFeedback = LocalHapticFeedback.current
    val pinContainer = LocalPinnableContainer.current
    var dragPin by remember { mutableStateOf<PinnableContainer.PinnedHandle?>(null) }
    var released by remember { mutableStateOf(false) }
    val gestureDetector = remember(dragFromHandle) {
        val detector = if (dragFromHandle) {
            DragGestureDetector.Press
        } else {
            DragGestureDetector.LongPress
        }
        DragGestureDetector { onStart, onEnd, onCancel, onDrag ->
            with(detector) {
                detect(
                    onDragStart = onStart,
                    onDragEnd = {
                        released = true
                        onEnd()
                    },
                    onDragCancel = onCancel,
                    onDrag = onDrag,
                )
            }
        }
    }
    val dragModifier = Modifier.draggableHandle(
        enabled = canReorder,
        onDragStarted = {
            released = false
            // Keep the gesture owner composed if the list briefly measures it outside the viewport.
            dragPin = pinContainer?.pin()
            onReorderDragChanged(true)
            hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        },
        onDragStopped = {
            // The reorder library also calls this when the gesture is cancelled or disposed.
            if (released) {
                onDrop()
                hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd)
            } else {
                onCancelReorder()
            }
            dragPin?.release()
            dragPin = null
            onReorderDragChanged(false)
        },
        interactionSource = interactionSource,
        dragGestureDetector = gestureDetector,
    )
    QueueSwipeItem(
        enabled = allowSwipe,
        leadingInset = QueueRowHorizontalInset,
        removeLabel = stringResource(R.string.remove),
        onRemove = onSwipeRemove,
    ) { rowModifier, canPlay ->
        PlayerVideoListItem(
            title = renamedTitle ?: mediaItem.mediaMetadata.title?.toString()
                ?: stringResource(R.string.unknown),
            modifier = rowModifier
                .fillMaxWidth()
                .then(if (dragFromHandle) Modifier else dragModifier),
            selected = isCurrentItem,
            useCurrentItemInteractionStyle = isCurrentItem,
            contentPadding = PaddingValues(
                top = 8.dp,
                end = 8.dp,
                bottom = 8.dp,
            ),
            interactionSource = interactionSource,
            isFirstItem = false,
            isLastItem = false,
            shape = shape,
            colors = colors,
            onClick = { if (canPlay) onClick() },
            leadingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlaylistReorderHandle(if (dragFromHandle) dragModifier else Modifier)
                    PlayerVideoThumbnail(
                        videoSource = mediaItem.mediaId,
                        durationMillis = mediaItem.mediaMetadata.durationMs,
                        artworkAspectRatio = LocalQueueArtworkAspectRatio.current,
                        modifier = Modifier.width(thumbnailWidth),
                    )
                }
            },
            trailingContent = if (showRemoveButton) {
                {
                    NextListItemIconButton(
                        icon = NextIcons.Close,
                        contentDescription = stringResource(R.string.remove),
                        onClick = onDelete,
                        highlighted = isCurrentItem,
                    )
                }
            } else {
                null
            },
        )
    }
}

@Composable
private fun QueueRemovalUndo(
    item: RemovedQueueItem?,
    renamedVideoTitles: Map<Uri, String>,
    canUndo: Boolean,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = item,
        contentKey = { it != null },
        modifier = modifier,
        transitionSpec = {
            (
                (fadeIn() + slideInVertically { it }) togetherWith
                    (fadeOut() + slideOutVertically { it })
                ).using(null)
        },
        label = "Queue removal",
    ) { removal ->
        if (removal != null) {
            val visible = removal === item
            val mediaItem = removal.mediaItem
            val uri = mediaItem.localConfiguration?.uri
            val name = renamedVideoTitles[uri]
                ?: mediaItem.mediaMetadata.title?.toString()
                ?: uri?.lastPathSegment
                ?: stringResource(R.string.unknown)
            Snackbar(
                modifier = Modifier.widthIn(max = 480.dp).testTag("queue_removal_undo")
                    .semantics { if (!visible) hideFromAccessibility() },
                shape = RoundedCornerShape(16.dp),
                action = {
                    TextButton(
                        onClick = { if (visible && canUndo) onUndo() },
                        enabled = visible && canUndo,
                        modifier = Modifier.tvFocusRing(CircleShape),
                    ) {
                        Text(
                            stringResource(R.string.undo),
                            color = SnackbarDefaults.actionColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        name,
                        Modifier.weight(
                            1f,
                            fill = false,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(R.string.queue_video_removed),
                        color = SnackbarDefaults.contentColor.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}
