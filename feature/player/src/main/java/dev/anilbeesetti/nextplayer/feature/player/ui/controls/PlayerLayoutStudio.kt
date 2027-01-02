package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerScope
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.ControlButtonsPosition
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutPresets
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SavedPlayerLayout
import dev.anilbeesetti.nextplayer.core.model.VideoContentScale
import dev.anilbeesetti.nextplayer.core.model.bottomControls
import dev.anilbeesetti.nextplayer.core.model.layoutOptions
import dev.anilbeesetti.nextplayer.core.model.resolvePlayerLayout
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionSheetAction
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.nextTopAppBarTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.plus
import dev.anilbeesetti.nextplayer.feature.player.LocalControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.LocalPlayerControlBackground
import dev.anilbeesetti.nextplayer.feature.player.PlayerControls
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.state.ChaptersState
import dev.anilbeesetti.nextplayer.feature.player.state.ControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.state.LayoutStudioOrientationEffect
import dev.anilbeesetti.nextplayer.feature.player.state.PlayerLayoutSession
import dev.anilbeesetti.nextplayer.feature.player.state.PlayerSystemBarsEffect
import dev.anilbeesetti.nextplayer.feature.player.state.SeekGestureState
import dev.anilbeesetti.nextplayer.feature.player.state.VideoZoomAndContentScaleState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberChaptersState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVideoZoomAndContentScaleState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVisiblePlaybackProgress
import dev.anilbeesetti.nextplayer.feature.player.ui.preview.rememberPreviewPlayer
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val PreviewBorderWidth = 4.dp
private val OffCenterPreviewBorderWidth = 2.dp
private val PreviewPageSpacing = 12.dp
private val GridPreviewMaxHeight = 320.dp
private val LayoutPreviewBoundsTransform = BoundsTransform { _, _ ->
    tween(
        durationMillis = 300,
        easing = FastOutSlowInEasing,
    )
}
private val CopyEditSaver = Saver<BottomControlsEdit?, String>(
    save = { it?.let { Json.encodeToString(it) } },
    restore = { Json.decodeFromString<BottomControlsEdit>(it) },
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun PlayerLayoutStudio(
    orientation: BottomControlsOrientation,
    previewAspectRatio: Float,
    previewWindowWidth: Dp,
    previewTitle: String,
    previewDecoderMode: DecoderMode?,
    activeScreen: Boolean,
    preferences: PlayerPreferences,
    progressState: ProgressStateWithTickInterval,
    chaptersState: ChaptersState,
    isPipSupported: Boolean,
    isTv: Boolean,
    onSave: (SavedPlayerLayout) -> Unit,
    onApply: (SavedPlayerLayout) -> Unit,
    onDismiss: () -> Unit,
    onDelete: ((String) -> Unit)? = null,
    editActiveLayout: Boolean = false,
    layoutOrientation: BottomControlsOrientation? = null,
    gridScaffold: (
        @Composable (
            topBarModifier: Modifier,
            content: @Composable (Modifier, PaddingValues) -> Unit,
        ) -> Unit
    )? = null,
) {
    val session = rememberSaveable(
        saver = PlayerLayoutSession.saver(
            preferences,
            layoutOrientation,
        ),
    ) {
        PlayerLayoutSession(
            preferences,
            layoutOrientation,
        ).apply {
            if (editActiveLayout) {
                edit(preferences.resolvePlayerLayout(layoutOrientation))
            }
        }
    }
    val gridState = if (gridScaffold != null) rememberLazyGridState() else null
    var copyEdit by rememberSaveable(stateSaver = CopyEditSaver) {
        mutableStateOf<BottomControlsEdit?>(null)
    }
    val pages = session.pages
    val carouselPager = if (gridScaffold == null) {
        rememberPagerState(
            initialPage = pages.indexOfFirst { it.id == session.activeId }.coerceAtLeast(0),
            pageCount = { session.pages.size + 1 },
        )
    } else {
        null
    }
    var nameRequest by rememberSaveable { mutableStateOf(false) }
    var initialCopySourceId by rememberSaveable { mutableStateOf<String?>(null) }
    var actionsLayoutId by rememberSaveable { mutableStateOf<String?>(null) }
    var settingsLayoutId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteLayoutId by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun openNewLayout(source: SavedPlayerLayout? = null) {
        initialCopySourceId = source?.id
        nameRequest = true
    }
    val actionShapes = ButtonDefaults.shapes()
    val editing = session.editing
    val editorOrientation = editing?.let {
        rememberSaveable(it.id) { layoutOrientation ?: orientation }
    }

    @Composable
    fun LibraryDialogs() {
        val deleteTarget = pages.firstOrNull { it.id == deleteLayoutId && session.canDelete(it.id) }
        if (deleteTarget != null && onDelete != null) {
            NextDialog(
                title = stringResource(R.string.delete_player_layout),
                onDismissRequest = { deleteLayoutId = null },
                content = {
                    Text(
                        if (deleteTarget.id == session.activeId ||
                            deleteTarget.id == preferences.activePlayerLayoutId ||
                            deleteTarget.id in preferences.activePlayerLayoutIds.values
                        ) {
                            stringResource(
                                R.string.delete_active_player_layout_confirmation,
                                deleteTarget.name,
                                stringResource(R.string.player_layout_youtube),
                            )
                        } else {
                            stringResource(
                                R.string.delete_player_layout_confirmation,
                                deleteTarget.name,
                            )
                        },
                    )
                },
                dismissButton = {
                    FilledTonalButton(onClick = { deleteLayoutId = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
                confirmButton = {
                    Button(
                        colors = destructiveButtonColors(),
                        onClick = {
                            if (session.delete(deleteTarget.id)) {
                                onDelete(deleteTarget.id)
                            }
                            deleteLayoutId = null
                        },
                    ) {
                        Text(stringResource(R.string.delete))
                    }
                },
            )
        }
    }

    @Composable
    fun Editor(
        layout: SavedPlayerLayout,
        orientation: BottomControlsOrientation,
        previewTransition: ControlsPreviewTransition? = null,
        interactive: Boolean = true,
    ) {
        if (interactive || !editActiveLayout) {
            LayoutStudioOrientationEffect(
                orientation,
                overridePlaybackOrientation = editActiveLayout,
            )
            PlayerSystemBarsEffect(
                showBars = true,
                restoreOnDispose = !editActiveLayout,
            )
        }
        if (interactive) {
            copyEdit?.let { edit ->
                val resources = LocalContext.current.resources
                val originalName = layout.displayName()
                val suggestedName = remember(originalName) {
                    session.nextCopyName { index ->
                        resources.getString(
                            R.string.player_layout_copy_name,
                            index,
                            originalName,
                        )
                    }
                }
                SaveLayoutCopyDialog(
                    suggestedName = suggestedName,
                    onDismissRequest = { copyEdit = null },
                    onSave = { name ->
                        copyEdit = null
                        if (editActiveLayout) {
                            session.editedLayout(
                                edit,
                                copyName = name,
                            )?.let(onApply)
                        } else {
                            session.save(
                                edit,
                                copyName = name,
                                activate = true,
                            )?.let(onApply)
                        }
                    },
                )
            }
        }
        val copyOnApply = PlayerLayoutPresets.find(layout.id) != null
        val isNewLayout = session.canSaveUneditedLayout(layout.id)
        PlayerControlsEditor(
            layout = layout.controls.bottomControls(orientation),
            orientation = orientation,
            progressState = progressState,
            chaptersState = chaptersState,
            showRemainingTime = preferences.showRemainingTime,
            showRemainingTimeAtEnd = preferences.showRemainingTimeAtEnd,
            seekbarLayout = layout.controls.seekbarLayout,
            seekbarStyle = layout.controls.seekbarStyle,
            options = preferences.layoutOptions(layout.controls),
            allowUnchangedApply = isNewLayout,
            isPipSupported = isPipSupported,
            isTv = isTv,
            shortcutAlignment = when (preferences.controlButtonsPosition) {
                ControlButtonsPosition.LEFT -> Alignment.Start
                ControlButtonsPosition.RIGHT -> Alignment.End
            },
            onEdit = { edit ->
                if (copyOnApply) {
                    copyEdit = edit
                } else if (editActiveLayout) {
                    session.editedLayout(edit)?.let(onSave)
                    onDismiss()
                } else if (gridState != null) {
                    session.save(
                        edit,
                        activate = true,
                    )?.let(onApply)
                } else {
                    session.save(edit)?.let(onSave)
                }
            },
            onDismiss = if (editActiveLayout) onDismiss else session::closeEditor,
            onApplyUnchanged = if (gridState != null && !isNewLayout &&
                layout.id != session.activeId
            ) {
                { session.selectEditingLayout()?.let(onApply) }
            } else {
                null
            },
            previewTransition = previewTransition,
            animateReveal = false,
            interactive = interactive,
            navigationHandlesBack = true,
        )
    }
    if (editActiveLayout) {
        if (editing != null && editorOrientation != null) {
            Editor(
                layout = editing,
                orientation = editorOrientation,
                interactive = activeScreen,
            )
        }
        return
    }

    BackHandler(
        enabled = activeScreen && editing == null,
        onBack = onDismiss,
    )

    @Composable
    fun LibraryActions() {
        LibraryDialogs()
        pages.firstOrNull { it.id == actionsLayoutId }?.let { layout ->
            LayoutActionsDialog(
                title = layout.displayName(),
                onDismissRequest = { actionsLayoutId = null },
                onSettings = if (gridState != null) {
                    null
                } else {
                    {
                        actionsLayoutId = null
                        settingsLayoutId = layout.id
                    }
                },
                onCopy = {
                    actionsLayoutId = null
                    openNewLayout(layout)
                },
                onCustomize = if (gridState == null &&
                    PlayerLayoutPresets.find(layout.id) == null
                ) {
                    {
                        actionsLayoutId = null
                        session.edit(
                            session.effectiveLayout(
                                layout,
                                preferences,
                            ),
                        )
                    }
                } else {
                    null
                },
                onDelete = if (onDelete != null && session.canDelete(layout.id)) {
                    {
                        actionsLayoutId = null
                        deleteLayoutId = layout.id
                    }
                } else {
                    null
                },
            )
        }

        pages.firstOrNull { it.id == settingsLayoutId }?.let { layout ->
            val settingsLayout = session.effectiveLayout(
                layout,
                preferences,
            )
            LayoutSettingsSheet(
                options = preferences.layoutOptions(settingsLayout.controls),
                onOptionsChange = { options ->
                    session.saveOptions(
                        settingsLayout,
                        options,
                    )?.let(onSave)
                },
                onDismiss = { settingsLayoutId = null },
            )
        }

        if (nameRequest) {
            NewLayoutDialog(
                layouts = pages,
                initialSourceId = initialCopySourceId,
                onDismissRequest = { nameRequest = false },
                onCustomize = { name, source ->
                    session.create(
                        name,
                        source?.let {
                            session.effectiveLayout(
                                it,
                                preferences,
                            )
                        },
                    )
                    nameRequest = false
                },
            )
        }
    }

    val previewPlayback = rememberLayoutPreviewPlayback()
    val preview: @Composable (SavedPlayerLayout) -> Unit = { layout ->
        val isActive = layout.id == session.activeId
        PlayerLayoutCardPreview(
            layout = session.effectiveLayout(
                layout,
                preferences,
            ),
            preferences = preferences,
            orientation = layoutOrientation ?: orientation,
            previewWidth = previewWindowWidth,
            title = if (isActive) previewTitle else stringResource(R.string.media_name),
            videoDecoderMode = previewDecoderMode.takeIf { isActive },
            playback = previewPlayback,
            progress = if (isActive) progressState else previewPlayback.progress,
            chapters = if (isActive) chaptersState else previewPlayback.chapters,
            isPipSupported = isPipSupported,
            isTv = isTv,
        )
    }

    @Composable
    fun Carousel(interactive: Boolean) {
        val pager = checkNotNull(carouselPager)
        LaunchedEffect(pages.size) {
            session.takeRequestedPage()?.let { pager.scrollToPage(it) }
        }
        val current = pages.getOrNull(pager.currentPage)
        val isCurrentLayoutInUse = current?.id == session.activeId
        val actionsEnabled = interactive && !pager.isScrollInProgress
        val landscape = orientation == BottomControlsOrientation.LANDSCAPE
        val verticalCarousel =
            !landscape && layoutOrientation == BottomControlsOrientation.LANDSCAPE
        val colors = MaterialTheme.colorScheme
        val layoutTitle: @Composable (Modifier) -> Unit = { titleModifier ->
            Crossfade(
                targetState = current?.displayName() ?: stringResource(R.string.new_player_layout),
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                modifier = titleModifier,
                label = "Layout name",
            ) { title ->
                Text(
                    text = title,
                    color = colors.primary,
                    style = nextTopAppBarTitleStyle,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val applyButton: @Composable (Modifier) -> Unit = { buttonModifier ->
            Button(
                modifier = buttonModifier.tvFocusRing(),
                shapes = actionShapes,
                enabled = actionsEnabled && current != null && !isCurrentLayoutInUse,
                onClick = { current?.let(onApply) },
            ) {
                LayoutActionLabel(
                    NextIcons.Check,
                    stringResource(
                        if (isCurrentLayoutInUse) R.string.player_layout_in_use else R.string.apply,
                    ),
                )
            }
        }
        val carousel: @Composable (Modifier) -> Unit = { modifier ->
            BoxWithConstraints(
                modifier = modifier,
                contentAlignment = Alignment.Center,
            ) {
                val frameThickness = PreviewBorderWidth * 2
                val maxPreviewHeight = (maxHeight - frameThickness).coerceAtLeast(0.dp)
                val previewWidthFraction = when {
                    verticalCarousel -> 0.92f
                    landscape -> 0.82f
                    else -> 0.74f
                }
                val cardWidth = minOf(
                    maxWidth * previewWidthFraction,
                    maxHeight * previewAspectRatio,
                    maxPreviewHeight * previewAspectRatio + frameThickness,
                ).coerceAtLeast(1.dp)
                val cardHeight = (cardWidth - frameThickness).coerceAtLeast(0.dp) /
                    previewAspectRatio + frameThickness
                val pageKey: (Int) -> String = { pages.getOrNull(it)?.id ?: "new-layout" }
                val previewPage: @Composable PagerScope.(Int) -> Unit = { index ->
                    val layout = pages.getOrNull(index)
                    val label = layout?.displayName() ?: stringResource(R.string.new_player_layout)
                    val pageOffset = abs(
                        pager.currentPage - index + pager.currentPageOffsetFraction,
                    ).coerceAtMost(1f)
                    val previewAlpha = 1f - 0.35f * pageOffset
                    val previewScale = 1f - 0.14f * pageOffset
                    val radius = 20.dp - 4.dp * pageOffset
                    val previewBackground = if (layout == null) {
                        colors.surfaceContainerHigh
                    } else {
                        Color.Black
                    }
                    val borderColor = lerp(
                        colors.primary,
                        colors.outlineVariant,
                        pageOffset,
                    )
                    val borderWidth = PreviewBorderWidth -
                        (PreviewBorderWidth - OffCenterPreviewBorderWidth) * pageOffset
                    val onCardClick: () -> Unit = {
                        scope.launch {
                            if (index != pager.currentPage ||
                                pager.currentPageOffsetFraction != 0f
                            ) {
                                pager.animateScrollToPage(index)
                            }
                            if (layout == null) {
                                openNewLayout()
                            } else {
                                actionsLayoutId = layout.id
                            }
                        }
                    }
                    LayoutPreviewFrame(
                        modifier = Modifier.width(cardWidth).graphicsLayer {
                            scaleX = previewScale
                            scaleY = previewScale
                            if (!landscape) alpha = previewAlpha
                        },
                        interaction = Modifier.tvFocusRing(
                            shape = RoundedCornerShape(radius),
                        ).clickable(
                            enabled = interactive,
                            onClick = onCardClick,
                        ).semantics { contentDescription = label },
                        aspectRatio = previewAspectRatio,
                        radius = radius,
                        borderWidth = borderWidth,
                        borderColor = if (landscape) {
                            borderColor.copy(alpha = previewAlpha)
                        } else {
                            borderColor
                        },
                        background = previewBackground,
                        contentAlpha = if (landscape) previewAlpha else 1f,
                    ) {
                        if (layout != null) preview(layout) else AddLayoutGlyph()
                    }
                }
                if (verticalCarousel) {
                    VerticalPager(
                        state = pager,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = activeScreen,
                        contentPadding = PaddingValues(
                            vertical = ((maxHeight - cardHeight) / 2).coerceAtLeast(0.dp),
                        ),
                        pageSpacing = PreviewPageSpacing,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        key = pageKey,
                        pageContent = previewPage,
                    )
                } else {
                    HorizontalPager(
                        state = pager,
                        modifier = Modifier.fillMaxWidth(),
                        userScrollEnabled = activeScreen,
                        contentPadding = PaddingValues(horizontal = (maxWidth - cardWidth) / 2),
                        pageSpacing = PreviewPageSpacing,
                        verticalAlignment = Alignment.CenterVertically,
                        key = pageKey,
                        pageContent = previewPage,
                    )
                }
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        colors.surfaceContainer,
                        colors.surface,
                    ),
                ),
            ),
        ) {
            Box(
                Modifier.matchParentSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                },
            )
            Column(
                modifier = Modifier.fillMaxSize()
                    .safeDrawingPadding()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (landscape) {
                        Arrangement.spacedBy(12.dp)
                    } else {
                        Arrangement.SpaceBetween
                    },
                ) {
                    FilledTonalButton(
                        modifier = Modifier.tvFocusRing(),
                        onClick = onDismiss,
                        enabled = interactive,
                        shapes = actionShapes,
                    ) {
                        LayoutActionLabel(
                            NextIcons.Close,
                            stringResource(R.string.exit),
                        )
                    }
                    if (landscape) {
                        layoutTitle(Modifier.weight(1f))
                    }
                    applyButton(Modifier)
                }
                if (!landscape) {
                    layoutTitle(Modifier.padding(horizontal = 16.dp))
                }
                carousel(Modifier.weight(1f).fillMaxWidth())
            }
        }
    }

    val destination = if (editing != null && editorOrientation != null) {
        LayoutStudioDestination.Editor(
            editing,
            editorOrientation,
        )
    } else {
        null
    }
    val backStack = listOfNotNull(
        LayoutStudioDestination.Library,
        destination,
    )
    SharedTransitionLayout(
        Modifier.fillMaxSize().then(
            if (gridState != null) {
                Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
            } else {
                Modifier
            },
        ),
    ) {
        val effects = if (gridState != null) {
            tween<Float>(durationMillis = 250)
        } else {
            MaterialTheme.motionScheme.fastEffectsSpec()
        }
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.fillMaxSize(),
            sharedTransitionScope = this,
            onBack = session::closeEditor,
            transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
            popTransitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
            predictivePopTransitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
            entryProvider = { route ->
                NavEntry(
                    route,
                    contentKey = route.contentKey,
                ) {
                    val interactive = activeScreen && route == backStack.last()
                    val visibility = LocalNavAnimatedContentScope.current
                    Box(
                        Modifier.fillMaxSize().then(
                            if (interactive) Modifier else Modifier.inactiveLayoutScreen(),
                        ),
                    ) {
                        when (route) {
                            is LayoutStudioDestination.Editor -> Editor(
                                layout = route.layout,
                                orientation = route.orientation,
                                previewTransition = if (gridState != null) {
                                    layoutPreviewTransition(
                                        route.layout.id,
                                        visibility,
                                    )
                                } else {
                                    null
                                },
                                interactive = interactive,
                            )

                            LayoutStudioDestination.Library -> {
                                if (interactive) LibraryActions()
                                if (gridScaffold != null && gridState != null) {
                                    LaunchedEffect(
                                        interactive && !isTransitionActive,
                                        pages.size,
                                    ) {
                                        if (interactive && !isTransitionActive) {
                                            session.takeRequestedPage()?.let {
                                                gridState.animateScrollToItem(it)
                                            }
                                        }
                                    }
                                    gridScaffold(
                                        layoutTopBarTransition(
                                            visibility,
                                            effects,
                                        ),
                                    ) { modifier, contentPadding ->
                                        PlayerLayoutGrid(
                                            state = gridState,
                                            modifier = modifier,
                                            contentPadding = contentPadding,
                                            layouts = pages,
                                            previewAspectRatio = previewAspectRatio,
                                            enabled = interactive,
                                            onEdit = { layout ->
                                                session.edit(
                                                    session.effectiveLayout(
                                                        layout,
                                                        preferences,
                                                    ),
                                                )
                                            },
                                            onOptions = { actionsLayoutId = it.id },
                                            onCreate = { openNewLayout() },
                                            preview = preview,
                                            previewTransition = { layout ->
                                                layoutPreviewTransition(
                                                    layout.id,
                                                    visibility,
                                                )
                                            },
                                        )
                                    }
                                } else {
                                    Carousel(interactive)
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}

private sealed interface LayoutStudioDestination {
    val contentKey: String

    data object Library : LayoutStudioDestination {
        override val contentKey = "layout-library"
    }

    data class Editor(val layout: SavedPlayerLayout, val orientation: BottomControlsOrientation) :
        LayoutStudioDestination {
        override val contentKey = "layout-editor/${layout.id}"
    }
}

private fun Modifier.inactiveLayoutScreen(): Modifier =
    clearAndSetSemantics { hideFromAccessibility() }
        .focusProperties { canFocus = false }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach {
                        it.consume()
                    }
                }
            }
        }

@Composable
private fun SharedTransitionScope.layoutPreviewTransition(
    layoutId: String,
    visibility: AnimatedVisibilityScope,
): ControlsPreviewTransition {
    val controlsFade = tween<Float>(durationMillis = 220)
    return ControlsPreviewTransition(
        // Render one opaque frame underneath the two sets of controls during the crossfade.
        frame = Modifier.sharedElement(
            sharedContentState = rememberSharedContentState(layoutId to "frame"),
            animatedVisibilityScope = visibility,
            boundsTransform = LayoutPreviewBoundsTransform,
        ),
        controls = Modifier.sharedBounds(
            sharedContentState = rememberSharedContentState(layoutId),
            animatedVisibilityScope = visibility,
            enter = fadeIn(controlsFade),
            exit = fadeOut(controlsFade),
            boundsTransform = LayoutPreviewBoundsTransform,
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
            zIndexInOverlay = 1f,
            clipInOverlayDuringTransition = OverlayClip(ControlsPreviewShape),
        ),
    )
}

// Shared previews draw in the overlay, above the grid's scaffold. Draw its top bar above them there.
// The overlay skips the destination's fade, so the bar has to fade itself.
private fun SharedTransitionScope.layoutTopBarTransition(
    visibility: AnimatedVisibilityScope,
    effects: FiniteAnimationSpec<Float>,
): Modifier = with(visibility) {
    Modifier.renderInSharedTransitionScopeOverlay(
        zIndexInOverlay = 2f,
        renderInOverlay = {
            isTransitionActive || transition.currentState != transition.targetState
        },
    ).animateEnterExit(
        enter = fadeIn(effects),
        exit = fadeOut(effects),
    )
}

@Composable
private fun PlayerLayoutGrid(
    state: LazyGridState,
    modifier: Modifier,
    contentPadding: PaddingValues,
    layouts: List<SavedPlayerLayout>,
    previewAspectRatio: Float,
    enabled: Boolean,
    onEdit: (SavedPlayerLayout) -> Unit,
    onOptions: (SavedPlayerLayout) -> Unit,
    onCreate: () -> Unit,
    preview: @Composable (SavedPlayerLayout) -> Unit,
    previewTransition: @Composable (SavedPlayerLayout) -> ControlsPreviewTransition,
) {
    val colors = MaterialTheme.colorScheme
    val maxCardWidth = GridPreviewMaxHeight * previewAspectRatio
    LazyVerticalGrid(
        columns = GridCells.Adaptive(if (previewAspectRatio > 1f) 248.dp else 136.dp),
        state = state,
        modifier = modifier,
        contentPadding = contentPadding + PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        userScrollEnabled = enabled,
    ) {
        items(
            count = layouts.size + 1,
            key = { layouts.getOrNull(it)?.id ?: "new-layout" },
        ) { index ->
            val layout = layouts.getOrNull(index)
            val label = layout?.displayName() ?: stringResource(R.string.new_player_layout)
            val optionsLabel = layout?.let {
                stringResource(
                    R.string.player_layout_options,
                    label,
                )
            }
            Box(contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .widthIn(max = maxCardWidth)
                        .fillMaxWidth()
                        .combinedClickable(
                            enabled = enabled,
                            role = Role.Button,
                            onClick = { if (layout == null) onCreate() else onEdit(layout) },
                            onLongClickLabel = optionsLabel,
                            onLongClick = layout?.let { { onOptions(it) } },
                        )
                        .semantics { contentDescription = label },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ControlsPreviewFrame(
                        modifier = Modifier.fillMaxWidth().aspectRatio(previewAspectRatio),
                        transition = layout?.let { previewTransition(it) },
                        background = if (layout ==
                            null
                        ) {
                            colors.surfaceContainerHigh
                        } else {
                            Color.Black
                        },
                    ) {
                        if (layout != null) {
                            preview(layout)
                        } else {
                            AddLayoutGlyph(size = 56.dp)
                        }
                    }
                    Text(
                        text = label,
                        modifier = Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LayoutPreviewFrame(
    modifier: Modifier,
    aspectRatio: Float,
    radius: Dp,
    borderWidth: Dp,
    borderColor: Color,
    background: Color,
    interaction: Modifier = Modifier,
    contentAlpha: Float = 1f,
    content: @Composable () -> Unit,
) {
    val cardShape = RoundedCornerShape(radius)
    Surface(
        modifier = modifier.clip(cardShape)
            .drawPreviewBorder(
                color = borderColor,
                radius = radius,
                width = borderWidth,
            )
            .then(interaction),
        shape = cardShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(
            Modifier.padding(PreviewBorderWidth)
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .clip(RoundedCornerShape(radius - PreviewBorderWidth)),
        ) {
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer { alpha = contentAlpha }
                    .background(background),
                contentAlignment = Alignment.Center,
            ) {
                content()
            }
        }
    }
}

@Composable
private fun AddLayoutGlyph(size: Dp = 72.dp) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = colors.tertiaryContainer,
        contentColor = colors.onTertiaryContainer,
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NextIcons.Add,
                contentDescription = null,
                modifier = Modifier.size(size * (4f / 9f)),
            )
        }
    }
}

@Composable
private fun LayoutActionsDialog(
    title: String,
    onDismissRequest: () -> Unit,
    onSettings: (() -> Unit)?,
    onCopy: () -> Unit,
    onCustomize: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    NextDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onSettings != null) {
                    SelectionSheetAction(
                        icon = NextIcons.Settings,
                        label = stringResource(R.string.settings),
                        onClick = onSettings,
                        isFirstItem = true,
                    )
                }
                SelectionSheetAction(
                    icon = NextIcons.Copy,
                    label = stringResource(R.string.copy_player_layout_action),
                    onClick = onCopy,
                    isFirstItem = onSettings == null,
                    isLastItem = onCustomize == null && onDelete == null,
                )
                if (onCustomize != null) {
                    SelectionSheetAction(
                        icon = NextIcons.CustomizeLayout,
                        label = stringResource(R.string.customize_layout),
                        onClick = onCustomize,
                        isLastItem = onDelete == null,
                    )
                }
                if (onDelete != null) {
                    SelectionSheetAction(
                        icon = NextIcons.Delete,
                        label = stringResource(R.string.delete_player_layout),
                        onClick = onDelete,
                        destructive = true,
                        isLastItem = true,
                    )
                }
            }
        },
    )
}

@Composable
private fun SaveLayoutCopyDialog(
    suggestedName: String,
    onDismissRequest: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(suggestedName) }
    val shapes = ButtonDefaults.shapes()
    NextDialog(
        title = stringResource(R.string.new_player_layout),
        onDismissRequest = onDismissRequest,
        content = {
            NextOutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.player_layout_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
            )
        },
        dismissButton = {
            FilledTonalButton(
                onClick = onDismissRequest,
                shapes = shapes,
            ) {
                Text(stringResource(R.string.cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name) },
                enabled = name.isNotBlank(),
                shapes = shapes,
            ) {
                Text(stringResource(R.string.save))
            }
        },
    )
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewLayoutDialog(
    layouts: List<SavedPlayerLayout>,
    initialSourceId: String?,
    onDismissRequest: () -> Unit,
    onCustomize: (String, SavedPlayerLayout?) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var sourceId by rememberSaveable(initialSourceId) { mutableStateOf(initialSourceId) }
    var expanded by remember { mutableStateOf(false) }
    val source = layouts.firstOrNull { it.id == sourceId }
    val blankLabel = stringResource(R.string.player_layout_blank)
    val shapes = ButtonDefaults.shapes()
    NextDialog(
        title = stringResource(R.string.new_player_layout),
        onDismissRequest = onDismissRequest,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NextOutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.player_layout_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                )
                val choices: @Composable () -> Unit = {
                    DropdownMenuItem(
                        text = { Text(blankLabel) },
                        onClick = {
                            sourceId = null
                            expanded = false
                        },
                        modifier = Modifier.tvFocusRing(),
                    )
                    layouts.forEach { layout ->
                        DropdownMenuItem(
                            text = { Text(layout.displayName()) },
                            onClick = {
                                sourceId = layout.id
                                expanded = false
                            },
                            modifier = Modifier.tvFocusRing(),
                        )
                    }
                }
                if (LocalContext.current.isTelevision) {
                    Box(Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { expanded = true },
                            modifier = Modifier.fillMaxWidth().tvFocusRing(),
                        ) {
                            Text(stringResource(R.string.player_layout_copy_from))
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = source?.displayName() ?: blankLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                        ) { choices() }
                    }
                } else {
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                    ) {
                        OutlinedTextField(
                            value = source?.displayName() ?: blankLabel,
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            label = { Text(stringResource(R.string.player_layout_copy_from)) },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                            shape = MaterialTheme.shapes.large,
                        )
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                        ) { choices() }
                    }
                }
            }
        },
        dismissButton = {
            FilledTonalButton(
                onClick = onDismissRequest,
                shapes = shapes,
            ) { Text(stringResource(R.string.cancel)) }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCustomize(
                        name,
                        source,
                    )
                },
                shapes = shapes,
                enabled = name.isNotBlank(),
            ) { Text(stringResource(R.string.customize_layout)) }
        },
    )
}

