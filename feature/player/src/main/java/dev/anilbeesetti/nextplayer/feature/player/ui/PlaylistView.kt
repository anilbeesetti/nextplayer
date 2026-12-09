package dev.anilbeesetti.nextplayer.feature.player.ui

import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.zIndex
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberRepeatButtonState
import androidx.media3.ui.compose.state.rememberShuffleButtonState
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import dev.anilbeesetti.nextplayer.core.common.Utils
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.NextListItemIconButton
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistReorderHandle
import dev.anilbeesetti.nextplayer.core.ui.components.requestFocusUntilLanded
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.state.RemovedQueueItem
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaylistState
import dev.anilbeesetti.nextplayer.feature.player.utils.playlistQueueKey
import kotlin.math.abs
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import sh.calvin.reorderable.DragGestureDetector
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private val QueueRowHorizontalInset = 16.dp
private const val QueuePlacementDurationMillis = 260

@OptIn(UnstableApi::class)
@Composable
fun BoxScope.PlaylistView(
    modifier: Modifier = Modifier,
    show: Boolean,
    player: Player,
    renamedVideoTitles: Map<Uri, String>,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val context = LocalContext.current
    val hasTouchscreen = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    }
    val playlistState = rememberPlaylistState(player = player)
    val lazyListState = rememberLazyListState()
    val currentItemFocus = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current
    val reorderableLazyListState =
        rememberReorderableLazyListState(lazyListState = lazyListState) { from, to ->
            if (playlistState.previewMove(
                    from.index,
                    to.index,
                )
            ) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
        }

    val shuffled = playlistState.isShuffled
    var viewportOrder by remember(playlistState) { mutableStateOf(shuffled) }
    if (viewportOrder != shuffled) {
        SideEffect {
            viewportOrder = shuffled
            if (show) {
                // Keep the same viewport when the keys change order. Then ease to the active row.
                lazyListState.requestScrollToItem(
                    lazyListState.firstVisibleItemIndex,
                    lazyListState.firstVisibleItemScrollOffset,
                )
            }
        }
    }

    LaunchedEffect(
        show,
        playlistState,
    ) {
        if (!show) {
            playlistState.cancelMove()
            return@LaunchedEffect
        }
        val openingIndex = playlistState.currentQueueIndex
        if (openingIndex >= 0) lazyListState.scrollToItem(openingIndex)

        snapshotFlow { playlistState.isShuffled }.drop(1).collectLatest {
            // Measure the new arrangement before calculating any scroll distance.
            val placementStartedAt = withFrameNanos { it }
            withFrameNanos {}
            val scrollInterrupted = coroutineScope {
                val scroll = launch {
                    lazyListState.scrollPlayingRowToTop { playlistState.currentQueueIndex }
                }
                scroll.join()
                scroll.isCancelled
            }
            if (!scrollInterrupted &&
                (!hasTouchscreen || inputModeManager.inputMode == InputMode.Keyboard)
            ) {
                val placementDurationNanos = QueuePlacementDurationMillis * 1_000_000L
                while (withFrameNanos { it } - placementStartedAt < placementDurationNanos) {
                    // Wait for the row's visible position to settle before requesting focus.
                }
                currentItemFocus.requestFocusUntilLanded(attempts = 5)
            }
        }
    }

    val removedItem = playlistState.removedQueueItem
    LaunchedEffect(removedItem) {
        if (removedItem != null) {
            delay((removedItem.deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0))
            playlistState.expireQueueRemoval(removedItem)
        }
    }

    OverlayView(
        modifier = modifier,
        show = show,
        title = stringResource(R.string.now_playing),
        titleAction = { QueuePlaybackActions(player) },
    ) {
        if (playlistState.mediaItemCount == 0) {
            NextEmptyState(
                icon = NextIcons.Video,
                title = stringResource(R.string.no_videos_in_queue),
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val currentItemKey = playlistState.currentMediaItemKey
            val currentQueueIndex = playlistState.currentQueueIndex
            val queuePlacementSpec = remember {
                tween<IntOffset>(
                    QueuePlacementDurationMillis,
                    easing = FastOutSlowInEasing,
                )
            }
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
                        bottom = 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(
                        count = playlistState.mediaItemCount,
                        key = { index ->
                            playlistState.getMediaItemAt(index = index).playlistQueueKey
                        },
                    ) { index ->
                        val mediaItem = playlistState.getMediaItemAt(index = index)
                        val mediaKey = mediaItem.playlistQueueKey
                        val isCurrentItem = mediaKey == currentItemKey
                        ReorderableItem(
                            state = reorderableLazyListState,
                            key = mediaKey,
                            modifier = if (isCurrentItem) Modifier.zIndex(0.5f) else Modifier,
                            animateItemModifier = if (hasTouchscreen &&
                                !playlistState.isReordering
                            ) {
                                Modifier.animateItem(
                                    fadeInSpec = tween(140),
                                    fadeOutSpec = tween(120),
                                    placementSpec = queuePlacementSpec,
                                )
                            } else {
                                Modifier.animateItem(
                                    placementSpec = if (playlistState.isReordering) {
                                        spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        )
                                    } else {
                                        queuePlacementSpec
                                    },
                                )
                            },
                        ) { isDragging ->
                            val uri = mediaItem.localConfiguration?.uri
                            PlaylistItemView(
                                mediaItem = mediaItem,
                                modifier = if (isCurrentItem) {
                                    Modifier.focusRequester(
                                        currentItemFocus,
                                    )
                                } else {
                                    Modifier
                                },
                                thumbnailWidth = thumbnailWidth,
                                renamedTitle = renamedVideoTitles[uri],
                                isFirstItem = index == 0,
                                isLastItem = index == playlistState.mediaItemCount - 1,
                                isCurrentItem = isCurrentItem,
                                showRemoveButton = !hasTouchscreen && playlistState.canEditQueue &&
                                    playlistState.mediaItemCount > 1,
                                allowSwipe = hasTouchscreen && playlistState.canEditQueue &&
                                    index > currentQueueIndex &&
                                    !isDragging && !playlistState.isReordering,
                                onSwipeRemove = { playlistState.swipeRemoveItem(mediaKey) },
                                onDrop = playlistState::commitMove,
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
                        .navigationBarsPadding()
                        .padding(16.dp),
                )
            }
        }
    }
}

