package dev.anilbeesetti.nextplayer.feature.player

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.model.MiniPlayerProgressStyle
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SeekbarStyle
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.EXTRA_WATCH_VIDEO
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackPresentation
import dev.anilbeesetti.nextplayer.feature.player.service.PlayerService
import dev.anilbeesetti.nextplayer.feature.player.service.playbackCommand
import dev.anilbeesetti.nextplayer.feature.player.service.setAudioOutput
import dev.anilbeesetti.nextplayer.feature.player.service.stopPlayerSession
import dev.anilbeesetti.nextplayer.feature.player.state.PlaybackSnapshot
import dev.anilbeesetti.nextplayer.feature.player.state.rememberMediaController
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaybackSnapshot
import dev.anilbeesetti.nextplayer.feature.player.ui.PlaybackDismissUndoBar
import dev.anilbeesetti.nextplayer.feature.player.ui.PlaybackSwipeToDismiss
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlaybackOverlay(
    compactBottom: Dp,
    compactStart: Dp,
    hidden: Boolean,
    expansionRequest: Long,
    focusRequester: FocusRequester,
    onCompactHeightChanged: (Dp) -> Unit,
    onVisibilityChanged: (Boolean) -> Unit,
    onExpandedChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    compactModifier: Modifier = Modifier,
    playerPreferences: PlayerPreferences = PlayerPreferences(),
    miniPlayerProgressStyle: MiniPlayerProgressStyle = MiniPlayerProgressStyle.DEFAULT,
    nowPlayingSeekbarStyle: SeekbarStyle = SeekbarStyle.WAVY,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var lastIntentExpansion by rememberSaveable { mutableStateOf(0L) }
    // Queue position is UI state and survives the controller reconnecting on foreground.
    val queueSheet = rememberPlaybackQueueSheet()
    var extras by remember { mutableStateOf(Bundle.EMPTY) }
    val available by PlayerService.playbackOverlayAvailable.collectAsStateWithLifecycle()
    val controller = if (available) {
        rememberMediaController(
            ownsVideoSurface = false,
            keepConnectedInBackground = true,
            canConnect = { PlayerService.playbackOverlayAvailable.value },
            onExtrasChanged = { extras = it },
        )
    } else {
        null
    }
    LaunchedEffect(controller) { extras = controller?.sessionExtras ?: Bundle.EMPTY }
    val intentExpansionPending = expansionRequest > lastIntentExpansion
    if (controller == null) {
        LaunchedEffect(available) {
            if (!available) expanded = false
            onVisibilityChanged(false)
            onExpandedChanged(false)
            onCompactHeightChanged(0.dp)
        }
        return
    }
    val currentSnapshot = rememberPlaybackSnapshot(controller)
    var lastSnapshot by remember(controller) { mutableStateOf(currentSnapshot) }
    LaunchedEffect(currentSnapshot) {
        if (currentSnapshot.visible && currentSnapshot.item?.localConfiguration != null) {
            lastSnapshot = currentSnapshot
        }
    }
    val presentation = PlaybackPresentation.from(extras)
    val showExpanded = expanded || intentExpansionPending
    val snapshot = currentSnapshot.retainedFor(
        presentation,
        lastSnapshot,
    )
    val likeViewModel = koinViewModel<NowPlayingLikeViewModel>()
    val libraryLikes by likeViewModel.libraryLikes.collectAsStateWithLifecycle()
    val playableUri = snapshot.item?.localConfiguration?.uri?.toString()
    val like = playableUri?.let { uri ->
        val likes = libraryLikes ?: return@let null
        likes[uri]?.let { liked ->
            NowPlayingLike(
                uri = uri,
                liked = liked,
            )
        } ?: key(uri) {
            // A picker URI may resolve to a library video under a different URI.
            val likeFlow = remember(
                likeViewModel,
                uri,
            ) { likeViewModel.observeLike(uri) }
            val resolvedLike by likeFlow.collectAsStateWithLifecycle(initialValue = null)
            resolvedLike
        }
    }
    LaunchedEffect(expansionRequest) {
        if (expansionRequest > lastIntentExpansion) {
            expanded = true
            lastIntentExpansion = expansionRequest
        }
    }
    LaunchedEffect(snapshot.visible) { if (!snapshot.visible) expanded = false }
    var undoDeadline by rememberSaveable { mutableLongStateOf(0L) }
    var showUndo by rememberSaveable { mutableStateOf(false) }
    var contentHeight by remember { mutableStateOf(0.dp) }
    val undoVisible = showUndo && !snapshot.visible
    val undoHeight = compactPlaybackHeight(LocalDensity.current.fontScale)
    LaunchedEffect(undoDeadline) {
        if (undoDeadline > 0) {
            delay((undoDeadline - SystemClock.elapsedRealtime()).coerceAtLeast(0))
            showUndo = false
        }
    }
    LaunchedEffect(snapshot.visible) { if (snapshot.visible) showUndo = false }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(
        snapshot.visible,
        hidden,
        showExpanded,
        undoVisible,
    ) {
        val expandedVisible = snapshot.visible && !hidden && showExpanded
        if (expandedVisible && !context.isTelevision) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
        onVisibilityChanged(!hidden && (undoVisible || (snapshot.visible && !showExpanded)))
        onExpandedChanged(expandedVisible)
    }
    LaunchedEffect(
        contentHeight,
        undoVisible,
        hidden,
        undoHeight,
    ) {
        onCompactHeightChanged(
            if (hidden) {
                0.dp
            } else if (undoVisible) {
                undoHeight + 8.dp
            } else {
                contentHeight
            },
        )
    }
    val scope = rememberCoroutineScope()
    fun dismiss() {
        expanded = false
        scope.launch {
            val result = controller.playbackCommand(CustomCommands.DISMISS_PLAYBACK).await()
            if (result.resultCode == androidx.media3.session.SessionResult.RESULT_SUCCESS) {
                undoDeadline = result.extras.getLong(CustomCommands.DISMISSAL_DEADLINE_KEY)
                showUndo = undoDeadline > SystemClock.elapsedRealtime()
            }
        }
    }
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalControlsArtworkAspectRatio provides
                controlsArtworkAspectRatio(playerPreferences.controlsArtworkStyle),
            LocalQueueArtworkAspectRatio provides
                artworkAspectRatio(playerPreferences.queueArtworkStyle),
        ) {
            PlaybackOverlayContent(
                player = controller,
                queueSheet = queueSheet,
                snapshot = snapshot,
                presentation = presentation,
                expanded = showExpanded,
                onExpandedChanged = { expanded = it },
                compactBottom = compactBottom,
                compactStart = compactStart,
                hidden = hidden,
                focusRequester = focusRequester,
                onCompactHeightChanged = { contentHeight = it },
                onDismissPlayback = ::dismiss,
                onCommand = { controller.playbackCommand(it) },
                onStop = controller::stopPlayerSession,
                liked = like?.liked,
                onLikedChange = { liked ->
                    like?.let {
                        likeViewModel.setLiked(
                            it,
                            liked,
                        )
                    }
                },
                compactModifier = compactModifier,
                miniPlayerProgressStyle = miniPlayerProgressStyle,
                nowPlayingSeekbarStyle = nowPlayingSeekbarStyle,
                audioOutput = extras.getInt(
                    CustomCommands.AUDIO_OUTPUT_KEY,
                    CustomCommands.SYSTEM_AUDIO_OUTPUT,
                ),
                onAudioOutput = { controller.setAudioOutput(it) },
                onWatchVideo = {
                    if (!PlayerActivity.expandPictureInPicture()) {
                        context.startActivity(
                            Intent(
                                context,
                                PlayerActivity::class.java,
                            )
                                .putExtra(
                                    EXTRA_WATCH_VIDEO,
                                    true,
                                ),
                        )
                    }
                },
            )
        }
        val direction = LocalLayoutDirection.current
        val cutout = WindowInsets.displayCutout.asPaddingValues()
        AnimatedVisibility(
            visible = undoVisible && !hidden,
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(
                    start = maxOf(
                        compactStart,
                        cutout.calculateStartPadding(direction),
                    ) + 16.dp,
                    end = cutout.calculateEndPadding(direction) + 16.dp,
                    bottom = compactBottom + 8.dp,
                ),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            PlaybackDismissUndoBar(
                deadline = undoDeadline,
                onUndo = {
                    if (showUndo && !snapshot.visible) {
                        showUndo = false
                        controller.playbackCommand(CustomCommands.UNDO_DISMISSAL)
                    }
                },
                onClose = { showUndo = false },
                enabled = undoVisible && !hidden,
                modifier = Modifier.heightIn(min = undoHeight).focusRequester(focusRequester)
                    .then(compactModifier).focusGroup(),
            )
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackOverlayContent(
    player: Player,
    snapshot: PlaybackSnapshot,
    presentation: PlaybackPresentation,
    expanded: Boolean,
    onExpandedChanged: (Boolean) -> Unit,
    compactBottom: Dp,
    compactStart: Dp,
    hidden: Boolean,
    focusRequester: FocusRequester,
    onCompactHeightChanged: (Dp) -> Unit,
    onDismissPlayback: () -> Unit,
    onCommand: (CustomCommands) -> Unit,
    onStop: () -> Unit,
    onWatchVideo: () -> Unit,
    compactModifier: Modifier = Modifier,
    audioOutput: Int = CustomCommands.SYSTEM_AUDIO_OUTPUT,
    onAudioOutput: (Int) -> Unit = {},
    queueSheet: PlaybackQueueSheet = rememberPlaybackQueueSheet(),
    liked: Boolean? = null,
    onLikedChange: (Boolean) -> Unit = {},
    miniPlayerProgressStyle: MiniPlayerProgressStyle = MiniPlayerProgressStyle.DEFAULT,
    nowPlayingSeekbarStyle: SeekbarStyle = SeekbarStyle.WAVY,
) {
    val density = LocalDensity.current
    val compactHeight = compactPlaybackHeight(density.fontScale)
    LaunchedEffect(
        compactHeight,
        hidden,
        snapshot.visible,
    ) {
        onCompactHeightChanged(if (snapshot.visible && !hidden) compactHeight + 8.dp else 0.dp)
    }
    var output by rememberSaveable { mutableStateOf(false) }
    var trackSelection by rememberSaveable { mutableStateOf<Int?>(null) }
    queueSheet.settleSpec =
        MaterialTheme.motionScheme.defaultSpatialSpec<Float>() as SpringSpec<Float>
    queueSheet.flingThreshold = with(density) { 400.dp.toPx() }
    if (!snapshot.visible || hidden) return
    val controlsEnabled = presentation.connection != PlaybackConnection.CONNECTING &&
        presentation.connection != PlaybackConnection.LOST
    val title = playbackTitle(snapshot)
    val secondary = playbackSecondaryText(
        snapshot,
        presentation.connection,
        presentation.deviceName,
    )
    val artworkPainter = rememberPlaybackArtworkPainter(snapshot)
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var compactArtwork by remember { mutableStateOf(Rect.Zero) }
    var expandedArtwork by remember { mutableStateOf(Rect.Zero) }
    var expandedHeader by remember { mutableStateOf(Rect.Zero) }
    var landscapeCollapseBounds by remember { mutableStateOf(Rect.Zero) }
    var compactMetadata by remember { mutableStateOf(Rect.Zero) }
    var expandedMetadata by remember { mutableStateOf(Rect.Zero) }
    BoxWithConstraints(
        Modifier.fillMaxSize().onGloballyPositioned {
            rootOrigin = it.positionInRoot()
        },
    ) {
        val landscape = maxWidth > maxHeight
        val travel = with(density) {
            (maxHeight - compactBottom - compactHeight - 8.dp).toPx()
        }.coerceAtLeast(1f)
        var dragging by remember { mutableStateOf(false) }
        val expansion = remember {
            Animatable(
                if (expanded) 1f else 0f,
                visibilityThreshold = EXPANSION_THRESHOLD,
            )
        }
        val themeSpring =
            MaterialTheme.motionScheme.defaultSpatialSpec<Float>() as SpringSpec<Float>
        val expansionSpring = remember(themeSpring) {
            spring(
                themeSpring.dampingRatio,
                themeSpring.stiffness,
                EXPANSION_THRESHOLD,
            )
        }
        val motion = remember { ExpansionMotion(expansion) }
        val gestureScope = rememberCoroutineScope()
        fun withPlayerFullyOpen(action: () -> Unit) {
            if (expansion.value == 1f && !expansion.isRunning) {
                action()
            } else {
                gestureScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    // Finish either side of the spring before the queue takes over the artwork.
                    expansion.snapTo(1f)
                    motion.carryVelocity(0f)
                    action()
                }
            }
        }
        LaunchedEffect(expanded) {
            motion.settle(
                expanded,
                expansionSpring,
            )
        }
        val isCollapsed by remember { derivedStateOf { expansion.value == 0f } }
        val isFullyOpen by remember { derivedStateOf { expansion.value == 1f } }
        val currentlyExpanded by rememberUpdatedState(expanded)
        var backGestureActive by remember { mutableStateOf(false) }
        val interactive by remember {
            derivedStateOf { expansion.value >= .99f && !backGestureActive }
        }
        // Register above the current screen's back handler when Now Playing opens.
        if (expanded) {
            PredictiveBackHandler { events ->
                val dismissPanel: (() -> Unit)? = when {
                    queueSheet.engaged -> queueSheet::stepBack
                    trackSelection != null -> ({ trackSelection = null })
                    output -> ({ output = false })
                    else -> null
                }
                if (dismissPanel != null) {
                    events.collect {}
                    dismissPanel()
                    return@PredictiveBackHandler
                }

                backGestureActive = true
                try {
                    expansion.stop()
                    motion.carryVelocity(0f)
                    val start = expansion.value.coerceIn(
                        0f,
                        1f,
                    )
                    events.collect { event ->
                        expansion.snapTo(
                            start * (
                                1f - event.progress.coerceIn(
                                    0f,
                                    1f,
                                )
                                ),
                        )
                    }
                    onExpandedChanged(false)
                } catch (cancelled: CancellationException) {
                    if (currentlyExpanded) {
                        gestureScope.launch(start = CoroutineStart.UNDISPATCHED) {
                            motion.settle(
                                true,
                                expansionSpring,
                            )
                        }
                    }
                    throw cancelled
                } finally {
                    backGestureActive = false
                }
            }
        }
        val queueEnabled by rememberUpdatedState(controlsEnabled)
        val isTv = LocalContext.current.isTelevision
        var restoreCompactFocus by remember { mutableStateOf(false) }
        LaunchedEffect(
            isCollapsed,
            interactive,
        ) {
            if (isTv && interactive) restoreCompactFocus = true
            if (isCollapsed && restoreCompactFocus) {
                restoreCompactFocus = false
                focusRequester.requestFocus()
            }
        }
        LaunchedEffect(controlsEnabled) {
            if (!controlsEnabled) queueSheet.snapTo(QueueStage.PLAYER)
        }
        // Pulling the open player up raises its queue; the gesture keeps that target.
        var queueGesture by remember { mutableStateOf<Boolean?>(null) }
        // Collapsing flies the artwork straight from where the queue left it; the queue resets
        // only once the player has closed.
        LaunchedEffect(isCollapsed) { if (isCollapsed) queueSheet.snapTo(QueueStage.PLAYER) }
        // Landscape opens the queue in one stage; turning the phone starts from the player.
        LaunchedEffect(landscape) {
            if (queueSheet.halfStage != !landscape) {
                queueSheet.halfStage = !landscape
                queueSheet.snapTo(QueueStage.PLAYER)
            }
        }
        val dragState = rememberDraggableState { delta ->
            if (backGestureActive) return@rememberDraggableState
            val toQueue = queueGesture ?: (
                queueEnabled && currentlyExpanded && expansion.value >= .99f &&
                    (queueSheet.engaged || delta < 0f)
                ).also { queueGesture = it }
            if (toQueue) {
                withPlayerFullyOpen { queueSheet.dragBy(delta) }
                return@rememberDraggableState
            }
            gestureScope.launch(start = CoroutineStart.UNDISPATCHED) {
                expansion.snapTo(
                    (expansion.value - delta / travel).coerceIn(
                        0f,
                        1f,
                    ),
                )
            }
        }
        val dragStarted: suspend kotlinx.coroutines.CoroutineScope.(
            androidx.compose.ui.geometry.Offset,
        ) -> Unit = {
            if (!backGestureActive) {
                expansion.stop()
                queueGesture = null
                dragging = true
            }
        }
        val dragStopped: suspend kotlinx.coroutines.CoroutineScope.(
            Float,
        ) -> Unit = stop@{ velocity ->
            if (!dragging || backGestureActive) {
                dragging = false
                queueGesture = null
                return@stop
            }
            if (queueGesture == true) {
                queueGesture = null
                dragging = false
                queueSheet.settle(velocity)
                return@stop
            }
            queueGesture = null
            val threshold = minOf(
                travel * .25f,
                with(density) { 32.dp.toPx() },
            )
            val target = when {
                abs(velocity) > 500f -> velocity < 0
                expanded -> (1f - expansion.value) * travel < threshold
                else -> expansion.value * travel > threshold
            }
            dragging = false
            motion.carryVelocity(-velocity / travel)
            if (target == expanded) {
                motion.settle(
                    target,
                    expansionSpring,
                )
            } else {
                onExpandedChanged(target)
            }
        }
        val verticalDrag = Modifier.draggable(
            dragState,
            Orientation.Vertical,
            enabled = expanded,
            onDragStarted = dragStarted,
            onDragStopped = dragStopped,
        )
        val direction = LocalLayoutDirection.current
        val cutout = WindowInsets.displayCutout.asPaddingValues()
        val rtl = direction == androidx.compose.ui.unit.LayoutDirection.Rtl
        val compactStartInset = maxOf(
            compactStart,
            cutout.calculateStartPadding(direction),
        ) + 16.dp
        val compactEndInset = cutout.calculateEndPadding(direction) + 16.dp
        val leftInset = if (rtl) compactEndInset else compactStartInset
        val rightInset = if (rtl) compactStartInset else compactEndInset
        val fullWidth = maxWidth
        val fullHeight = maxHeight
        val sheetBounds: () -> Rect = {
            val progress = expansion.value
            val collapse = (1f - progress).coerceIn(
                0f,
                1f,
            )
            val top = travel * (1f - progress)
            val growth = progress.coerceAtLeast(0f)
            with(density) {
                Rect(
                    (leftInset * collapse).toPx(),
                    top,
                    (fullWidth - rightInset * collapse).toPx(),
                    top + (compactHeight + (fullHeight - compactHeight) * growth).toPx(),
                )
            }
        }
        // At the collapsed endpoint, only the mini player draws.
        val expandedClipBounds: () -> Rect = {
            if (expansion.value == 0f) Rect.Zero else sheetBounds()
        }
        val transitioning = !isCollapsed && !isFullyOpen
        // The expanded rects move every frame while the queue moves; only their presence recomposes.
        val artworkMeasured by remember {
            derivedStateOf { compactArtwork.width > 0 && expandedArtwork.width > 0 }
        }
        val metadataMeasured by remember {
            derivedStateOf { compactMetadata.width > 0 && expandedMetadata.width > 0 }
        }
        val morphArtwork = transitioning && artworkMeasured
        val morphMetadata = transitioning && metadataMeasured
        val landscapeCollapseMeasured by remember {
            derivedStateOf { landscapeCollapseBounds.width > 0f }
        }
        val liftLandscapeCollapse = landscape && morphArtwork && landscapeCollapseMeasured
        val showTransitionProgress by remember {
            derivedStateOf {
                expansion.value != 0f && miniPlayerProgressAlpha(expansion.value) > 0f
            }
        }
        val playbackProgress by rememberUpdatedState(snapshot.progress)
        val progressColor = MaterialTheme.colorScheme.primary
        val progressTrackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f)
        val artworkBounds: () -> Rect = {
            morphBounds(
                compactArtwork,
                expandedArtwork,
                expansion.value,
                travel,
            )
        }
        val metadataBounds: () -> Rect = {
            routedMetadataBounds(
                compactArtwork,
                expandedArtwork,
                compactMetadata,
                expandedMetadata,
                artworkBounds(),
                expansion.value,
                travel,
            )
        }
        // The header rides on the sheet's top edge and fades in over the last stretch of the way.
        val headerShift: () -> Float = {
            val collapse = 1f - expansion.value.coerceIn(
                0f,
                1f,
            )
            sheetBounds().top - expandedHeader.top * collapse
        }
        val scrim = MaterialTheme.colorScheme.scrim
        Spacer(
            Modifier.fillMaxSize().drawBehind {
                if (expansion.value > 0f) {
                    drawRect(
                        scrim,
                        alpha = expansion.value.coerceAtMost(1f) * EXPANSION_SCRIM_ALPHA,
                    )
                }
            },
        )
        val sheetColor = MaterialTheme.colorScheme.primaryContainer
        // The collapsed card already supplies the surface and shadow at this endpoint.
        if (!isCollapsed) {
            Box(
                Modifier
                    .layout { measurable, constraints ->
                        val bounds = sheetBounds()
                        val placeable = measurable.measure(
                            Constraints.fixed(
                                bounds.width.roundToInt().coerceAtLeast(0),
                                bounds.height.roundToInt().coerceAtLeast(0),
                            ),
                        )
                        layout(
                            constraints.maxWidth,
                            constraints.maxHeight,
                        ) {
                            placeable.place(
                                bounds.left.roundToInt(),
                                bounds.top.roundToInt(),
                            )
                        }
                    }
                    .playbackCardLayer(
                        shape = {
                            RoundedCornerShape(
                                CompactPlaybackContainerCorner * (1f - expansion.value).coerceIn(
                                    0f,
                                    1f,
                                ),
                            )
                        },
                        expansion = { expansion.value },
                    )
                    .background(sheetColor)
                    .testTag("playback_sheet")
                    .draggable(
                        dragState,
                        Orientation.Vertical,
                        enabled = !expanded,
                        onDragStarted = dragStarted,
                        onDragStopped = dragStopped,
                    )
                    .pointerInput(Unit) { detectTapGestures {} },
            ) {
                if (showTransitionProgress && miniPlayerProgressStyle in cardProgressStyles) {
                    Spacer(
                        Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = miniPlayerProgressAlpha(expansion.value) }
                            .miniPlayerCardProgress(
                                style = miniPlayerProgressStyle,
                                color = progressColor,
                                trackColor = progressTrackColor,
                                progress = { playbackProgress },
                            ),
                    )
                }
            }
        }
        // The mini player owns an expanding drag; removing it mid-gesture would drop the release.
        if (!isFullyOpen || dragging) {
            val compactIdentity = player.playbackQueueIdentity()
            key(
                player,
                compactIdentity,
            ) {
                PlaybackSwipeToDismiss(
                    onDismiss = {
                        if (player.playbackQueueIdentity() == compactIdentity) onDismissPlayback()
                    },
                    enabled = isCollapsed,
                    bothDirections = true,
                    modifier = Modifier
                        // Once closing, the mini player sits above the fading expanded layer,
                        // which otherwise swallows taps until the spring settles.
                        .zIndex(if (expanded) 0f else 1f)
                        .offset {
                            IntOffset(
                                0,
                                (travel * (1f - expansion.value.coerceAtMost(0f))).roundToInt(),
                            )
                        }
                        .padding(
                            start = compactStartInset,
                            end = compactEndInset,
                        )
                        .testTag("compact_swipe"),
                ) {
                    MiniPlayer(
                        player = player,
                        // A tap while the player is still settling closed reopens it.
                        onOpenPlayer = { if (!expanded) onExpandedChanged(true) },
                        onStop = onDismissPlayback,
                        deviceName = presentation.deviceName,
                        controlsEnabled = controlsEnabled,
                        snapshot = snapshot,
                        artworkPainter = artworkPainter,
                        showContainer = isCollapsed,
                        progressStyle = if (isCollapsed ||
                            (
                                miniPlayerProgressStyle == MiniPlayerProgressStyle.RING &&
                                    !morphArtwork
                                )
                        ) {
                            miniPlayerProgressStyle
                        } else {
                            MiniPlayerProgressStyle.OFF
                        },
                        artworkModifier = Modifier.onGloballyPositioned {
                            if (expansion.value >= 0f) {
                                compactArtwork = it.boundsInRoot().translate(-rootOrigin)
                            }
                        }.graphicsLayer { alpha = if (morphArtwork) 0f else 1f },
                        metadataModifier = Modifier.onGloballyPositioned {
                            if (expansion.value >= 0f) {
                                compactMetadata = it.boundsInRoot().translate(-rootOrigin)
                            }
                        }.graphicsLayer { alpha = if (morphMetadata) 0f else 1f },
                        secondaryText = secondary,
                        connecting = presentation.connection == PlaybackConnection.CONNECTING,
                        modifier = Modifier
                            .draggable(
                                dragState,
                                Orientation.Vertical,
                                enabled = !expanded,
                                onDragStarted = dragStarted,
                                onDragStopped = dragStopped,
                            )
                            .focusRequester(focusRequester).then(compactModifier)
                            .semantics { if (!isCollapsed) hideFromAccessibility() }
                            .focusProperties { canFocus = isCollapsed }
                            .graphicsLayer {
                                alpha = (1f - expansion.value * 3f).coerceIn(
                                    0f,
                                    1f,
                                )
                            },
                    )
                }
            }
        }
        if (!isCollapsed || expanded || dragging) {
            ExpandedPlaybackControls(
                player,
                snapshot,
                title,
                secondary,
                controlsEnabled,
                landscape = landscape,
                connection = presentation.connection,
                deviceName = presentation.deviceName,
                onCollapse = { onExpandedChanged(false) },
                onQueue = {
                    if (currentlyExpanded && !backGestureActive) {
                        withPlayerFullyOpen { queueSheet.animateTo(QueueStage.QUEUE) }
                    }
                },
                onOutput = { output = true },
                onSelectTrack = { trackSelection = it },
                onStop = onStop,
                liked = liked,
                onLikedChange = onLikedChange,
                onWatchVideo = onWatchVideo,
                onCommand = onCommand,
                dragModifier = verticalDrag,
                queueSheet = queueSheet,
                audioOutput = audioOutput,
                seekbarStyle = nowPlayingSeekbarStyle,
                interactive = interactive,
                transitionProgress = { expansion.value },
                controlsTranslationY = {
                    if (morphMetadata) {
                        (compactMetadata.bottom - expandedMetadata.bottom) * (1f - expansion.value)
                    } else {
                        0f
                    }
                },
                artworkModifier = Modifier.onGloballyPositioned {
                    expandedArtwork = it.boundsInRoot().translate(-rootOrigin)
                }.graphicsLayer { alpha = if (morphArtwork) 0f else 1f },
                headerModifier = Modifier.onGloballyPositioned {
                    expandedHeader = it.boundsInRoot().translate(-rootOrigin)
                }.graphicsLayer {
                    if (morphArtwork && expandedHeader.height > 0f) {
                        translationY = headerShift()
                        alpha =
                            ((expansion.value - HEADER_REVEAL_START) / (1f - HEADER_REVEAL_START))
                                .coerceIn(
                                    0f,
                                    1f,
                                )
                    }
                },
                landscapeCollapseModifier = Modifier.onGloballyPositioned {
                    landscapeCollapseBounds = it.boundsInRoot().translate(-rootOrigin)
                }.graphicsLayer { if (liftLandscapeCollapse) alpha = 0f },
                metadataModifier = Modifier.onGloballyPositioned {
                    expandedMetadata = it.boundsInRoot().translate(-rootOrigin)
                }.graphicsLayer { alpha = if (morphMetadata) 0f else 1f },
                modifier = Modifier.semantics {
                    if (!interactive) hideFromAccessibility()
                }.focusProperties {
                    if (!interactive) onEnter = { cancelFocusChange() }
                }.clipToPlaybackSheet(expandedClipBounds),
            )
        }
        if (morphArtwork) {
            if (showTransitionProgress && miniPlayerProgressStyle == MiniPlayerProgressStyle.RING) {
                Spacer(
                    Modifier.align(AbsoluteAlignment.TopLeft)
                        .followBounds {
                            val compact = compactArtwork
                            compact.translate(artworkBounds().center - compact.center)
                        }
                        .graphicsLayer {
                            alpha = miniPlayerProgressAlpha(expansion.value)
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                        .miniPlayerProgressRing(
                            color = progressColor,
                            trackColor = progressTrackColor,
                            progress = { playbackProgress },
                        ),
                )
            }
            PlaybackArtwork(
                snapshot,
                Modifier.align(AbsoluteAlignment.TopLeft).followBounds(artworkBounds)
                    .graphicsLayer {
                        // Starts from the queue banner's corners when the queue was open.
                        val open = if (queueSheet.engaged) {
                            queueArtworkCorner(queueSheet.progress)
                        } else {
                            ExpandedPlaybackArtworkCorner
                        }
                        shape = RoundedCornerShape(
                            morphArtworkCorner(
                                open,
                                expansion.value,
                            ),
                        )
                        clip = true
                    }
                    .clearAndSetSemantics { testTag = "transition_artwork" },
                RectangleShape,
                artworkPainter,
            )
        }
        if (morphMetadata) {
            PlaybackMorphingMetadata(
                title = title,
                secondary = secondary,
                progress = { expansion.value },
                modifier = Modifier.align(AbsoluteAlignment.TopLeft).followBounds(metadataBounds)
                    .clearAndSetSemantics { testTag = "transition_metadata" },
            )
        }
        if (liftLandscapeCollapse) {
            // A sibling drawn after the moving artwork stays above it throughout the collapse.
            PlaybackCollapseButton(
                onCollapse = null,
                modifier = Modifier.align(AbsoluteAlignment.TopLeft)
                    .clipToPlaybackSheet(expandedClipBounds)
                    .followBounds { landscapeCollapseBounds }
                    .graphicsLayer {
                        alpha = smoothStep(
                            0f,
                            0.4f,
                            expansion.value,
                        ) *
                            (
                                1f - smoothStep(
                                    0f,
                                    0.4f,
                                    queueSheet.progress,
                                )
                                )
                    }
                    .testTag("transition_landscape_collapse"),
            )
        }
        if (!isCollapsed) {
            // Keep the system icons on the player background when the Next Up artwork passes behind.
            val statusBarHeight = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
            if (statusBarHeight > 0.dp) {
                Spacer(
                    Modifier.fillMaxWidth().height(statusBarHeight + 12.dp)
                        .clipToPlaybackSheet(expandedClipBounds)
                        .background(
                            Brush.verticalGradient(
                                0f to sheetColor.copy(alpha = .75f),
                                .55f to sheetColor.copy(alpha = .65f),
                                1f to sheetColor.copy(alpha = 0f),
                            ),
                        ),
                )
            }
        }
    }

    LaunchedEffect(
        controlsEnabled,
        expanded,
        presentation.connection,
        snapshot.isRemote,
        snapshot.item?.mediaId,
    ) {
        trackSelection = null
        if (!controlsEnabled) {
            output = false
        }
    }
    val trackType = trackSelection
    val casting = presentation.connection == PlaybackConnection.CAST && snapshot.isRemote
    if (trackType != null && controlsEnabled && expanded &&
        (trackType == C.TRACK_TYPE_AUDIO || casting)
    ) {
        PlaybackTracksSheet(
            player = player,
            trackType = trackType,
            onDismiss = { trackSelection = null },
        )
    }
    if (output && controlsEnabled) {
        PlaybackOutputSheet(
            presentation,
            audioOutput,
            onAudioOutput,
            onDismiss = { output = false },
            controller = player as? MediaController,
        )
    }
}