private fun Modifier.drawPreviewBorder(color: Color, radius: Dp, width: Dp): Modifier = drawBehind {
    val strokeWidth = width.toPx()
    val inset = PreviewBorderWidth.roundToPx() - strokeWidth / 2
    if (size.minDimension <= inset * 2) return@drawBehind
    drawRoundRect(
        color = color,
        topLeft = Offset(
            inset,
            inset,
        ),
        size = Size(
            size.width - inset * 2,
            size.height - inset * 2,
        ),
        cornerRadius = CornerRadius((radius.toPx() - inset).coerceAtLeast(0f)),
        style = Stroke(strokeWidth),
    )
}

@Composable
private fun LayoutActionLabel(icon: ImageVector, text: String) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(ButtonDefaults.IconSize),
    )
    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
    Text(text)
}

@Composable
private fun SavedPlayerLayout.displayName(): String = when (id) {
    PlayerLayoutPresets.YouTube -> stringResource(R.string.player_layout_youtube)
    PlayerLayoutPresets.Mx -> stringResource(R.string.player_layout_mx)
    PlayerLayoutPresets.Legacy -> stringResource(R.string.player_layout_previous)
    PlayerLayoutPresets.LegacyCentered -> stringResource(R.string.player_layout_previous_centered)
    else -> name
}

