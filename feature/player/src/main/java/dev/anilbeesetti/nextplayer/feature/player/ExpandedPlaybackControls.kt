package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.IconToggleButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Player
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.model.NowPlayingSeekbarStyle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.service.setQueueShuffleEnabled
import dev.anilbeesetti.nextplayer.feature.player.state.PlaybackSnapshot
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaylistState
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExpandedPlaybackControls(
    player: Player,
    snapshot: PlaybackSnapshot,
    title: String,
    secondary: String,
    controlsEnabled: Boolean,
    landscape: Boolean,
    connection: PlaybackConnection,
    deviceName: String?,
    onCollapse: () -> Unit,
    onQueue: () -> Unit,
    onOutput: () -> Unit,
    onStop: () -> Unit,
    onWatchVideo: () -> Unit,
    onCommand: (CustomCommands) -> Unit,
    dragModifier: Modifier,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    transitionProgress: () -> Float = { 1f },
    controlsTranslationY: () -> Float = { 0f },
    artworkModifier: Modifier = Modifier,
    metadataModifier: Modifier = Modifier,
    headerModifier: Modifier = Modifier,
    landscapeCollapseModifier: Modifier = Modifier,
    queueSheet: PlaybackQueueSheet = rememberPlaybackQueueSheet(),
    onSelectTrack: (@C.TrackType Int) -> Unit = {},
    audioOutput: Int = CustomCommands.SYSTEM_AUDIO_OUTPUT,
    liked: Boolean? = null,
    onLikedChange: (Boolean) -> Unit = {},
    seekbarStyle: NowPlayingSeekbarStyle = NowPlayingSeekbarStyle.WAVY,
) {
    val artworkAspectRatio = LocalControlsArtworkAspectRatio.current
    var titleWidth by remember(title) { mutableIntStateOf(0) }
    val isTv = LocalContext.current.isTelevision
    val collapseFocus = remember { FocusRequester() }
    val queueButtonFocus = remember { FocusRequester() }
    val queueMiniRowFocus = remember { FocusRequester() }
    LaunchedEffect(interactive) {
        if (interactive) collapseFocus.requestFocus()
    }
    val pane = stringResource(R.string.now_playing)
    val showDevice = connection == PlaybackConnection.CONNECTING || snapshot.isRemote
    val windowWidth = LocalWindowInfo.current.containerDpSize.width
    val compactActions = windowWidth < 400.dp
    val outputNameWidth = when {
        compactActions -> 72.dp
        windowWidth >= 600.dp -> 240.dp
        else -> 112.dp
    }
    // Basic marquee deliberately ignores the platform animation duration scale.
    val motionEnabled = playbackAnimationsEnabled()
    val scrollTitle = landscape && controlsEnabled && snapshot.playWhenReady &&
        snapshot.playbackState == Player.STATE_READY && motionEnabled
    val actions: @Composable () -> Unit = {
        Box(Modifier.blockTouchesUntil(interactive)) {
            PlaybackHeaderActions(
                snapshot,
                connection,
                deviceName,
                controlsEnabled,
                onOutput,
                onVideo = {
                    if (snapshot.isRemote) {
                        onCommand(CustomCommands.PLAY_ON_PHONE)
                    } else {
                        onWatchVideo()
                    }
                },
                audioOutput = audioOutput,
                compact = compactActions,
                maxNameWidth = outputNameWidth,
            )
        }
    }
    val metadata: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().testTag("playback_metadata")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).testTag("playback_title").then(metadataModifier)) {
                    Text(
                        title,
                        modifier = Modifier.testTag("playback_media_title").then(
                            if (scrollTitle) {
                                Modifier.graphicsLayer {
                                    compositingStrategy = CompositingStrategy.Offscreen
                                }.drawWithContent {
                                    drawContent()
                                    if (titleWidth > size.width && size.width > 0f) {
                                        val edge = (24.dp.toPx() / size.width).coerceAtMost(.5f)
                                        drawRect(
                                            Brush.horizontalGradient(
                                                0f to Color.Transparent,
                                                edge to Color.Black,
                                                1f - edge to Color.Black,
                                                1f to Color.Transparent,
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                }.basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    initialDelayMillis = 2000,
                                    velocity = 25.dp,
                                    spacing = MarqueeSpacing(30.dp),
                                )
                            } else {
                                Modifier
                            },
                        ),
                        onTextLayout = { titleWidth = it.size.width },
                        style = MaterialTheme.typography.expandedPlaybackTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        secondary,
                        style = MaterialTheme.typography.expandedPlaybackSubtitle,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = if (landscape) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (landscape) {
                    Spacer(Modifier.width(8.dp))
                    actions()
                }
            }
        }
    }
    val controls: @Composable (transportModifier: Modifier, modesModifier: Modifier) -> Unit = {
            transportModifier,
            modesModifier,
        ->
        Column(
            Modifier.blockTouchesUntil(interactive),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                transportModifier.padding(vertical = 8.dp).expansionReveal(
                    .45f,
                    transitionProgress,
                    controlsTranslationY,
                ),
            ) {
                PlaybackTransportControls(
                    player,
                    snapshot,
                    controlsEnabled,
                )
            }
            Spacer(Modifier.height(14.dp))
            Box(
                modesModifier.expansionReveal(
                    .55f,
                    transitionProgress,
                    controlsTranslationY,
                ),
            ) {
                PlaybackModeControls(
                    player,
                    snapshot,
                    controlsEnabled,
                    onQueue,
                    onStop,
                    onSelectTrack,
                    queueModifier = Modifier.focusRequester(queueButtonFocus),
                    showSubtitles = connection == PlaybackConnection.CAST,
                    liked = liked,
                    onLikedChange = onLikedChange,
                )
            }
        }
    }
    // Rests on the artwork, so it fades in only once the artwork has landed.
    val artworkOverlayAlpha by animateFloatAsState(
        if (interactive) 1f else 0f,
        tween(200),
        label = "artwork_overlay_alpha",
    )
    // Connection states sit on the artwork, so nothing below moves as the connection changes.
    val artworkOverlay: @Composable BoxScope.() -> Unit = {
        if (connection == PlaybackConnection.CONNECTING || connection == PlaybackConnection.LOST) {
            Box(
                Modifier.matchParentSize().graphicsLayer { alpha = artworkOverlayAlpha }
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = .32f)),
            )
            Column(
                Modifier.align(Alignment.Center).graphicsLayer { alpha = artworkOverlayAlpha },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val buttons = Modifier.blockTouchesUntil(interactive).tvFocusRing()
                if (connection == PlaybackConnection.CONNECTING) {
                    ContainedLoadingIndicator(Modifier.testTag("cast_connecting"))
                    FilledTonalButton(
                        onClick = { onCommand(CustomCommands.CANCEL_CAST) },
                        modifier = buttons,
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                } else {
                    FilledTonalButton(
                        onClick = { onCommand(CustomCommands.RETRY_CAST) },
                        modifier = buttons,
                    ) {
                        Text(stringResource(R.string.retry))
                    }
                    FilledTonalButton(
                        onClick = { onCommand(CustomCommands.PLAY_ON_PHONE) },
                        modifier = buttons,
                    ) {
                        Text(stringResource(R.string.play_on_phone))
                    }
                }
            }
        }
    }
    val queueProgress: () -> Float = {
        queueSheet.progress.coerceIn(
            -.15f,
            2.15f,
        )
    }
    val queueShown by remember(queueSheet) { derivedStateOf { queueSheet.engaged } }
    // The mini row only exists once it shows, so it never takes the header's taps.
    val miniRowShown by remember(queueSheet) { derivedStateOf { queueSheet.progress > 1.35f } }
    var queueHadFocus by remember { mutableStateOf(false) }
    LaunchedEffect(
        isTv,
        interactive,
        queueShown,
        miniRowShown,
    ) {
        if (isTv && interactive) {
            if (miniRowShown) {
                queueHadFocus = queueMiniRowFocus.requestFocus()
            } else if (!queueShown && queueHadFocus) {
                queueHadFocus = false
                if (!queueButtonFocus.requestFocus()) collapseFocus.requestFocus()
            }
        }
    }
    val nowPlayingFocus = if (isTv) {
        Modifier.focusProperties {
            if (queueShown) onEnter = { cancelFocusChange() }
        }.focusGroup().semantics {
            if (queueShown) hideFromAccessibility()
        }
    } else {
        Modifier
    }
    val queueMiniRowModifier = Modifier.focusRequester(queueMiniRowFocus)
    BoxWithConstraints(
        modifier.fillMaxSize().testTag("expanded_player")
            .semantics { paneTitle = pane }.safeDrawingPadding(),
    ) {
        if (landscape) {
            // Landscape has one queue stage: the artwork shrinks into the mini row's thumbnail
            // while the controls step aside and the queue rises to fill the screen.
            var container by remember { mutableStateOf<LayoutCoordinates?>(null) }
            var artworkBounds by remember { mutableStateOf(Rect.Zero) }
            val density = LocalDensity.current
            val bottomInset = WindowInsets.safeDrawing.getBottom(density)
            BoxWithConstraints(Modifier.fillMaxSize().onPlaced { container = it }) {
                val stages = remember(
                    constraints.maxWidth,
                    constraints.maxHeight,
                    density,
                    artworkAspectRatio,
                ) {
                    QueueStageGeometry(
                        constraints.maxWidth.toFloat(),
                        constraints.maxHeight.toFloat(),
                        topInset = 0f,
                        blockHeight = 0f,
                        density,
                        artworkAspectRatio,
                    )
                }
                LaunchedEffect(
                    queueSheet,
                    stages,
                ) {
                    val closed = constraints.maxHeight.toFloat()
                    queueSheet.setAnchors(
                        closed = closed,
                        half = (closed + stages.queuePanelTop) / 2,
                        full = stages.queuePanelTop,
                    )
                }
                val artworkAt: (Float) -> Rect = { progress ->
                    lerp(
                        artworkBounds,
                        stages.thumbnail,
                        progress / 2f,
                    )
                }
                Row(
                    Modifier.fillMaxSize().then(nowPlayingFocus).then(dragModifier)
                        .padding(end = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    BoxWithConstraints(
                        Modifier.weight(1f).fillMaxHeight().padding(vertical = 8.dp),
                    ) {
                        val startGutter = 24.dp
                        val artworkWidth = minOf(
                            maxWidth - startGutter,
                            maxHeight * artworkAspectRatio,
                        )
                        val artworkHeight = artworkWidth / artworkAspectRatio
                        val endInset = (maxWidth - startGutter - artworkWidth) / 2
                        val startInset = startGutter + endInset
                        PlaybackArtworkCarousel(
                            player,
                            snapshot,
                            controlsEnabled && interactive && !queueShown,
                            Modifier.fillMaxWidth().height(artworkHeight)
                                .align(Alignment.CenterStart)
                                .graphicsLayer { alpha = if (queueShown) 0f else 1f },
                            artworkWidth,
                            PaddingValues(
                                start = startInset,
                                end = endInset,
                            ),
                            pageSpacing = startInset * 2,
                            Modifier.onGloballyPositioned { coordinates ->
                                container?.takeIf { it.isAttached }?.let {
                                    artworkBounds = it.localBoundingBoxOf(
                                        coordinates,
                                        clipBounds = false,
                                    )
                                }
                            }.then(if (queueShown) Modifier else artworkModifier),
                        )
                        Box(
                            Modifier.align(Alignment.CenterStart).padding(start = startInset)
                                .size(
                                    width = artworkWidth,
                                    height = artworkHeight,
                                )
                                .testTag("landscape_artwork_frame")
                                .graphicsLayer {
                                    alpha = 1f - smoothStep(
                                        0f,
                                        .4f,
                                        queueProgress(),
                                    )
                                },
                        ) {
                            PlaybackCollapseButton(
                                onCollapse,
                                Modifier.align(
                                    Alignment.TopStart,
                                ).padding(8.dp)
                                    .testTag("landscape_collapse")
                                    .then(landscapeCollapseModifier)
                                    .focusRequester(collapseFocus)
                                    .blockTouchesUntil(interactive),
                            )
                            artworkOverlay()
                        }
                    }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().graphicsLayer {
                            val progress = queueProgress()
                            alpha = 1f - smoothStep(
                                0f,
                                .9f,
                                progress,
                            )
                            translationX = 48.dp.toPx() * smoothStep(
                                0f,
                                1.4f,
                                progress,
                            )
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        metadata()
                        PlaybackSeekControl(
                            player,
                            snapshot,
                            controlsEnabled,
                            style = seekbarStyle,
                            modifier = Modifier.blockTouchesUntil(interactive).expansionReveal(
                                .35f,
                                transitionProgress,
                                controlsTranslationY,
                            ),
                        )
                        controls(
                            Modifier,
                            Modifier,
                        )
                    }
                }
                if (queueShown) {
                    QueueArtworkBanner(
                        snapshot,
                        bounds = { artworkAt(queueProgress()) },
                        progress = queueProgress,
                        modifier = dragModifier.then(artworkModifier),
                        scrims = false,
                    )
                }
                if (miniRowShown) {
                    QueueMiniRow(
                        player,
                        snapshot,
                        title,
                        secondary,
                        controlsEnabled,
                        progress = queueProgress,
                        onClick = { queueSheet.stepBack() },
                        modifier = queueMiniRowModifier.height(
                            stages.rowHeightDp,
                        ).then(dragModifier),
                    )
                }
                if (queueShown) {
                    QueuePanel(
                        player,
                        queueSheet,
                        bottomInset = with(density) { bottomInset.toDp() },
                        modifier = Modifier.expansionReveal(
                            .6f,
                            transitionProgress,
                            distance = 0.dp,
                        ),
                    )
                }
            }
        } else {
            var container by remember { mutableStateOf<LayoutCoordinates?>(null) }
            var artworkBounds by remember { mutableStateOf(Rect.Zero) }
            var metadataBounds by remember { mutableStateOf(Rect.Zero) }
            var transportBounds by remember { mutableStateOf(Rect.Zero) }
            val measured: (onBounds: (Rect) -> Unit) -> Modifier = { onBounds ->
                Modifier.onGloballyPositioned { coordinates ->
                    container?.takeIf { it.isAttached }?.let {
                        onBounds(
                            it.localBoundingBoxOf(
                                coordinates,
                                clipBounds = false,
                            ),
                        )
                    }
                }
            }
            val density = LocalDensity.current
            val topInset = WindowInsets.safeDrawing.getTop(density).toFloat()
            val bottomInset = WindowInsets.safeDrawing.getBottom(density)
            BoxWithConstraints(Modifier.fillMaxSize().onPlaced { container = it }) {
                val stages = remember(
                    constraints.maxWidth,
                    constraints.maxHeight,
                    topInset,
                    metadataBounds.bottom,
                    transportBounds.bottom,
                    density,
                    artworkAspectRatio,
                ) {
                    QueueStageGeometry(
                        constraints.maxWidth.toFloat(),
                        constraints.maxHeight.toFloat(),
                        topInset,
                        // From the title's bottom to the transport's, the block that rides up.
                        blockHeight = maxOf(
                            transportBounds.bottom - metadataBounds.bottom,
                            0f,
                        ),
                        density,
                        artworkAspectRatio,
                    )
                }
                LaunchedEffect(
                    queueSheet,
                    stages,
                ) {
                    queueSheet.setAnchors(
                        closed = constraints.maxHeight.toFloat(),
                        half = stages.halfPanelTop,
                        full = stages.queuePanelTop,
                    )
                }
                val artworkAt: (Float) -> Rect = { progress ->
                    if (progress <= 1f) {
                        lerp(
                            artworkBounds,
                            stages.halfArtwork,
                            progress,
                        )
                    } else {
                        lerp(
                            stages.halfArtwork,
                            stages.thumbnail,
                            progress - 1f,
                        )
                    }
                }
                val metadataShift: (Float) -> Float = { progress ->
                    val half = stages.halfArtwork.bottom - stages.gap * 2 - metadataBounds.bottom
                    if (progress <= 1f) {
                        half * progress
                    } else {
                        half + artworkAt(progress).bottom - stages.halfArtwork.bottom
                    }
                }
                // Seek bar and transport keep their spacing under the title as it rides up.
                val blockShift = metadataShift
                if (queueShown) {
                    QueueArtworkBanner(
                        snapshot,
                        bounds = { artworkAt(queueProgress()) },
                        progress = queueProgress,
                        // While the queue shows, collapsing starts from the banner.
                        modifier = dragModifier.then(artworkModifier),
                    )
                }
                // A vertical swipe anywhere on the player moves it; the pager and slider keep theirs.
                Column(Modifier.fillMaxSize().then(nowPlayingFocus).then(dragModifier)) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("playback_header")
                            .then(headerModifier).graphicsLayer {
                                val progress = queueProgress()
                                alpha = 1f - smoothStep(
                                    1f,
                                    1.35f,
                                    progress,
                                )
                                translationY = -24.dp.toPx() * smoothStep(
                                    1f,
                                    1.6f,
                                    progress,
                                )
                            }.padding(
                                start = 14.dp,
                                end = if (compactActions) 8.dp else 14.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlaybackCollapseButton(
                            onCollapse,
                            Modifier.focusRequester(collapseFocus).blockTouchesUntil(interactive),
                        )
                        Box(Modifier.weight(1f)) {
                            if (!showDevice) {
                                Text(
                                    pane,
                                    Modifier.padding(
                                        horizontal = 18.dp,
                                    ).testTag("playback_header_title").graphicsLayer {
                                        alpha = 1f - smoothStep(
                                            .15f,
                                            .6f,
                                            queueProgress(),
                                        )
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        actions()
                    }
                    Column(
                        Modifier.weight(1f).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceAround,
                    ) {
                        // Like a fixed full player, nothing scrolls: the artwork gives up height first.
                        BoxWithConstraints(
                            Modifier.weight(
                                1f,
                                fill = false,
                            ).fillMaxWidth().padding(vertical = 8.dp),
                        ) {
                            val artworkWidth = minOf(
                                maxWidth - 48.dp,
                                maxHeight * artworkAspectRatio,
                            ).coerceAtLeast(0.dp)
                            val artworkHeight = artworkWidth / artworkAspectRatio
                            val side = (maxWidth - artworkWidth) / 2
                            PlaybackArtworkCarousel(
                                player,
                                snapshot,
                                controlsEnabled && interactive && !queueShown,
                                Modifier.fillMaxWidth().height(artworkHeight)
                                    .graphicsLayer { alpha = if (queueShown) 0f else 1f },
                                artworkWidth,
                                PaddingValues(horizontal = side),
                                pageSpacing = side * 2,
                                measured { artworkBounds = it }.then(
                                    if (queueShown) Modifier else artworkModifier,
                                ),
                            )
                            Box(
                                Modifier.size(
                                    width = artworkWidth,
                                    height = artworkHeight,
                                )
                                    .align(Alignment.Center).graphicsLayer {
                                        alpha = 1f - smoothStep(
                                            0f,
                                            .3f,
                                            queueProgress(),
                                        )
                                    },
                            ) { artworkOverlay() }
                        }
                        Column(
                            Modifier.padding(horizontal = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                measured { metadataBounds = it }.graphicsLayer {
                                    val progress = queueProgress()
                                    translationY = metadataShift(progress)
                                    alpha = 1f - smoothStep(
                                        1f,
                                        1.4f,
                                        progress,
                                    )
                                },
                            ) { metadata() }
                            PlaybackSeekControl(
                                player,
                                snapshot,
                                controlsEnabled,
                                style = seekbarStyle,
                                modifier = Modifier.graphicsLayer {
                                    val progress = queueProgress()
                                    translationY = blockShift(progress) -
                                        stages.seekLift * progress.coerceIn(
                                            0f,
                                            1f,
                                        )
                                    alpha = 1f - smoothStep(
                                        1f,
                                        1.3f,
                                        progress,
                                    )
                                }.blockTouchesUntil(interactive).expansionReveal(
                                    .35f,
                                    transitionProgress,
                                    controlsTranslationY,
                                ),
                            )
                        }
                        Box(Modifier.padding(horizontal = 24.dp)) {
                            controls(
                                measured { transportBounds = it }.graphicsLayer {
                                    val progress = queueProgress()
                                    translationY = blockShift(progress) -
                                        stages.transportLift * progress.coerceIn(
                                            0f,
                                            1f,
                                        )
                                    alpha = 1f - smoothStep(
                                        1f,
                                        1.3f,
                                        progress,
                                    )
                                }.layout { measurable, constraints ->
                                    // Shorter buttons, still reporting their full height so the
                                    // stage geometry measured from them stays put.
                                    val cut = (
                                        stages.transportCut * queueProgress().coerceIn(
                                            0f,
                                            1f,
                                        )
                                        ).roundToInt()
                                    val placeable = measurable.measure(
                                        if (cut > 0 && transportBounds.height > 0f) {
                                            constraints.copy(
                                                minHeight = 0,
                                                maxHeight =
                                                    transportBounds.height.roundToInt() - cut,
                                            )
                                        } else {
                                            constraints
                                        },
                                    )
                                    val reported = if (cut > 0 && transportBounds.height > 0f) {
                                        transportBounds.height.roundToInt()
                                    } else {
                                        placeable.height
                                    }
                                    layout(
                                        placeable.width,
                                        reported,
                                    ) {
                                        placeable.place(
                                            0,
                                            0,
                                        )
                                    }
                                },
                                Modifier.graphicsLayer {
                                    val progress = queueProgress()
                                    translationY = blockShift(progress) - (
                                        stages.transportLift + stages.transportCut
                                        ) * progress.coerceIn(
                                        0f,
                                        1f,
                                    )
                                    alpha = 1f - smoothStep(
                                        0f,
                                        .4f,
                                        progress,
                                    )
                                },
                            )
                        }
                    }
                }
                if (miniRowShown) {
                    QueueMiniRow(
                        player,
                        snapshot,
                        title,
                        secondary,
                        controlsEnabled,
                        progress = queueProgress,
                        onClick = { queueSheet.stepBack() },
                        modifier = queueMiniRowModifier.height(
                            stages.rowHeightDp,
                        ).then(dragModifier),
                    )
                }
                if (queueShown) {
                    QueuePanel(
                        player,
                        queueSheet,
                        bottomInset = with(density) { bottomInset.toDp() },
                        // Collapsing the player fades the queue out early, like the controls.
                        modifier = Modifier.expansionReveal(
                            .6f,
                            transitionProgress,
                            distance = 0.dp,
                        ),
                    )
                }
            }
        }
    }
}

/**
 * Keeps a control looking normal while the player moves, but ignores touches until it settles.
 * Only touches that start while it moves are blocked; the drag that moves it keeps going.
 */
private fun Modifier.blockTouchesUntil(interactive: Boolean): Modifier = pointerInput(interactive) {
    if (interactive) return@pointerInput
    awaitEachGesture {
        awaitFirstDown(
            requireUnconsumed = false,
            pass = PointerEventPass.Initial,
        ).consume()
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
    }
}

/** Fades a control in behind the artwork, starting at [start] of the transition. */
private fun Modifier.expansionReveal(
    start: Float,
    progress: () -> Float,
    offset: () -> Float = { 0f },
    distance: Dp = 20.dp,
): Modifier = graphicsLayer {
    val reveal = ((progress() - start) / (1f - start)).coerceIn(
        0f,
        1f,
    )
    alpha = reveal
    translationY = offset() + distance.toPx() * (1f - reveal)
}

@Composable
internal fun PlaybackCollapseButton(onCollapse: (() -> Unit)?, modifier: Modifier) {
    val colors = IconButtonDefaults.filledIconButtonColors(
        containerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = .7f),
        contentColor = MaterialTheme.colorScheme.primary,
    )
    val icon: @Composable () -> Unit = {
        Icon(
            Icons.Rounded.KeyboardArrowDown,
            contentDescription = onCollapse?.let { stringResource(R.string.collapse_player) },
            tint = colors.contentColor,
        )
    }
    Box(
        modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (onCollapse == null) {
            Box(
                Modifier.size(42.dp).background(
                    colors.containerColor,
                    CircleShape,
                ),
                contentAlignment = Alignment.Center,
                content = { icon() },
            )
        } else {
            FilledIconButton(
                onClick = onCollapse,
                modifier = Modifier.size(42.dp).tvFocusRing(CircleShape),
                colors = colors,
                content = icon,
            )
        }
    }
}

@Composable
private fun PlaybackHeaderActions(
    snapshot: PlaybackSnapshot,
    connection: PlaybackConnection,
    deviceName: String?,
    enabled: Boolean,
    onOutput: () -> Unit,
    onVideo: () -> Unit,
    audioOutput: Int,
    compact: Boolean,
    maxNameWidth: Dp,
) {
    val output = playbackOutputDisplay(
        connection,
        snapshot.isRemote,
        deviceName,
        audioOutput,
    )
    val colors = IconButtonDefaults.filledIconButtonColors(
        containerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = .7f),
        contentColor = MaterialTheme.colorScheme.primary,
    )
    val labelLineHeight = 20.sp
    val outputChipHeight = with(LocalDensity.current) { labelLineHeight.toDp() } + 18.dp
    Row(
        Modifier.testTag("playback_output_actions"),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onOutput,
            enabled = enabled,
            shape = CircleShape,
            color = if (enabled) colors.containerColor else colors.disabledContainerColor,
            contentColor = if (enabled) colors.contentColor else colors.disabledContentColor,
            modifier = Modifier.tvFocusRing(CircleShape).testTag("playback_output_action")
                .semantics { role = Role.Button },
        ) {
            Row(
                Modifier.heightIn(min = outputChipHeight).testTag("playback_output_chip")
                    .padding(
                        start = 10.dp,
                        end = 12.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    output.icon,
                    stringResource(R.string.playback_output),
                    Modifier.size(18.dp),
                )
                Text(
                    output.label,
                    modifier = Modifier.widthIn(max = maxNameWidth),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 16.sp,
                        lineHeight = labelLineHeight,
                        letterSpacing = .1.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        FilledIconButton(
            onClick = onVideo,
            enabled = enabled,
            colors = colors,
            shape = CircleShape,
            modifier = Modifier.size(if (compact) 40.dp else 42.dp)
                .testTag("playback_video_action").tvFocusRing(CircleShape),
        ) {
            Icon(
                if (snapshot.isRemote) Icons.Rounded.PhoneAndroid else Icons.Rounded.SmartDisplay,
                stringResource(
                    if (snapshot.isRemote) R.string.play_on_phone else R.string.watch_video,
                ),
            )
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun PlaybackArtworkCarousel(
    player: Player,
    snapshot: PlaybackSnapshot,
    controlsEnabled: Boolean,
    modifier: Modifier,
    artworkWidth: Dp,
    contentPadding: PaddingValues,
    pageSpacing: Dp,
    artworkModifier: Modifier,
) {
    val queue = rememberPlaylistState(player)
    val count = queue.mediaItemCount.coerceAtLeast(1)
    val current = queue.currentMediaItemIndex.coerceIn(
        0,
        count - 1,
    )
    val pager = rememberPagerState(
        initialPage = current,
        pageCount = { count },
    )
    var userPaging by remember { mutableStateOf(false) }
    val canSelect = controlsEnabled && (
        snapshot.commands.contains(Player.COMMAND_SEEK_TO_MEDIA_ITEM) ||
            snapshot.commands.contains(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) ||
            snapshot.commands.contains(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
        )
    LaunchedEffect(pager) {
        pager.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) userPaging = true
        }
    }
    LaunchedEffect(
        pager,
        controlsEnabled,
        count,
    ) {
        snapshotFlow { pager.isScrollInProgress }.collect { scrolling ->
            if (!scrolling && userPaging) {
                userPaging = false
                val target = pager.settledPage
                val playing = player.currentMediaItemIndex
                if (controlsEnabled && target != playing) {
                    when {
                        player.isCommandAvailable(Player.COMMAND_SEEK_TO_MEDIA_ITEM) ->
                            player.seekToDefaultPosition(target)

                        target == playing + 1 &&
                            player.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) ->
                            player.seekToNextMediaItem()

                        target == playing - 1 &&
                            player.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM) ->
                            player.seekToPreviousMediaItem()
                    }
                }
                pager.animateScrollToPage(
                    player.currentMediaItemIndex.coerceIn(
                        0,
                        count - 1,
                    ),
                )
            }
        }
    }
    LaunchedEffect(
        current,
        count,
    ) {
        if (!userPaging && current != pager.settledPage) pager.animateScrollToPage(current)
    }
    HorizontalPager(
        state = pager,
        modifier = modifier.testTag("playback_artwork_pager"),
        contentPadding = contentPadding,
        pageSize = PageSize.Fixed(artworkWidth),
        pageSpacing = pageSpacing,
        userScrollEnabled = canSelect && count > 1,
        beyondViewportPageCount = 1,
        key = { index ->
            "$index:${if (queue.mediaItemCount > index) {
                queue.getMediaItemAt(
                    index,
                ).mediaId
            } else {
                ""
            }}"
        },
    ) { index ->
        // The current page shows what plays: a receiver's queue position can lag its playback.
        val item = if (index == current || queue.mediaItemCount <= index) {
            snapshot.item
        } else {
            queue.getMediaItemAt(index)
        }
        PlaybackArtwork(
            snapshot.copy(
                item = item,
                metadata = if (index == current) {
                    snapshot.metadata
                } else {
                    item?.mediaMetadata ?: snapshot.metadata
                },
            ),
            Modifier.fillMaxSize().then(
                if (index == current) {
                    Modifier.testTag("playback_artwork").then(artworkModifier)
                } else {
                    Modifier
                },
            ),
            RoundedCornerShape(18.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlaybackTransportControls(
    player: Player,
    snapshot: PlaybackSnapshot,
    enabled: Boolean,
) {
    val previous = remember { MutableInteractionSource() }
    val play = remember { MutableInteractionSource() }
    val next = remember { MutableInteractionSource() }
    val scope = rememberCoroutineScope()
    val press = remember(scope) { ExpandedTransportPress(scope) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(press) {
        launch {
            press.observe(
                previous,
                ExpandedTransportButton.PREVIOUS,
            )
        }
        launch {
            press.observe(
                play,
                ExpandedTransportButton.PLAY_PAUSE,
            )
        }
        launch {
            press.observe(
                next,
                ExpandedTransportButton.NEXT,
            )
        }
    }
    val spring = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val weights = ExpandedTransportButton.entries.map { button ->
        animateFloatAsState(
            targetValue = press.weightFor(button),
            animationSpec = spring,
            label = button.name,
        )
    }
    val playCorner by animateDpAsState(
        if (snapshot.playWhenReady) 26.dp else 40.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "playback_play_shape",
    )
    val skipColors = playbackSkipColors()
    val playColors = expandedPlayPauseColors()
    Layout(
        modifier = Modifier.fillMaxWidth().height(80.dp)
            .testTag("playback_transport").padding(horizontal = 12.dp),
        content = {
            FilledIconButton(
                onClick = {
                    press.click(ExpandedTransportButton.PREVIOUS)
                    haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    player.seekToPrevious()
                },
                enabled = enabled && snapshot.commands.contains(Player.COMMAND_SEEK_TO_PREVIOUS),
                modifier = Modifier.tvFocusRing(
                    CircleShape,
                    color = skipColors.contentColor,
                ),
                shape = CircleShape,
                colors = skipColors,
                interactionSource = previous,
            ) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    stringResource(R.string.player_controls_previous),
                    Modifier.size(32.dp),
                )
            }
            PlaybackPlayPauseButton(
                player = player,
                snapshot = snapshot,
                enabled = enabled,
                shape = RoundedCornerShape(playCorner),
                iconSize = 36.dp,
                interactionSource = play,
                colors = playColors,
                onToggle = { playing ->
                    press.click(ExpandedTransportButton.PLAY_PAUSE)
                    haptics.performHapticFeedback(
                        if (playing) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
                    )
                },
            )
            FilledIconButton(
                onClick = {
                    press.click(ExpandedTransportButton.NEXT)
                    haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    player.seekToNext()
                },
                enabled = enabled && snapshot.commands.contains(Player.COMMAND_SEEK_TO_NEXT),
                modifier = Modifier.tvFocusRing(
                    CircleShape,
                    color = skipColors.contentColor,
                ),
                shape = CircleShape,
                colors = skipColors,
                interactionSource = next,
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    stringResource(R.string.player_controls_next),
                    Modifier.size(32.dp),
                )
            }
        },
    ) { measurables, constraints ->
        // Read the animated values during measurement rather than recomposing on every frame.
        val gap = 6.dp.roundToPx()
        val availableWidth = (constraints.maxWidth - gap * (measurables.size - 1)).coerceAtLeast(0)
        val totalWeight = weights.sumOf { it.value.toDouble() }
        var weightSoFar = 0.0
        var start = 0
        val buttons = measurables.mapIndexed { index, measurable ->
            weightSoFar += weights[index].value
            val end = (availableWidth * weightSoFar / totalWeight).roundToInt()
            measurable.measure(
                Constraints.fixed(
                    end - start,
                    constraints.maxHeight,
                ),
            )
                .also { start = end }
        }
        layout(
            constraints.maxWidth,
            constraints.maxHeight,
        ) {
            var x = 0
            buttons.forEach { button ->
                // Media controls keep their Previous–Play–Next order in RTL too.
                button.place(
                    x,
                    0,
                )
                x += button.width + gap
            }
        }
    }
}

@Composable
private fun expandedPlayPauseColors(): IconButtonColors {
    val colors = MaterialTheme.colorScheme
    val backgroundLuminance = colors.primaryContainer.luminance()
    fun contrastsWithBackground(color: Color): Boolean {
        val luminance = color.luminance()
        return (
            maxOf(
                luminance,
                backgroundLuminance,
            ) + .05f
            ) /
            (
                minOf(
                    luminance,
                    backgroundLuminance,
                ) + .05f
                ) >= 1.2f
    }

    return when {
        contrastsWithBackground(colors.tertiaryFixedDim) -> playbackPlayPauseColors()

        contrastsWithBackground(colors.tertiary) -> IconButtonDefaults.filledIconButtonColors(
            containerColor = colors.tertiary,
            contentColor = colors.onTertiary,
        )

        else -> playbackSkipColors()
    }
}

@Composable
private fun PlaybackModeControls(
    player: Player,
    snapshot: PlaybackSnapshot,
    enabled: Boolean,
    onQueue: () -> Unit,
    onStop: () -> Unit,
    onSelectTrack: (@C.TrackType Int) -> Unit,
    queueModifier: Modifier,
    showSubtitles: Boolean,
    liked: Boolean?,
    onLikedChange: (Boolean) -> Unit,
) {
    val repeatDescription = stringResource(
        when (snapshot.repeatMode) {
            Player.REPEAT_MODE_ONE -> R.string.loop_mode_one
            Player.REPEAT_MODE_ALL -> R.string.loop_mode_all
            else -> R.string.loop_mode_off
        },
    )
    val colorScheme = MaterialTheme.colorScheme
    val colors = IconButtonDefaults.filledIconToggleButtonColors(
        containerColor = colorScheme.onPrimary,
        contentColor = colorScheme.onSurface,
        checkedContainerColor = colorScheme.primary,
        checkedContentColor = colorScheme.onPrimary,
    )
    val checkedShape = ButtonGroupDefaults.connectedButtonCheckedShape
    val repeatEnabled = snapshot.repeatMode != Player.REPEAT_MODE_OFF
    val focusColor = colorScheme.primary
    val actionColors = IconButtonDefaults.filledIconButtonColors(
        containerColor = colorScheme.onPrimary,
        contentColor = colorScheme.onSurface,
    )
    val canSelectTracks = enabled &&
        snapshot.commands.contains(Player.COMMAND_GET_TRACKS) &&
        snapshot.commands.contains(Player.COMMAND_SET_TRACK_SELECTION_PARAMETERS)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 20.dp).testTag("playback_modes"),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        val first = ButtonGroupDefaults.connectedLeadingButtonShape
        FilledIconToggleButton(
            checked = snapshot.shuffle,
            onCheckedChange = {
                player.setQueueShuffleEnabled(it)
            },
            enabled = enabled && snapshot.commands.contains(Player.COMMAND_SET_SHUFFLE_MODE),
            modifier = Modifier.weight(1f).height(48.dp).tvFocusRing(
                if (snapshot.shuffle) checkedShape else first,
                color = if (snapshot.shuffle) colors.checkedContentColor else focusColor,
            ),
            shapes = IconToggleButtonShapes(
                shape = first,
                pressedShape = ButtonGroupDefaults.connectedLeadingButtonPressShape,
                checkedShape = checkedShape,
            ),
            colors = colors,
        ) {
            Icon(
                Icons.Rounded.Shuffle,
                stringResource(R.string.player_controls_shuffle),
                Modifier.size(24.dp),
            )
        }
        val middle = ButtonGroupDefaults.connectedMiddleButtonShapes().shape
        val middleToggleShapes = IconToggleButtonShapes(
            shape = middle,
            pressedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
            checkedShape = checkedShape,
        )
        val repeatColors = colors.copy(
            checkedContainerColor = colorScheme.secondary,
            checkedContentColor = colorScheme.onSecondary,
        )
        FilledIconToggleButton(
            checked = repeatEnabled,
            onCheckedChange = { player.repeatMode = (player.repeatMode + 1) % 3 },
            enabled = enabled && snapshot.commands.contains(Player.COMMAND_SET_REPEAT_MODE),
            modifier = Modifier.weight(1f).height(48.dp).semantics {
                stateDescription = repeatDescription
            }.tvFocusRing(
                if (repeatEnabled) checkedShape else middle,
                color = if (repeatEnabled) repeatColors.checkedContentColor else focusColor,
            ),
            shapes = middleToggleShapes,
            colors = repeatColors,
        ) {
            Icon(
                if (snapshot.repeatMode == Player.REPEAT_MODE_ONE) {
                    Icons.Rounded.RepeatOne
                } else {
                    Icons.Rounded.Repeat
                },
                stringResource(R.string.player_controls_repeat),
                Modifier.size(24.dp),
            )
        }
        val isLiked = liked == true
        FilledIconToggleButton(
            checked = isLiked,
            onCheckedChange = onLikedChange,
            enabled = enabled && liked != null,
            modifier = Modifier.weight(1f).height(48.dp).tvFocusRing(
                if (isLiked) checkedShape else middle,
                color = if (isLiked) colorScheme.onTertiary else focusColor,
            ),
            shapes = middleToggleShapes,
            colors = colors.copy(
                checkedContainerColor = colorScheme.tertiary,
                checkedContentColor = colorScheme.onTertiary,
            ),
        ) {
            Icon(
                if (isLiked) NextIcons.Favorite else NextIcons.FavoriteOutline,
                stringResource(if (isLiked) R.string.unlike_video else R.string.like_video),
                Modifier.size(24.dp),
            )
        }
        val trackTypes = if (showSubtitles) {
            listOf(
                C.TRACK_TYPE_AUDIO,
                C.TRACK_TYPE_TEXT,
            )
        } else {
            listOf(C.TRACK_TYPE_AUDIO)
        }
        for (trackType in trackTypes) {
            val audio = trackType == C.TRACK_TYPE_AUDIO
            FilledIconButton(
                onClick = { onSelectTrack(trackType) },
                enabled = canSelectTracks && (audio || snapshot.isRemote),
                modifier = Modifier.weight(1f).height(48.dp).tvFocusRing(middle),
                shapes = IconButtonShapes(
                    shape = middle,
                    pressedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
                ),
                colors = actionColors,
            ) {
                Icon(
                    painter = painterResource(
                        if (audio) R.drawable.ic_audio_track else R.drawable.ic_subtitle_track,
                    ),
                    modifier = Modifier.size(24.dp),
                    contentDescription = stringResource(
                        if (audio) R.string.audio else R.string.subtitle,
                    ),
                )
            }
        }
        FilledIconButton(
            onClick = onQueue,
            enabled = enabled && snapshot.commands.contains(Player.COMMAND_GET_TIMELINE),
            modifier = queueModifier.weight(1f).height(48.dp).tvFocusRing(middle)
                .testTag("playback_queue_action"),
            shapes = IconButtonShapes(
                shape = middle,
                pressedShape = ButtonGroupDefaults.connectedMiddleButtonPressShape,
            ),
            colors = actionColors,
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.QueueMusic,
                stringResource(R.string.queue_next_up),
                Modifier.size(24.dp),
            )
        }
        val last = ButtonGroupDefaults.connectedTrailingButtonShape
        FilledIconButton(
            onClick = onStop,
            modifier = Modifier.weight(1f).height(48.dp).tvFocusRing(last),
            shapes = IconButtonShapes(
                shape = last,
                pressedShape = ButtonGroupDefaults.connectedTrailingButtonPressShape,
            ),
            colors = actionColors,
        ) {
            Icon(
                Icons.Rounded.Stop,
                stringResource(R.string.stop_player_session),
                Modifier.size(24.dp),
            )
        }
    }
}

@Composable
internal fun playbackAnimationsEnabled(): Boolean =
    (rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f) > 0f