private const val EXPANSION_THRESHOLD = .0005f
private const val HEADER_REVEAL_START = .8f
private const val EXPANSION_SCRIM_ALPHA = .32f

/** One Material expressive spring for tap and drag; it keeps the velocity of a release. */
private class ExpansionMotion(private val expansion: Animatable<Float, AnimationVector1D>) {
    private var lastVelocity = 0f

    fun carryVelocity(value: Float) {
        lastVelocity = value
    }

    suspend fun settle(open: Boolean, animationSpec: SpringSpec<Float>) {
        expansion.animateTo(
            if (open) 1f else 0f,
            animationSpec,
            initialVelocity = lastVelocity,
        ) { lastVelocity = velocity }
        lastVelocity = 0f
    }
}

private fun Modifier.clipToPlaybackSheet(bounds: () -> Rect): Modifier = drawWithContent {
    val clip = bounds()
    if (clip.isEmpty) return@drawWithContent
    clipRect(
        left = clip.left,
        top = clip.top,
        right = clip.right,
        bottom = clip.bottom,
    ) {
        this@drawWithContent.drawContent()
    }
}

private fun Modifier.followBounds(bounds: () -> Rect): Modifier = this
    .absoluteOffset {
        IntOffset(
            bounds().left.roundToInt(),
            bounds().top.roundToInt(),
        )
    }
    .layout { measurable, _ ->
        val placeable = measurable.measure(
            Constraints.fixed(
                bounds().width.roundToInt().coerceAtLeast(0),
                bounds().height.roundToInt().coerceAtLeast(0),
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

/** Reads progress itself so only this text recomposes while the player transitions. */
@Composable
private fun PlaybackMorphingMetadata(
    title: String,
    secondary: String,
    progress: () -> Float,
    modifier: Modifier,
) {
    val value = progress().coerceIn(
        0f,
        1f,
    )
    val typography = MaterialTheme.typography
    Column(modifier) {
        Text(
            title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = typography.playbackTitleAt(value).copy(textMotion = TextMotion.Animated),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Spacer(Modifier.height(ExpandedPlaybackMetadataGap * value))
        Text(
            secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = androidx.compose.ui.text.lerp(
                typography.compactPlaybackSubtitle,
                typography.expandedPlaybackSubtitle,
                value,
            ).copy(textMotion = TextMotion.Animated),
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(
                alpha = 1f - (1f - ExpandedPlaybackSubtitleAlpha) * value,
            ),
        )
    }
}

internal fun smoothStep(start: Float, end: Float, value: Float): Float {
    val position = ((value - start) / (end - start)).coerceIn(
        0f,
        1f,
    )
    return position * position * (3f - 2f * position)
}

internal fun morphArtworkCorner(expandedCorner: Dp, progress: Float): Dp = lerp(
    CompactPlaybackArtworkCorner,
    expandedCorner,
    progress.coerceIn(
        0f,
        1f,
    ),
)

/** Past the collapsed end of the spring, the compact player only moves down. */
private fun morphBounds(compact: Rect, expanded: Rect, progress: Float, travel: Float): Rect =
    if (progress < 0f) {
        compact.translate(
            0f,
            -progress * travel,
        )
    } else {
        lerp(
            compact,
            expanded,
            progress,
        )
    }

/** Carries the title beside the growing artwork and then below it, never through it. */
internal fun routedMetadataBounds(
    compactArtwork: Rect,
    expandedArtwork: Rect,
    compactMetadata: Rect,
    expandedMetadata: Rect,
    artwork: Rect,
    progress: Float,
    travel: Float,
): Rect {
    if (progress < 0f || expandedMetadata.top < expandedArtwork.bottom) {
        return morphBounds(
            compactMetadata,
            expandedMetadata,
            progress,
            travel,
        )
    }
    val size = progress.coerceAtMost(1f)
    val width = androidx.compose.ui.util.lerp(
        compactMetadata.width,
        expandedMetadata.width,
        size,
    )
    val height = androidx.compose.ui.util.lerp(
        compactMetadata.height,
        expandedMetadata.height,
        size,
    )
    val besideArtwork = if (compactMetadata.left >= compactArtwork.right) {
        artwork.right + compactMetadata.left - compactArtwork.right
    } else {
        artwork.left - (compactArtwork.left - compactMetadata.right) - width
    }
    val left = androidx.compose.ui.util.lerp(
        besideArtwork,
        expandedMetadata.left,
        smoothStep(
            .3f,
            .8f,
            progress,
        ),
    )
    val top = androidx.compose.ui.util.lerp(
        compactMetadata.top,
        artwork.bottom + expandedMetadata.top - expandedArtwork.bottom,
        smoothStep(
            0f,
            .3f,
            progress,
        ),
    )
    // Beside the artwork the title narrows instead of running past the sheet's edge.
    return Rect(
        maxOf(
            left,
            minOf(
                compactMetadata.left,
                expandedMetadata.left,
            ),
        ),
        top,
        minOf(
            left + width,
            maxOf(
                compactMetadata.right,
                expandedMetadata.right,
            ),
        ),
        top + height,
    )
}

private fun Player.playbackQueueIdentity(): Any? = when {
    isCommandAvailable(Player.COMMAND_GET_TIMELINE) && !currentTimeline.isEmpty ->
        currentTimeline.getWindow(
            0,
            Timeline.Window(),
        ).uid

    isCommandAvailable(Player.COMMAND_GET_CURRENT_MEDIA_ITEM) -> currentMediaItem?.mediaId

    else -> null
}

private fun compactPlaybackHeight(fontScale: Float): Dp = maxOf(
    64.dp,
    (38 * fontScale + 20).dp,
)