@androidx.annotation.OptIn(UnstableApi::class)
private class LayoutPreviewPlayback(
    val player: Player,
    val visibility: ControlsVisibilityState,
    val progress: ProgressStateWithTickInterval,
    val chapters: ChaptersState,
    val seek: SeekGestureState,
    val zoom: VideoZoomAndContentScaleState,
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun rememberLayoutPreviewPlayback(): LayoutPreviewPlayback {
    val player = rememberPreviewPlayer()
    val scope = rememberCoroutineScope()
    val visibility = remember(
        player,
        scope,
    ) {
        ControlsVisibilityState(
            player,
            Duration.INFINITE,
            scope,
            initiallyVisible = true,
        )
    }
    val progress = rememberVisiblePlaybackProgress(
        player,
        visible = false,
    )
    val chapters = rememberChaptersState(
        player,
        progress,
    )
    val seek = remember(player) { SeekGestureState(player) }
    val zoom = rememberVideoZoomAndContentScaleState(
        player,
        initialContentScale = VideoContentScale.BEST_FIT,
        enableZoomGesture = false,
        enablePanGesture = false,
    )
    return remember(
        player,
        visibility,
        progress,
        chapters,
        seek,
        zoom,
    ) {
        LayoutPreviewPlayback(
            player,
            visibility,
            progress,
            chapters,
            seek,
            zoom,
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun PlayerLayoutCardPreview(
    layout: SavedPlayerLayout,
    preferences: PlayerPreferences,
    orientation: BottomControlsOrientation,
    previewWidth: Dp,
    title: String,
    videoDecoderMode: DecoderMode?,
    playback: LayoutPreviewPlayback,
    progress: ProgressStateWithTickInterval,
    chapters: ChaptersState,
    isPipSupported: Boolean,
    isTv: Boolean,
) {
    val hasChapters = chapters.chapters.isNotEmpty()
    val layoutOptions = preferences.layoutOptions(layout.controls)
    val statusBarHeight = previewStatusBarHeight()
    val previewCutout = previewCutoutInsets(
        orientation,
        layoutOptions.avoidControlsDisplayCutout,
    )
    val controls = remember(
        layout,
        orientation,
        isPipSupported,
        isTv,
        hasChapters,
    ) {
        PlayerBottomControlActions(
            layout = layout.controls.bottomControls(orientation),
            isPipSupported = isPipSupported,
            hasChapters = hasChapters,
            isTv = isTv,
            seekbarLayout = layout.controls.seekbarLayout,
        )
    }
    Box(
        Modifier.fillMaxSize().clearAndSetSemantics {}
            .focusProperties { onEnter = { cancelFocusChange() } }
            .focusGroup(),
    ) {
        Layout(
            content = {
                CompositionLocalProvider(
                    LocalControlsVisibilityState provides playback.visibility,
                    LocalPlayerControlBackground provides layoutOptions.controlBackground,
                    LocalPlayerPreviewWidth provides previewWidth,
                ) {
                    PlayerControlsPreview(
                        showSystemBars = layoutOptions.showSystemBarsWithControls,
                        statusBarHeight = statusBarHeight,
                        modifier = Modifier.fillMaxSize(),
                        additionalInsets = previewCutout,
                    ) {
                        PlayerControls(
                            player = playback.player,
                            title = title,
                            playerPreferences = preferences,
                            orientation = orientation,
                            seekbarStyle = layout.controls.seekbarStyle,
                            videoDecoderMode = videoDecoderMode,
                            inlineActionCount = inlineTopActionCount(previewWidth),
                            controlsVisibilityState = playback.visibility,
                            seekGestureState = playback.seek,
                            videoZoomAndContentScaleState = playback.zoom,
                            progressState = progress,
                            chaptersState = chapters,
                            showPlayPause = true,
                            onShowOverlay = {},
                            onBackClick = {},
                            onToggleTimeDisplay = {},
                            bottomControlActions = controls,
                            controlButton = playerControlButtons(
                                player = playback.player,
                                videoDecoderMode = videoDecoderMode,
                                controlsVisibilityState = playback.visibility,
                                videoZoomAndContentScaleState = playback.zoom,
                                onPictureInPictureClick = {},
                                onPlayInBackgroundClick = {},
                                onShowOverlay = {},
                            ),
                        )
                    }
                }
            },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            if (width == 0 || height == 0) {
                return@Layout layout(
                    width,
                    height,
                ) {}
            }
            val virtualWidth = previewWidth.roundToPx()
            val scale = width.toFloat() / virtualWidth
            val virtualHeight = (height / scale).roundToInt()
            val child = measurables.single().measure(
                Constraints.fixed(
                    virtualWidth,
                    virtualHeight,
                ),
            )
            layout(
                width,
                height,
            ) {
                child.placeWithLayer(
                    0,
                    0,
                ) {
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                        0f,
                        0f,
                    )
                    scaleX = scale
                    scaleY = scale
                }
            }
        }
        // Keep the live preview decorative so the card owns all interactions.
        Box(
            Modifier.matchParentSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent()
                }
            },
        )
    }
}
