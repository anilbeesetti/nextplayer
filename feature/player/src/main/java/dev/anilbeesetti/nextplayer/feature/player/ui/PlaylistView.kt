package dev.anilbeesetti.nextplayer.feature.player.ui

import android.net.Uri
import androidx.annotation.OptIn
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistReorderHandle
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaylistState
import dev.anilbeesetti.nextplayer.feature.player.utils.playlistQueueKey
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
                        ReorderableItem(
                            state = reorderableLazyListState,
                            key = mediaItem.playlistQueueKey,
                        ) {
                            val isCurrentItem = mediaItem.playlistQueueKey == currentItemKey
                            val uri = mediaItem.localConfiguration?.uri
                            PlaylistItemView(
                                mediaItem = mediaItem,
                                thumbnailWidth = thumbnailWidth,
                                renamedTitle = renamedVideoTitles[uri],
                                isFirstItem = index == 0,
                                isLastItem = index == playlistState.mediaItemCount - 1,
                                isCurrentItem = isCurrentItem,
                                canDelete = playlistState.mediaItemCount > 1,
                                onDrop = playlistState::commitMove,
                                onClick = { playlistState.seekToItem(index = index) },
                                onDelete = { playlistState.removeItem(index = index) },
                            )
                        }
                    }
                }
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
    canDelete: Boolean,
    onDrop: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hapticFeedback = LocalHapticFeedback.current
    NextSegmentedListItem(
        modifier = Modifier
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
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        shapes = ListItemDefaults.shapes(shape = MaterialTheme.shapes.small),
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        onClick = onClick,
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
                text = renamedTitle ?: mediaItem.mediaMetadata.title?.toString() ?: stringResource(
                    R.string.unknown,
                ),
                maxLines = 2,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    lineBreak = LineBreak.Heading,
                ),
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = if (canDelete) {
            {
                FilledTonalIconButton(
                    onClick = onDelete,
                    modifier = Modifier.tvFocusRing(),
                ) {
                    Icon(
                        imageVector = NextIcons.Close,
                        contentDescription = stringResource(R.string.remove),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            null
        },
    )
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
