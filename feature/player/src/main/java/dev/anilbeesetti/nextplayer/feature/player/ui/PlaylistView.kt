package dev.anilbeesetti.nextplayer.feature.player.ui

import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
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
import kotlinx.coroutines.delay
import sh.calvin.reorderable.DragGestureDetector
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private val QueueRowHorizontalInset = 16.dp
private const val QueueShuffleSwapAlpha = 0.12f
private val QueueShuffleFade = tween<Float>(
    100,
    easing = CubicBezierEasing(
        0.42f,
        0f,
        0.58f,
        1f,
    ),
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
    val cornerMotion = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val rowColors = if (groupRows) {
        null
    } else {
        ListItemDefaults.segmentedColors(
            containerColor = colorScheme.surfaceContainerLowest,
            contentColor = colorScheme.onSurface,
            selectedContainerColor = colorScheme.surfaceContainerLowest,
            selectedContentColor = colorScheme.primary,
        )
    }
    val context = LocalContext.current
    val hasTouchscreen = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    }
    val playlistState = rememberPlaylistState(player = player)
    val liveRows = playlistState.rows
    // Keep the previous order through the fade-out without delaying Media3's playback update.
    var presentedRows by remember(playlistState) { mutableStateOf(liveRows) }
    val shuffleFade = remember(playlistState) { Animatable(1f) }
    val replacingRows = presentedRows.isShuffled != liveRows.isShuffled
    val rows = if (replacingRows) presentedRows else liveRows
    val shuffling = replacingRows || shuffleFade.isRunning
    SideEffect {
        if (!replacingRows) presentedRows = liveRows
    }
    LaunchedEffect(
        playlistState,
        liveRows.isShuffled,
    ) {
        if (presentedRows.isShuffled != liveRows.isShuffled) {
            if (presentedRows.count > 1 && liveRows.count > 1) {
                shuffleFade.animateTo(
                    QueueShuffleSwapAlpha,
                    QueueShuffleFade,
                )
            }
            val currentIndex = playlistState.currentQueueIndex
            if (currentIndex in 0 until playlistState.mediaItemCount) {
                lazyListState.requestScrollToItem(currentIndex)
            }
            presentedRows = playlistState.rows
            if (shuffleFade.value == QueueShuffleSwapAlpha) {
                // Let the lazy list lay out the new rows before spending any of the fade-in.
                withFrameNanos {}
            }
        }
        if (shuffleFade.value != 1f) {
            shuffleFade.animateTo(
                1f,
                QueueShuffleFade,
            )
        }
    }
    val reorderableLazyListState =
        rememberReorderableLazyListState(lazyListState = lazyListState) { from, to ->
            if (!replacingRows && playlistState.previewMove(
                    from.index,
                    to.index,
                )
            ) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
        }

    LaunchedEffect(playlistState) {
        val currentIndex = playlistState.currentQueueIndex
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

    Box(modifier) {
        if (rows.count == 0) {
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
                        count = rows.count,
                        key = rows::keyAt,
                    ) { index ->
                        val mediaItem = rows.mediaAt(index)
                        val rowKey = rows.keyAt(index)
                        val isCurrentItem = rowKey == currentItemKey
                        val canEdit = !replacingRows && playlistState.canEditQueue
                        ReorderableItem(
                            state = reorderableLazyListState,
                            key = rowKey,
                            animateItemModifier = Modifier
                                .then(if (shuffling) Modifier else Modifier.animateItem())
                                .graphicsLayer {
                                    alpha = if (isCurrentItem) 1f else shuffleFade.value
                                },
                        ) {
                            val uri = mediaItem.localConfiguration?.uri
                            PlaylistItemView(
                                mediaItem = mediaItem,
                                thumbnailWidth = thumbnailWidth,
                                renamedTitle = renamedVideoTitles[uri],
                                isFirstItem = groupRows && index == 0,
                                isLastItem = groupRows && index == rows.count - 1,
                                shape = if (groupRows) {
                                    MaterialTheme.shapes.small
                                } else {
                                    val radius by animateDpAsState(
                                        targetValue = if (isCurrentItem) 60.dp else 10.dp,
                                        animationSpec = cornerMotion,
                                        label = "queue row corner",
                                    )
                                    RoundedCornerShape(radius.coerceAtLeast(0.dp))
                                },
                                colors = rowColors,
                                isCurrentItem = isCurrentItem,
                                canReorder = canEdit && rows.count > 1,
                                onReorderDragChanged = onReorderDragChanged,
                                showRemoveButton = !hasTouchscreen && canEdit && rows.count > 1,
                                allowSwipe = hasTouchscreen && canEdit &&
                                    playlistState.isUpcomingItem(index),
                                onSwipeRemove = {
                                    playlistState.swipeRemoveItem(mediaItem.playlistQueueKey)
                                },
                                onDrop = playlistState::commitMove,
                                onClick = {
                                    if (!replacingRows) playlistState.seekToItem(index = index)
                                },
                                onDelete = { playlistState.removeItem(index = index) },
                            )
                        }
                    }
                }
                QueueRemovalUndo(
                    item = removedItem,
                    renamedVideoTitles = renamedVideoTitles,
                    canUndo =
                        !replacingRows && playlistState.canEditQueue && !playlistState.isReordering,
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

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReorderableCollectionItemScope.PlaylistItemView(
    mediaItem: MediaItem,
    thumbnailWidth: Dp,
    renamedTitle: String?,
    isFirstItem: Boolean = false,
    isLastItem: Boolean = false,
    shape: Shape,
    colors: ListItemColors?,
    isCurrentItem: Boolean,
    canReorder: Boolean,
    onReorderDragChanged: ((Boolean) -> Unit)?,
    showRemoveButton: Boolean,
    allowSwipe: Boolean,
    onSwipeRemove: () -> Boolean,
    onDrop: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hapticFeedback = LocalHapticFeedback.current
    val dragFromHandle = onReorderDragChanged != null
    val dragModifier = Modifier.draggableHandle(
        enabled = canReorder,
        onDragStarted = {
            onReorderDragChanged?.invoke(true)
            hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        },
        onDragStopped = {
            onDrop()
            onReorderDragChanged?.invoke(false)
            hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd)
        },
        interactionSource = interactionSource,
        dragGestureDetector = if (dragFromHandle) {
            DragGestureDetector.Press
        } else {
            DragGestureDetector.LongPress
        },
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
            contentPadding = PaddingValues(
                top = 8.dp,
                end = 8.dp,
                bottom = 8.dp,
            ),
            interactionSource = interactionSource,
            isFirstItem = isFirstItem,
            isLastItem = isLastItem,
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