private suspend fun LazyListState.scrollPlayingRowToTop(currentIndex: () -> Int) {
    scroll {
        fun remainingDistance(): Int {
            val index = currentIndex()
            val info = layoutInfo
            if (index !in 0 until info.totalItemsCount) return 0
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) return 0
            val item = visible.firstOrNull { it.index == index }
            val distance = if (item == null) {
                val rowStride = visible.sumOf { it.size } / visible.size + info.mainAxisItemSpacing
                (index - firstVisibleItemIndex) * rowStride - firstVisibleItemScrollOffset
            } else {
                item.offset - info.viewportStartOffset
            }
            return when {
                distance > 0 && !canScrollForward -> 0
                distance < 0 && !canScrollBackward -> 0
                else -> distance
            }
        }

        // Recalculate as rows come into view because their heights can differ.
        repeat(2) {
            val distance = remainingDistance()
            if (distance == 0) return@scroll
            var previousProgress = 0f
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (abs(distance) >
                        layoutInfo.viewportSize.height
                    ) {
                        380
                    } else {
                        QueuePlacementDurationMillis
                    },
                    easing = FastOutSlowInEasing,
                ),
            ) { progress, _ ->
                val step = (progress - previousProgress) / (1f - previousProgress)
                if (step.isFinite()) scrollBy(remainingDistance() * step)
                previousProgress = progress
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
            onCheckedChange = { shuffle.onClick() },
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
            Icon(
                imageVector = NextIcons.Shuffle,
                contentDescription = stringResource(
                    if (shuffle.shuffleOn) R.string.shuffle_on else R.string.shuffle_off,
                ),
            )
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
            Icon(
                painter = painterResource(
                    if (repeatMode == Player.REPEAT_MODE_ONE) {
                        R.drawable.ic_loop_one
                    } else {
                        R.drawable.ic_loop_all
                    },
                ),
                contentDescription = stringResource(
                    when (repeatMode) {
                        Player.REPEAT_MODE_ONE -> R.string.loop_mode_one
                        Player.REPEAT_MODE_ALL -> R.string.loop_mode_all
                        else -> R.string.loop_mode_off
                    },
                ),
            )
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReorderableCollectionItemScope.PlaylistItemView(
    mediaItem: MediaItem,
    thumbnailWidth: Dp,
    renamedTitle: String?,
    isFirstItem: Boolean = false,
    isLastItem: Boolean = false,
    isCurrentItem: Boolean,
    showRemoveButton: Boolean,
    allowSwipe: Boolean,
    onSwipeRemove: () -> Boolean,
    onDrop: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hapticFeedback = LocalHapticFeedback.current
    QueueSwipeItem(
        enabled = allowSwipe,
        leadingInset = QueueRowHorizontalInset,
        removeLabel = stringResource(R.string.remove),
        onRemove = onSwipeRemove,
    ) { rowModifier, canPlay ->
        NextSegmentedListItem(
            modifier = rowModifier.then(modifier)
                .fillMaxWidth()
                .draggableHandle(
                    onDragStarted = {
                        hapticFeedback.performHapticFeedback(
                            HapticFeedbackType.GestureThresholdActivate,
                        )
                    },
                    onDragStopped = {
                        onDrop()
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd)
                    },
                    interactionSource = interactionSource,
                    dragGestureDetector = DragGestureDetector.LongPress,
                ),
            selected = isCurrentItem,
            contentPadding = PaddingValues(
                top = 8.dp,
                end = 8.dp,
                bottom = 8.dp,
            ),
            interactionSource = interactionSource,
            colors = ListItemDefaults.segmentedColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            shapes = ListItemDefaults.shapes(shape = MaterialTheme.shapes.small),
            isFirstItem = isFirstItem,
            isLastItem = isLastItem,
            onClick = { if (canPlay) onClick() },
            leadingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlaylistReorderHandle()
                    ThumbnailView(
                        mediaItem = mediaItem,
                        modifier = Modifier.width(thumbnailWidth),
                    )
                }
            },
            content = {
                Text(
                    text =
                        renamedTitle ?: mediaItem.mediaMetadata.title?.toString() ?: stringResource(
                            R.string.unknown,
                        ),
                    maxLines = 2,
                    style = MaterialTheme.typography.titleMedium.copy(
                        lineBreak = LineBreak.Heading,
                    ),
                    overflow = TextOverflow.Ellipsis,
                )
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

@Composable
private fun ThumbnailView(modifier: Modifier = Modifier, mediaItem: MediaItem) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .aspectRatio(ratio = 16f / 10f),
    ) {
        // Fallback icon
        Icon(
            imageVector = NextIcons.Video,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxSize(fraction = 0.5f),
        )

        // Thumbnail image
        AsyncImage(
            model = ImageRequest.Builder(context = context)
                .data(mediaItem.mediaId)
                .crossfade(enable = true)
                .build(),
            contentDescription = null,
            alignment = Alignment.Center,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Duration overlay
        mediaItem.mediaMetadata.durationMs?.let { durationMs ->
            if (durationMs > 0) {
                Text(
                    text = Utils.formatDurationMillis(millis = durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Normal,
                    ),
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(
                            vertical = 1.dp,
                            horizontal = 3.dp,
                        ),
                )
            }
        }
    }
}
