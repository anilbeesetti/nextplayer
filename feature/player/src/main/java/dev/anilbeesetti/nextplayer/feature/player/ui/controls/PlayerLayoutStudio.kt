package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerScope
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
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
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionSheetAction
import dev.anilbeesetti.nextplayer.core.ui.components.TopAppBarActionStyle
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.nextTopAppBarTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.LocalControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls
import dev.anilbeesetti.nextplayer.feature.player.PlayerControls
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.state.ChaptersState
import dev.anilbeesetti.nextplayer.feature.player.state.ControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.state.LayoutStudioOrientationEffect
import dev.anilbeesetti.nextplayer.feature.player.state.PlayerLayoutSession
import dev.anilbeesetti.nextplayer.feature.player.state.PlayerSystemBarsEffect
import dev.anilbeesetti.nextplayer.feature.player.state.SeekGestureState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberChaptersState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVideoZoomAndContentScaleState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVisiblePlaybackProgress
import dev.anilbeesetti.nextplayer.feature.player.ui.preview.rememberPreviewPlayer
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val PreviewNavigationBarHeight = 24.dp
private val PreviewBorderWidth = 4.dp
private val OffCenterPreviewBorderWidth = 2.dp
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
    var copyEdit by rememberSaveable(stateSaver = CopyEditSaver) {
        mutableStateOf<BottomControlsEdit?>(null)
    }
    val pages = session.pages
    val pager = rememberPagerState(
        initialPage = pages.indexOfFirst { it.id == session.activeId }.coerceAtLeast(0),
        pageCount = { session.pages.size + 1 },
    )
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
    val editorOrientation = if (editing !=
        null
    ) {
        rememberSaveable(editing.id) { layoutOrientation ?: orientation }
    } else {
        null
    }
    if (activeScreen) {
        LayoutStudioOrientationEffect(
            editorOrientation,
            overridePlaybackOrientation = editActiveLayout,
        )
    }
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
    if (editing != null && editorOrientation != null) {
        val copyOnApply = editActiveLayout && PlayerLayoutPresets.find(editing.id) != null
        copyEdit?.let { edit ->
            val resources = LocalContext.current.resources
            val originalName = editing.displayName()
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
                    session.editedLayout(
                        edit,
                        copyName = name,
                    )?.let(onApply)
                    copyEdit = null
                },
            )
        }
        PlayerControlsEditor(
            layout = editing.controls.bottomControls(editorOrientation),
            orientation = editorOrientation,
            progressState = progressState,
            chaptersState = chaptersState,
            showRemainingTime = preferences.showRemainingTime,
            showRemainingTimeAtEnd = preferences.showRemainingTimeAtEnd,
            seekbarLayout = editing.controls.seekbarLayout,
            seekbarStyle = editing.controls.seekbarStyle,
            options = preferences.layoutOptions(editing.controls),
            systemBarsEffect = { showBars ->
                if (activeScreen) {
                    PlayerSystemBarsEffect(
                        showBars = showBars,
                        restoreOnDispose = !editActiveLayout,
                    )
                }
            },
            allowUnchangedApply = session.canSaveUneditedLayout(),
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
                } else {
                    session.save(edit)?.let(onSave)
                }
            },
            onDismiss = if (editActiveLayout) onDismiss else session::closeEditor,
        )
        return
    }
    if (editActiveLayout) return

    LaunchedEffect(
        editing,
        pages.size,
    ) {
        session.takeRequestedPage()?.let { pager.scrollToPage(it) }
    }
    BackHandler(
        enabled = activeScreen,
        onBack = onDismiss,
    )

    pages.firstOrNull { it.id == actionsLayoutId }?.let { layout ->
        LayoutActionsDialog(
            title = layout.displayName(),
            onDismissRequest = { actionsLayoutId = null },
            onSettings = {
                actionsLayoutId = null
                settingsLayoutId = layout.id
            },
            onCopy = {
                actionsLayoutId = null
                openNewLayout(layout)
            },
            onCustomize = if (PlayerLayoutPresets.find(layout.id) == null) {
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

    val current = pages.getOrNull(pager.currentPage)
    val isCurrentLayoutInUse = current?.id == session.activeId
    val actionsEnabled = activeScreen && !pager.isScrollInProgress
    val landscape = orientation == BottomControlsOrientation.LANDSCAPE
    val portraitPicker = layoutOrientation == BottomControlsOrientation.PORTRAIT &&
        !editActiveLayout
    val verticalCarousel = !landscape && layoutOrientation == BottomControlsOrientation.LANDSCAPE
    val colors = MaterialTheme.colorScheme
    val captionStyle = MaterialTheme.typography.titleMedium
    val captionHeight = with(LocalDensity.current) {
        captionStyle.lineHeight.toDp().coerceAtLeast(20.dp) + 16.dp
    }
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
            modifier = buttonModifier,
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
    val screenBackground = if (portraitPicker) {
        Modifier.background(colors.surface)
    } else {
        Modifier.background(
            Brush.verticalGradient(
                listOf(
                    colors.surfaceContainer,
                    colors.surface,
                ),
            ),
        )
    }
    Box(
        Modifier.fillMaxSize().then(screenBackground),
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
                if (portraitPicker) {
                    NextTopAppBarAction(
                        onClick = onDismiss,
                        enabled = activeScreen,
                        style = TopAppBarActionStyle.TONAL,
                    ) {
                        Icon(
                            imageVector = NextIcons.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_up),
                        )
                    }
                    if (landscape) {
                        Text(
                            text = stringResource(R.string.portrait_player_layout),
                            modifier = Modifier.weight(1f).semantics { heading() },
                            color = colors.onSurface,
                            style = nextTopAppBarTitleStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        applyButton(Modifier)
                    }
                } else {
                    FilledTonalButton(
                        onClick = onDismiss,
                        enabled = activeScreen,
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
            }
            if (!landscape) {
                if (portraitPicker) {
                    Text(
                        text = stringResource(R.string.portrait_player_layout),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                            .semantics { heading() },
                        color = colors.onSurface,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                } else {
                    layoutTitle(Modifier.padding(horizontal = 16.dp))
                }
            }
            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val frameThickness = PreviewBorderWidth * 2
                val availableHeight = if (portraitPicker) {
                    maxHeight - captionHeight
                } else {
                    maxHeight
                }
                val maxPreviewHeight = (availableHeight - frameThickness).coerceAtLeast(0.dp)
                val previewWidthFraction = when {
                    verticalCarousel -> 0.92f
                    portraitPicker -> 0.68f
                    landscape -> 0.82f
                    else -> 0.74f
                }
                val cardWidth = minOf(
                    maxWidth * previewWidthFraction,
                    availableHeight.coerceAtLeast(0.dp) * previewAspectRatio,
                    maxPreviewHeight * previewAspectRatio + frameThickness,
                )
                val pageKey: (Int) -> String = { pages.getOrNull(it)?.id ?: "new-layout" }
                val previewPage: @Composable PagerScope.(Int) -> Unit = { index ->
                    val layout = pages.getOrNull(index)
                    val label = layout?.displayName() ?: stringResource(R.string.new_player_layout)
                    val isCurrent = index == pager.currentPage
                    val pageOffset = abs(
                        pager.currentPage - index + pager.currentPageOffsetFraction,
                    ).coerceAtMost(1f)
                    val previewAlpha = 1f - 0.35f * pageOffset
                    val radius = 20.dp - 4.dp * pageOffset
                    val cardShape = RoundedCornerShape(radius)
                    val previewShape = RoundedCornerShape(radius - PreviewBorderWidth)
                    val previewBackground = if (layout == null) {
                        colors.surfaceContainerHigh
                    } else {
                        Color.Black
                    }
                    val isActive = layout?.id == session.activeId
                    val borderColor = if (portraitPicker) {
                        if (isActive) colors.primary else colors.outlineVariant
                    } else {
                        lerp(
                            colors.primary,
                            colors.outlineVariant,
                            pageOffset,
                        )
                    }
                    val borderWidth = PreviewBorderWidth -
                        (PreviewBorderWidth - OffCenterPreviewBorderWidth) * pageOffset
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            modifier = Modifier
                                .width(cardWidth)
                                .graphicsLayer {
                                    scaleX = 1f - 0.14f * pageOffset
                                    scaleY = scaleX
                                    if (!landscape) alpha = previewAlpha
                                }
                                .clip(cardShape)
                                .drawPreviewBorder(
                                    color = if (landscape) {
                                        borderColor.copy(
                                            alpha = previewAlpha,
                                        )
                                    } else {
                                        borderColor
                                    },
                                    radius = radius,
                                    width = borderWidth,
                                )
                                .clickable(enabled = activeScreen) {
                                    scope.launch {
                                        if (!isCurrent || pager.currentPageOffsetFraction != 0f) {
                                            pager.animateScrollToPage(index)
                                        }
                                        if (layout == null) {
                                            openNewLayout()
                                        } else {
                                            actionsLayoutId = layout.id
                                        }
                                    }
                                }
                                .semantics {
                                    contentDescription = label
                                    if (portraitPicker && layout != null) selected = isActive
                                },
                            shape = cardShape,
                            color = Color.Transparent,
                            contentColor = colors.onSurface,
                        ) {
                            Box(
                                Modifier.padding(PreviewBorderWidth)
                                    .fillMaxWidth()
                                    .aspectRatio(previewAspectRatio)
                                    .clip(previewShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier.matchParentSize()
                                        .graphicsLayer { if (landscape) alpha = previewAlpha }
                                        .background(previewBackground),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (layout != null) {
                                        PlayerLayoutCardPreview(
                                            layout = session.effectiveLayout(
                                                layout,
                                                preferences,
                                            ),
                                            preferences = preferences,
                                            orientation = layoutOrientation ?: orientation,
                                            previewWidth = previewWindowWidth,
                                            title = if (isActive) {
                                                previewTitle
                                            } else {
                                                stringResource(
                                                    R.string.media_name,
                                                )
                                            },
                                            videoDecoderMode = previewDecoderMode.takeIf {
                                                isActive
                                            },
                                            activeProgress = progressState.takeIf { isActive },
                                            activeChapters = chaptersState.takeIf { isActive },
                                            isPipSupported = isPipSupported,
                                            isTv = isTv,
                                        )
                                    } else {
                                        Box(contentAlignment = Alignment.Center) {
                                            Surface(
                                                shape = CircleShape,
                                                color = colors.tertiaryContainer,
                                                contentColor = colors.onTertiaryContainer,
                                            ) {
                                                Box(
                                                    Modifier.size(72.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = NextIcons.Add,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(32.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (portraitPicker) {
                            LayoutPreviewCaption(
                                label = label,
                                width = cardWidth,
                                height = captionHeight,
                                isActive = isActive,
                                isNewLayout = layout == null,
                            )
                        }
                    }
                }
                if (verticalCarousel) {
                    val cardHeight = (cardWidth - frameThickness).coerceAtLeast(0.dp) /
                        previewAspectRatio + frameThickness
                    VerticalPager(
                        state = pager,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = activeScreen,
                        contentPadding = PaddingValues(
                            vertical = ((maxHeight - cardHeight) / 2).coerceAtLeast(0.dp),
                        ),
                        pageSpacing = 12.dp,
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
                        pageSpacing = 12.dp,
                        verticalAlignment = Alignment.CenterVertically,
                        key = pageKey,
                        pageContent = previewPage,
                    )
                }
            }
            if (portraitPicker && !landscape) {
                applyButton(
                    Modifier.fillMaxWidth().padding(
                        horizontal = 24.dp,
                        vertical = 8.dp,
                    ),
                )
            }
        }
    }
}

@Composable
private fun LayoutPreviewCaption(
    label: String,
    width: Dp,
    height: Dp,
    isActive: Boolean,
    isNewLayout: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.width(width)
            .height(height)
            .padding(top = 8.dp)
            .semantics { hideFromAccessibility() },
        horizontalArrangement = Arrangement.spacedBy(
            8.dp,
            Alignment.CenterHorizontally,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!isNewLayout) {
            if (isActive) {
                Box(
                    modifier = Modifier.size(20.dp).background(
                        colors.primary,
                        CircleShape,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = NextIcons.Check,
                        contentDescription = null,
                        tint = colors.onPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            } else {
                Box(
                    Modifier.size(20.dp).border(
                        2.dp,
                        colors.outline,
                        CircleShape,
                    ),
                )
            }
        }
        Text(
            text = label,
            color = if (isActive) colors.primary else colors.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LayoutActionsDialog(
    title: String,
    onDismissRequest: () -> Unit,
    onSettings: () -> Unit,
    onCopy: () -> Unit,
    onCustomize: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    NextDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SelectionSheetAction(
                    icon = NextIcons.Settings,
                    label = stringResource(R.string.settings),
                    onClick = onSettings,
                    isFirstItem = true,
                )
                SelectionSheetAction(
                    icon = NextIcons.Copy,
                    label = stringResource(R.string.copy_player_layout_action),
                    onClick = onCopy,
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
                    ) {
                        DropdownMenuItem(
                            text = { Text(blankLabel) },
                            onClick = {
                                sourceId = null
                                expanded = false
                            },
                        )
                        layouts.forEach { layout ->
                            DropdownMenuItem(
                                text = { Text(layout.displayName()) },
                                onClick = {
                                    sourceId = layout.id
                                    expanded = false
                                },
                            )
                        }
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
@Composable
private fun PlayerLayoutCardPreview(
    layout: SavedPlayerLayout,
    preferences: PlayerPreferences,
    orientation: BottomControlsOrientation,
    previewWidth: Dp,
    title: String,
    videoDecoderMode: DecoderMode?,
    activeProgress: ProgressStateWithTickInterval?,
    activeChapters: ChaptersState?,
    isPipSupported: Boolean,
    isTv: Boolean,
) {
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
    val progress = activeProgress ?: rememberVisiblePlaybackProgress(
        player,
        visible = false,
    )
    val chapters = activeChapters ?: rememberChaptersState(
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
    val hasChapters = chapters.chapters.isNotEmpty()
    val layoutOptions = preferences.layoutOptions(layout.controls)
    val density = LocalDensity.current

    @OptIn(ExperimentalLayoutApi::class)
    val statusBarInsets = WindowInsets.statusBarsIgnoringVisibility
    val statusBarHeight = with(density) { statusBarInsets.getTop(this).toDp() }
    // The preview draws its own system bars and has no physical display cutout.
    val previewInsets = WindowInsets(
        top = if (layoutOptions.showSystemBarsWithControls) statusBarHeight else 0.dp,
        bottom = if (layoutOptions.showSystemBarsWithControls) PreviewNavigationBarHeight else 0.dp,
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
    Box(Modifier.fillMaxSize().clearAndSetSemantics {}) {
        Layout(
            content = {
                CompositionLocalProvider(
                    LocalControlsVisibilityState provides visibility,
                    LocalUseMaterialYouControls provides layoutOptions.useMaterialYouControls,
                    LocalPlayerControlsInsetsOverride provides previewInsets,
                ) {
                    Box(Modifier.fillMaxSize()) {
                        PlayerControls(
                            player = player,
                            title = title,
                            playerPreferences = preferences,
                            orientation = orientation,
                            seekbarStyle = layout.controls.seekbarStyle,
                            videoDecoderMode = videoDecoderMode,
                            inlineActionCount = inlineTopActionCount(previewWidth),
                            controlsVisibilityState = visibility,
                            seekGestureState = seek,
                            videoZoomAndContentScaleState = zoom,
                            progressState = progress,
                            chaptersState = chapters,
                            showPlayPause = true,
                            onShowOverlay = {},
                            onBackClick = {},
                            onToggleTimeDisplay = {},
                            bottomControlActions = controls,
                            controlButton = playerControlButtons(
                                player = player,
                                videoDecoderMode = videoDecoderMode,
                                controlsVisibilityState = visibility,
                                videoZoomAndContentScaleState = zoom,
                                onPictureInPictureClick = {},
                                onPlayInBackgroundClick = {},
                                onShowOverlay = {},
                            ),
                        )
                        if (layoutOptions.showSystemBarsWithControls) {
                            PreviewStatusBar(
                                height = statusBarHeight,
                                modifier = Modifier.align(Alignment.TopCenter),
                            )
                            PreviewNavigationBar(Modifier.align(Alignment.BottomCenter))
                        }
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
        // Keep the live preview decorative so the pager owns all card interactions.
        Box(
            Modifier.matchParentSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent()
                }
            },
        )
    }
}

@Composable
private fun PreviewStatusBar(height: Dp, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth()
            .height(height)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "9:41",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (icon in listOf(
                Icons.Filled.SignalCellularAlt,
                Icons.Filled.Wifi,
                Icons.Filled.BatteryFull,
            )) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun PreviewNavigationBar(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().height(PreviewNavigationBarHeight),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(
                width = 108.dp,
                height = 3.dp,
            ).background(
                Color.White,
                CircleShape,
            ),
        )
    }
}
