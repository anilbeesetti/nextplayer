package dev.anilbeesetti.nextplayer.feature.player.ui

import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import dev.anilbeesetti.nextplayer.core.common.Utils
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.NextListItemIconButton
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistReorderHandle
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.state.QueueRemovalUndoDurationMillis
import dev.anilbeesetti.nextplayer.feature.player.state.RemovedQueueItem
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaylistState
import dev.anilbeesetti.nextplayer.feature.player.utils.playlistQueueKey
import kotlinx.coroutines.delay
import sh.calvin.reorderable.DragGestureDetector
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(UnstableApi::class)
@Composable
fun BoxScope.PlaylistView(
    modifier: Modifier = Modifier,
    show: Boolean,
    player: Player,
    renamedVideoTitles: Map<Uri, String>,
    onDismiss: () -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val context = LocalContext.current
    val hasTouchscreen = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    }
    val playlistState = rememberPlaylistState(player = player)
    val lazyListState = rememberLazyListState()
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

    // Auto-scroll to current item when playlist opens
    LaunchedEffect(key1 = show) {
        if (!show) {
            playlistState.cancelMove()
            return@LaunchedEffect
        }
        val currentIndex = playlistState.currentMediaItemIndex
        if (currentIndex in 0 until playlistState.mediaItemCount) {
            lazyListState.scrollToItem(index = currentIndex)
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
        onDismiss = onDismiss,
    ) {
        if (playlistState.mediaItemCount == 0) {
            NextEmptyState(
                icon = NextIcons.Video,
                title = stringResource(R.string.no_videos_in_queue),
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val currentItemKey = playlistState.currentMediaItemKey
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val thumbnailWidth = min(
                    100.dp,
                    maxWidth * 0.25f,
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = lazyListState,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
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
                        ReorderableItem(
                            state = reorderableLazyListState,
                            key = mediaKey,
                            animateItemModifier = if (hasTouchscreen &&
                                !playlistState.isReordering
                            ) {
                                Modifier.animateItem(
                                    fadeInSpec = tween(140),
                                    fadeOutSpec = tween(120),
                                    placementSpec = tween(180),
                                )
                            } else {
                                Modifier.animateItem(
                                    placementSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            },
                        ) { isDragging ->
                            val isCurrentItem = mediaItem.playlistQueueKey == currentItemKey
                            val uri = mediaItem.localConfiguration?.uri
                            PlaylistItemView(
                                mediaItem = mediaItem,
                                thumbnailWidth = thumbnailWidth,
                                renamedTitle = renamedVideoTitles[uri],
                                isFirstItem = index == 0,
                                isLastItem = index == playlistState.mediaItemCount - 1,
                                isCurrentItem = isCurrentItem,
                                showRemoveButton = !hasTouchscreen && playlistState.canEditQueue &&
                                    playlistState.mediaItemCount > 1,
                                allowSwipe = hasTouchscreen && playlistState.canEditQueue &&
                                    index > playlistState.currentMediaItemIndex &&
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
                    onClose = playlistState::expireQueueRemoval,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp),
                )
            }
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
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hapticFeedback = LocalHapticFeedback.current
    QueueSwipeItem(
        enabled = allowSwipe,
        removeLabel = stringResource(R.string.remove),
        onRemove = onSwipeRemove,
    ) { rowModifier, canPlay ->
        NextSegmentedListItem(
            modifier = rowModifier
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
    onClose: (RemovedQueueItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = item,
        contentKey = { it != null },
        modifier = modifier,
        transitionSpec = {
            (
                (fadeIn() + slideInVertically { it }) togetherWith
                    (fadeOut() + slideOutVertically { -it })
                ).using(null)
        },
        label = "Queue removal",
    ) { removal ->
        if (removal != null) {
            val remaining = remember(removal) {
                (removal.deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)
            }
            val progress = remember(removal) {
                Animatable(
                    (remaining.toFloat() / QueueRemovalUndoDurationMillis).coerceIn(
                        0f,
                        1f,
                    ),
                )
            }
            LaunchedEffect(removal) {
                progress.animateTo(
                    0f,
                    tween(
                        remaining.toInt(),
                        easing = LinearEasing,
                    ),
                )
            }

            val visible = removal === item
            val mediaItem = removal.mediaItem
            val name = renamedVideoTitles[mediaItem.localConfiguration?.uri]
                ?: mediaItem.mediaMetadata.title?.toString()
                ?: stringResource(R.string.unknown)
            val colors = MaterialTheme.colorScheme
            val fill = colors.primary.copy(alpha = 0.22f)
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            Surface(
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = 64.dp)
                    .testTag("queue_removal_undo").semantics {
                        if (visible) liveRegion = LiveRegionMode.Polite else hideFromAccessibility()
                    },
                shape = CircleShape,
                color = colors.surfaceContainerHigh,
                shadowElevation = 4.dp,
            ) {
                Box(propagateMinConstraints = true) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.removed_from_playback_queue,
                                name,
                            ),
                            modifier = Modifier.weight(1f).padding(start = 10.dp),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Button(
                            onClick = { if (visible && canUndo) onUndo() },
                            enabled = visible && canUndo,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.surfaceContainerLow,
                                contentColor = colors.primary,
                            ),
                            modifier = Modifier.height(40.dp).tvFocusRing(CircleShape),
                        ) {
                            Text(
                                stringResource(R.string.undo),
                                maxLines = 1,
                            )
                        }
                        FilledIconButton(
                            onClick = { onClose(removal) },
                            enabled = visible,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = colors.surfaceContainerLow,
                                contentColor = colors.onSurface,
                            ),
                            modifier = Modifier.size(40.dp).tvFocusRing(CircleShape),
                        ) {
                            Icon(
                                NextIcons.Close,
                                stringResource(R.string.dismiss_queue_undo),
                            )
                        }
                    }
                    Canvas(Modifier.matchParentSize()) {
                        val width = size.width * progress.value
                        drawRoundRect(
                            color = fill,
                            topLeft = Offset(
                                if (rtl) size.width - width else 0f,
                                0f,
                            ),
                            size = Size(
                                width,
                                size.height,
                            ),
                            cornerRadius = CornerRadius(12.dp.toPx()),
                        )
                    }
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
