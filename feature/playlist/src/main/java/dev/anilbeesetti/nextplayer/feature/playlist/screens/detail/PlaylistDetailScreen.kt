package dev.anilbeesetti.nextplayer.feature.playlist.screens.detail

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TwoRowsTopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.request.ImageRequest
import coil3.request.crossfade
import dev.anilbeesetti.nextplayer.core.common.Utils
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.model.Playlist
import dev.anilbeesetti.nextplayer.core.model.PlaylistItem
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.CapturePlaylistShortcutArtwork
import dev.anilbeesetti.nextplayer.core.ui.components.DragSelection
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog
import dev.anilbeesetti.nextplayer.core.ui.components.MediaListItemSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.MediaSelectionOverlay
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarHorizontalPadding
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistArtworkImage
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistOverviewArtworkSize
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistReorderHandle
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistThumbnailImage
import dev.anilbeesetti.nextplayer.core.ui.components.SortSheet
import dev.anilbeesetti.nextplayer.core.ui.components.TopAppBarActionStyle
import dev.anilbeesetti.nextplayer.core.ui.components.VideoTitle
import dev.anilbeesetti.nextplayer.core.ui.components.mediaListItemShapes
import dev.anilbeesetti.nextplayer.core.ui.components.nextTopAppBarTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.components.rememberScrollToTopOnSort
import dev.anilbeesetti.nextplayer.core.ui.components.rememberTvListFocusRequester
import dev.anilbeesetti.nextplayer.core.ui.components.selectableMediaListColors
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.listActionLabelStyle
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListDescriptionStyle
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListTitleStyle
import java.text.DateFormat
import java.util.Date
import sh.calvin.reorderable.DragGestureDetector
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private val playlistDescriptionStyle: TextStyle
    @Composable get() = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp)

@Composable
fun PlaylistDetailScreen(
    viewModel: PlaylistDetailViewModel,
    onAddToHomeScreen: ((PlaylistSummary, Bitmap?) -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val videosToAdd by viewModel.videosToAdd.collectAsStateWithLifecycle()

    PlaylistDetailScreenContent(
        state = state,
        videosToAdd = videosToAdd,
        onAddToHomeScreen = onAddToHomeScreen,
        onAction = viewModel::onAction,
        readSelectedIds = viewModel::selectedItemIds,
    )
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
internal fun PlaylistDetailScreenContent(
    state: PlaylistDetailUiState,
    videosToAdd: List<Video> = emptyList(),
    onAddToHomeScreen: ((PlaylistSummary, Bitmap?) -> Unit)? = null,
    onAction: (PlaylistDetailUiAction) -> Unit = {},
    readSelectedIds: () -> Set<Long> = { state.selectedItemIds },
) {
    val isTv = LocalContext.current.isTelevision
    val playlist = (state.playlistDataState as? DataState.Success)?.value
    var showSortSheet by rememberSaveable(playlist?.id) { mutableStateOf(false) }
    val coverUris = state.coverUris
    val sortedItems = state.sortedItems ?: playlist?.items.orEmpty()
    val playbackStart = state.playbackStart
    val isReordering = state.isReordering &&
        playlist?.type == PlaylistType.LOCAL &&
        !isTv
    val isRemoving = state.isRemoving
    val isSelecting = state.selectedItemIds.isNotEmpty()
    var showPlaylistActions by rememberSaveable(playlist?.id) { mutableStateOf(false) }
    var pendingShortcut by remember(playlist?.id) { mutableStateOf<PlaylistSummary?>(null) }
    var showDiscardRemovalsDialog by rememberSaveable(playlist?.id) { mutableStateOf(false) }
    val isEditing = isReordering || isRemoving
    val useCompactHeader = state.isSearching || isEditing
    // Give the IME its edit back immediately while the ViewModel filters the rows.
    var searchInput by rememberSaveable(state.isSearching) { mutableStateOf(state.searchQuery) }
    val listState = rememberLazyListState()
    val scrollToTopOnSort = key(playlist?.id) {
        rememberScrollToTopOnSort(
            appliedSort = state.sort,
            state = listState,
        )
    }

    fun changeSort(sort: Sort) {
        scrollToTopOnSort(sort)
        onAction(PlaylistDetailUiAction.ChangeSort(sort))
    }

    val showOverview = playlist != null && !isTv
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val exitEditing: () -> Unit = {
        if (isRemoving) {
            if (!state.updateActionState.isRunning) {
                if (state.pendingRemovalUris.isEmpty()) {
                    onAction(PlaylistDetailUiAction.DiscardVideoRemovals)
                } else {
                    showDiscardRemovalsDialog = true
                }
            }
        } else {
            onAction(
                PlaylistDetailUiAction.OnFinishReorderingClick,
            )
        }
    }
    val searchFocusRequester = remember { FocusRequester() }
    val contentFocusRequester = rememberTvListFocusRequester()
    val keyboardController = LocalSoftwareKeyboardController.current
    val exitSearch: () -> Unit = {
        onAction(PlaylistDetailUiAction.OnCloseSearchClick)
        keyboardController?.hide()
    }

    LaunchedEffect(state.isSearching) {
        if (state.isSearching) searchFocusRequester.requestFocus()
    }
    LaunchedEffect(
        key1 = isTv,
        state.isReordering,
    ) {
        if (isTv && state.isReordering) {
            onAction(PlaylistDetailUiAction.OnFinishReorderingClick)
        }
    }
    BackHandler(
        enabled = state.isSearching,
        onBack = exitSearch,
    )

    BackHandler(
        enabled = isEditing,
        onBack = exitEditing,
    )

    BackHandler(enabled = isSelecting) {
        onAction(PlaylistDetailUiAction.ClearSelection)
    }
    LaunchedEffect(isSelecting) {
        if (isSelecting) keyboardController?.hide()
    }

    val navigationIcon: @Composable () -> Unit = {
        FilledTonalIconButton(
            onClick = {
                when {
                    isSelecting -> onAction(PlaylistDetailUiAction.ClearSelection)
                    state.isSearching -> exitSearch()
                    isEditing -> exitEditing()
                    else -> onAction(PlaylistDetailUiAction.OnNavigateUpClick)
                }
            },
            modifier = Modifier.tvFocusRing(),
        ) {
            Icon(
                imageVector = NextIcons.ArrowBack,
                contentDescription = stringResource(R.string.navigate_up),
            )
        }
    }
    val topBarActions: @Composable RowScope.() -> Unit = {
        if (isEditing) {
            NextTopAppBarAction(
                onClick = {
                    if (isRemoving) {
                        onAction(PlaylistDetailUiAction.SaveVideoRemovals)
                    } else {
                        exitEditing()
                    }
                },
                enabled = !isSelecting && !state.updateActionState.isRunning,
                style = TopAppBarActionStyle.TONAL,
                modifier = Modifier.tvFocusRing(),
            ) {
                Icon(
                    imageVector = NextIcons.Check,
                    contentDescription = if (isReordering) {
                        stringResource(R.string.finish_reordering)
                    } else {
                        stringResource(R.string.done)
                    },
                )
            }
        } else {
            if (isTv && playlist?.type == PlaylistType.LOCAL &&
                playlist?.items.orEmpty().isNotEmpty()
            ) {
                NextTopAppBarAction(
                    onClick = { onAction(PlaylistDetailUiAction.EnterRemoveMode) },
                    enabled = !isSelecting && !state.updateActionState.isRunning,
                    style = TopAppBarActionStyle.PLAIN,
                    modifier = Modifier.tvFocusRing(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RemoveCircleOutline,
                        contentDescription = stringResource(R.string.remove),
                    )
                }
            }
            if (playlist?.type != null && playlist.type != PlaylistType.LOCAL) {
                if (state.isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(12.dp)
                            .size(24.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    NextTopAppBarAction(
                        onClick = { onAction(PlaylistDetailUiAction.Refresh) },
                        enabled = !isSelecting,
                        style = TopAppBarActionStyle.PLAIN,
                        modifier = Modifier.tvFocusRing(),
                    ) {
                        Icon(
                            imageVector = NextIcons.Update,
                            contentDescription = stringResource(
                                R.string.refresh_playlist,
                            ),
                        )
                    }
                }
            }
            NextTopAppBarAction(
                onClick = { onAction(PlaylistDetailUiAction.OnSearchClick) },
                enabled = !isSelecting && playlist != null,
                style = if (playlist == null) {
                    TopAppBarActionStyle.TONAL
                } else {
                    TopAppBarActionStyle.PLAIN
                },
                modifier = Modifier.tvFocusRing(),
            ) {
                Icon(
                    imageVector = NextIcons.Search,
                    contentDescription = stringResource(R.string.search),
                )
            }
            if (playlist != null) {
                NextTopAppBarAction(
                    onClick = { showSortSheet = true },
                    enabled =
                        !isSelecting && !state.updateActionState.isRunning && !state.isRefreshing,
                    style = TopAppBarActionStyle.PLAIN,
                    modifier = Modifier.tvFocusRing(),
                ) {
                    Icon(
                        imageVector = NextIcons.Sort,
                        contentDescription = stringResource(R.string.sort_by),
                    )
                }
                NextTopAppBarAction(
                    onClick = { showPlaylistActions = true },
                    enabled = !isSelecting && !state.updateActionState.isRunning,
                    style = TopAppBarActionStyle.TONAL,
                    modifier = Modifier.tvFocusRing(),
                ) {
                    Icon(
                        imageVector = NextIcons.MoreVert,
                        contentDescription = stringResource(R.string.playlist_actions),
                    )
                }
            }
        }
    }

    val searchField: @Composable () -> Unit = {
        LaunchedEffect(Unit) { searchFocusRequester.requestFocus() }
        NextOutlinedTextField(
            value = searchInput,
            enabled = !isSelecting,
            onValueChange = {
                searchInput = it
                onAction(
                    PlaylistDetailUiAction.OnSearchQueryChange(query = it),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester = searchFocusRequester)
                .tvFocusRing(shape = CircleShape),
            placeholder = {
                Text(
                    text = stringResource(R.string.search_playlist),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailingIcon = {
                IconButton(onClick = exitSearch) {
                    Icon(
                        imageVector = NextIcons.Close,
                        contentDescription = stringResource(
                            R.string.close_search,
                        ),
                    )
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = { keyboardController?.hide() },
            ),
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = Color.Transparent,
                focusedBorderColor = Color.Transparent,
                errorBorderColor = Color.Transparent,
                disabledBorderColor = Color.Transparent,
            ),
        )
    }

    Scaffold(
        contentWindowInsets = playbackScreenInsets(),
        modifier = if (showOverview && !useCompactHeader) {
            Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
        } else {
            Modifier
        },
        topBar = {
            val expandHeader = MaterialTheme.motionScheme.fastSpatialSpec<IntSize>()
            AnimatedContent(
                targetState = (playlist != null) to useCompactHeader,
                transitionSpec = {
                    val headerModeChanged = initialState.second != targetState.second
                    val enter = if (headerModeChanged) {
                        EnterTransition.None
                    } else {
                        fadeIn(animationSpec = tween(220))
                    }
                    val exit = if (headerModeChanged && !targetState.second) {
                        ExitTransition.None
                    } else {
                        fadeOut(animationSpec = tween(90))
                    }
                    (enter togetherWith exit).using(
                        SizeTransform { _, _ ->
                            when {
                                !headerModeChanged -> tween(
                                    durationMillis = 260,
                                    easing = FastOutSlowInEasing,
                                )

                                targetState.second -> spring(stiffness = Spring.StiffnessMedium)

                                else -> expandHeader
                            }
                        },
                    )
                },
                label = "Playlist header",
            ) { (hasPlaylist, compactHeader) ->
                if (hasPlaylist && showOverview && !compactHeader) {
                    PlaylistOverviewAppBar(
                        playlist = playlist,
                        coverUris = coverUris,
                        totalDuration = state.totalDuration,
                        navigationIcon = navigationIcon,
                        actions = topBarActions,
                        scrollBehavior = scrollBehavior,
                    )
                } else {
                    NextTopAppBar(
                        title = {
                            if (compactHeader && state.isSearching) {
                                searchField()
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (!compactHeader && hasPlaylist && playlist != null &&
                                        (playlist.artwork != null || playlist.items.isNotEmpty())
                                    ) {
                                        PlaylistArtworkImage(
                                            artwork = playlist.artwork,
                                            collageVideoUris = coverUris,
                                            showCollagePlaceholder =
                                                playlist.type != PlaylistType.LOCAL,
                                            modifier = Modifier.size(
                                                28.dp,
                                            ).clip(MaterialTheme.shapes.small),
                                        )
                                    }
                                    Text(
                                        text = if (hasPlaylist) playlist?.name.orEmpty() else "",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = nextTopAppBarTitleStyle,
                                    )
                                }
                            }
                        },
                        navigationIcon = navigationIcon,
                        actions = { if (!state.isSearching) topBarActions() },
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { scaffoldPadding ->
        val contentPadding = remember(scaffoldPadding) {
            // Read the current header height during layout. The list handles the bottom inset.
            object : PaddingValues by scaffoldPadding {
                override fun calculateBottomPadding() = 0.dp
            }
        }
        Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
            AnimatedVisibility(visible = showOverview && !useCompactHeader) {
                if (playlist != null) {
                    PlaylistOverviewActions(
                        playlist = playlist,
                        playbackStart = playbackStart,
                        actionsEnabled = !isSelecting && !state.updateActionState.isRunning,
                        onRemove = { onAction(PlaylistDetailUiAction.EnterRemoveMode) },
                        onAction = onAction,
                    )
                }
            }
            AnimatedContent(
                targetState = state.playlistDataState.isLoading,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(NextListBackgroundShape)
                    .background(MaterialTheme.colorScheme.background)
                    .then(
                        if (state.isSearching) {
                            Modifier.consumeWindowInsets(scaffoldPadding).imePadding()
                        } else {
                            Modifier
                        },
                    ),
                transitionSpec = {
                    val enter = fadeIn(
                        animationSpec = tween(
                            durationMillis = 150,
                            delayMillis = 140,
                        ),
                    )
                    (enter togetherWith fadeOut(animationSpec = tween(90))).using(null)
                },
                label = "Playlist content",
            ) { isLoading ->
                when {
                    isLoading ->
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }

                    else -> {
                        val loadedPlaylist = playlist
                        if (loadedPlaylist == null) {
                            PlaylistUnavailable(modifier = Modifier.fillMaxSize())
                        } else {
                            Box(Modifier.fillMaxSize()) {
                                val content: @Composable (Modifier) -> Unit = { modifier ->
                                    PlaylistDetailContent(
                                        playlist = loadedPlaylist,
                                        sortedItems = sortedItems,
                                        showLastRefreshed = !showOverview && !useCompactHeader,
                                        listState = listState,
                                        contentFocusRequester = contentFocusRequester,
                                        isTv = isTv,
                                        isReordering = isReordering,
                                        isRemoving = isRemoving,
                                        hasRemainingItems = state.hasRemainingItems,
                                        visibleItems = state.visibleItems,
                                        actionsEnabled = !state.updateActionState.isRunning,
                                        scaffoldPadding = scaffoldPadding,
                                        onAction = onAction,
                                        selectionNumbers = state.selectionNumbers,
                                        readSelectedIds = readSelectedIds,
                                        modifier = modifier,
                                    )
                                }
                                if (loadedPlaylist.type == PlaylistType.LOCAL) {
                                    content(Modifier.fillMaxSize())
                                } else {
                                    val pullToRefreshState = rememberPullToRefreshState()
                                    val headerExpanded by remember(scrollBehavior) {
                                        derivedStateOf {
                                            scrollBehavior.state.collapsedFraction ==
                                                0f
                                        }
                                    }
                                    PullToRefreshBox(
                                        isRefreshing = state.isRefreshing,
                                        onRefresh = { onAction(PlaylistDetailUiAction.Refresh) },
                                        enabled = !isSelecting && !state.isSearching &&
                                            (!showOverview || headerExpanded),
                                        modifier = Modifier.fillMaxSize(),
                                        state = pullToRefreshState,
                                        indicator = {
                                            PullToRefreshDefaults.LoadingIndicator(
                                                state = pullToRefreshState,
                                                isRefreshing = state.isRefreshing,
                                                modifier = Modifier.align(Alignment.TopCenter),
                                            )
                                        },
                                    ) { content(Modifier.fillMaxSize()) }
                                }
                                PlaylistDetailSelection(
                                    state = state,
                                    canRemove = loadedPlaylist.type == PlaylistType.LOCAL,
                                    onAction = onAction,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                        .padding(
                                            bottom =
                                                scaffoldPadding.calculateBottomPadding() + 12.dp,
                                        )
                                        .padding(horizontal = 12.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSortSheet && playlist != null) {
        SortSheet(
            sort = state.sort,
            sortOptions = if (playlist.type == PlaylistType.LOCAL) {
                listOf(
                    Sort.By.DEFAULT,
                    Sort.By.TITLE,
                    Sort.By.LENGTH,
                    Sort.By.DATE,
                    Sort.By.SIZE,
                    Sort.By.PATH,
                )
            } else {
                listOf(
                    Sort.By.DEFAULT,
                    Sort.By.TITLE,
                )
            },
            onSortChange = ::changeSort,
            onDismiss = { showSortSheet = false },
        )
    }

    if (showPlaylistActions && playlist != null) {
        PlaylistActionsSheet(
            playlistName = playlist.name,
            onDismiss = { showPlaylistActions = false },
            onEdit = {
                onAction(
                    PlaylistDetailUiAction.ShowManagementDialog(PlaylistManagementDialog.Edit),
                )
            },
            onDelete = {
                onAction(
                    PlaylistDetailUiAction.ShowManagementDialog(PlaylistManagementDialog.Delete),
                )
            },
            onAddToHomeScreen = if (onAddToHomeScreen != null && pendingShortcut == null) {
                {
                    pendingShortcut = PlaylistSummary(
                        id = playlist.id,
                        name = playlist.name,
                        type = playlist.type,
                        itemCount = playlist.items.size,
                        lastRefreshedAt = playlist.lastRefreshedAt,
                        artwork = playlist.artwork,
                        collageVideoUris = coverUris,
                    )
                }
            } else {
                null
            },
        )
    }

    pendingShortcut?.let { shortcut ->
        CapturePlaylistShortcutArtwork(playlist = shortcut) { artwork ->
            pendingShortcut = null
            onAddToHomeScreen?.invoke(
                shortcut,
                artwork,
            )
        }
    }

    if (playlist != null) {
        state.managementDialog?.let { dialog ->
            PlaylistManagementConfirmation(
                dialog = dialog,
                playlist = playlist,
                collageVideoUris = coverUris,
                updateState = state.updateActionState,
                onAction = onAction,
            )
        }
    }

    if (state.isAddingVideos) {
        PlaylistAddVideosSheet(
            videos = videosToAdd,
            updateState = state.updateActionState,
            onAdd = { onAction(PlaylistDetailUiAction.AddVideos(it)) },
            onDismiss = { onAction(PlaylistDetailUiAction.HideAddVideos) },
        )
    }

    if (isRemoving && showDiscardRemovalsDialog) {
        val dismiss = { showDiscardRemovalsDialog = false }
        ExpressiveDialog(
            title = stringResource(R.string.discard_playlist_changes),
            onDismissRequest = dismiss,
        ) {
            Text(
                text = stringResource(R.string.discard_playlist_removals_description),
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    8.dp,
                    Alignment.End,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(onClick = dismiss) {
                    Text(stringResource(R.string.keep_editing_playlist))
                }
                Button(
                    onClick = {
                        dismiss()
                        onAction(PlaylistDetailUiAction.DiscardVideoRemovals)
                    },
                ) {
                    Text(stringResource(R.string.discard_playlist_removals))
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetailContent(
    playlist: Playlist,
    sortedItems: List<PlaylistItem>,
    showLastRefreshed: Boolean,
    listState: LazyListState,
    contentFocusRequester: FocusRequester,
    isTv: Boolean,
    isReordering: Boolean,
    isRemoving: Boolean,
    hasRemainingItems: Boolean,
    visibleItems: List<PlaylistItem>,
    actionsEnabled: Boolean,
    scaffoldPadding: PaddingValues,
    onAction: (PlaylistDetailUiAction) -> Unit,
    selectionNumbers: Map<Long, Int>,
    readSelectedIds: () -> Set<Long>,
    modifier: Modifier = Modifier,
) {
    var displayedItems by remember { mutableStateOf(sortedItems) }
    var isDragging by remember { mutableStateOf(value = false) }
    val hapticFeedback = LocalHapticFeedback.current
    val rows = if (isReordering) displayedItems else visibleItems
    val currentSelection by rememberUpdatedState(readSelectedIds)
    val currentAction by rememberUpdatedState(onAction)
    val dragSelection = remember(rows) {
        DragSelection(
            items = { rows.map(PlaylistItem::id) },
            keyOf = { it },
            selected = { currentSelection() },
            onSelectionChange = { currentAction(PlaylistDetailUiAction.SetDragSelection(it)) },
        )
    }
    val canSelect = !isReordering && !isRemoving && actionsEnabled
    val selectionBarPadding =
        if (selectionNumbers.isEmpty()) 0.dp else PlaylistDetailSelectionBarHeight

    LaunchedEffect(
        sortedItems,
        actionsEnabled,
    ) {
        if (!isDragging && actionsEnabled) displayedItems = sortedItems
    }

    val reorderState = rememberReorderableLazyListState(lazyListState = listState) { from, to ->
        displayedItems = displayedItems.toMutableList().apply {
            add(
                to.index,
                element = removeAt(from.index),
            )
        }
        hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }

    Column(modifier = modifier) {
        if (showLastRefreshed && playlist.type != PlaylistType.LOCAL) {
            playlist.lastRefreshedAt?.let { refreshedAt ->
                Text(
                    text = stringResource(
                        R.string.last_refreshed,
                        DateFormat.getDateTimeInstance().format(Date(refreshedAt)),
                    ),
                    style = playlistDescriptionStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(
                        horizontal = 16.dp,
                        vertical = 8.dp,
                    ),
                )
            }
        }
        Box(modifier = Modifier.weight(weight = 1f)) {
            if (!hasRemainingItems) {
                PlaylistEmptyState(
                    playlistType = playlist.type,
                    isRemoving = isRemoving,
                    modifier = Modifier.fillMaxSize()
                        .padding(bottom = scaffoldPadding.calculateBottomPadding()),
                )
            } else if (rows.isEmpty()) {
                PlaylistSearchEmptyState(
                    Modifier.fillMaxSize().padding(
                        bottom = scaffoldPadding.calculateBottomPadding(),
                    ),
                )
            } else {
                val listPadding = if (isTv) 8.dp else 12.dp
                val contentPadding = remember(
                    listPadding,
                    scaffoldPadding,
                    selectionBarPadding,
                ) {
                    object : PaddingValues by PaddingValues(top = listPadding) {
                        override fun calculateBottomPadding() =
                            scaffoldPadding.calculateBottomPadding() + 16.dp + selectionBarPadding
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = listPadding)
                        .then(
                            if (canSelect) {
                                dragSelection.gestureModifier(listState) {
                                    listState.layoutInfo.afterContentPadding
                                }
                            } else {
                                Modifier
                            },
                        )
                        .tvListFocus(focusRequester = contentFocusRequester),
                    state = listState,
                    contentPadding = contentPadding,
                    verticalArrangement = Arrangement.spacedBy(MediaListItemSpacing),
                ) {
                    itemsIndexed(
                        items = rows,
                        key = { _, item -> item.id },
                    ) { index, item ->
                        val onPlay = {
                            onAction(
                                PlaylistDetailUiAction.OnPlay(
                                    startUri = item.uri.toUri(),
                                    itemId = item.id,
                                ),
                            )
                        }
                        if (isReordering && !isTv) {
                            ReorderableItem(
                                state = reorderState,
                                key = item.id,
                            ) {
                                PlaylistVideoRow(
                                    item = item,
                                    isFirstItem = index == 0,
                                    isLastItem = index == rows.lastIndex,
                                    isReordering = true,
                                    isEditable = true,
                                    actionsEnabled = actionsEnabled,
                                    modifier = Modifier.draggableHandle(
                                        enabled = actionsEnabled,
                                        dragGestureDetector = DragGestureDetector.LongPress,
                                        onDragStarted = {
                                            isDragging = true
                                            hapticFeedback.performHapticFeedback(
                                                HapticFeedbackType.GestureThresholdActivate,
                                            )
                                        },
                                        onDragStopped = {
                                            isDragging = false
                                            if (displayedItems != sortedItems) {
                                                onAction(
                                                    PlaylistDetailUiAction.ReplaceOrder(
                                                        displayedItems.map { it.uri },
                                                    ),
                                                )
                                            }
                                            hapticFeedback.performHapticFeedback(
                                                HapticFeedbackType.GestureEnd,
                                            )
                                        },
                                    ),
                                    reorderHandle = { PlaylistReorderHandle() },
                                    onClick = onPlay,
                                    onRemove = {
                                        onAction(
                                            PlaylistDetailUiAction.StageVideoRemoval(
                                                videoUri = item.uri,
                                            ),
                                        )
                                    },
                                )
                            }
                        } else {
                            PlaylistVideoRow(
                                item = item,
                                isFirstItem = index == 0,
                                isLastItem = index == rows.lastIndex,
                                isReordering = isReordering,
                                isRemoving = isRemoving,
                                modifier = if (canSelect) {
                                    dragSelection.trackCell(
                                        item.id,
                                    )
                                } else {
                                    Modifier
                                },
                                selectionNumber = selectionNumbers[item.id],
                                onLongClick = if (canSelect) {
                                    {
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.LongPress,
                                        )
                                        onAction(PlaylistDetailUiAction.ToggleSelection(item.id))
                                        dragSelection.arm(item.id)
                                    }
                                } else {
                                    null
                                },
                                isEditable = playlist.type == PlaylistType.LOCAL,
                                actionsEnabled = actionsEnabled,
                                onClick = onPlay,
                                onRemove = {
                                    onAction(
                                        PlaylistDetailUiAction.StageVideoRemoval(
                                            videoUri = item.uri,
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
private fun PlaylistOverviewAppBar(
    playlist: Playlist,
    coverUris: List<String>,
    totalDuration: Long,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val colors = MaterialTheme.colorScheme
    val showCover = LocalWindowInfo.current.containerDpSize.height >= 560.dp
    val count = pluralStringResource(
        R.plurals.playlist_video_count,
        playlist.items.size,
        playlist.items.size,
    )
    val subtitle = if (totalDuration > 0) {
        stringResource(
            R.string.playlist_count_and_duration,
            count,
            Utils.formatDurationMillis(totalDuration),
        )
    } else {
        count
    }
    TwoRowsTopAppBar(
        title = { expanded ->
            Column(modifier = if (expanded) Modifier.fillMaxWidth() else Modifier) {
                if (expanded && showCover) {
                    PlaylistArtworkImage(
                        artwork = playlist.artwork,
                        collageVideoUris = coverUris,
                        showCollagePlaceholder = playlist.type != PlaylistType.LOCAL,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                            .padding(bottom = 16.dp)
                            .size(PlaylistOverviewArtworkSize)
                            .clip(MaterialTheme.shapes.extraLarge),
                        tint = colors.onSurfaceVariant,
                    )
                }
                Text(
                    text = playlist.name,
                    modifier = Modifier.semantics { heading() }.then(
                        if (expanded) Modifier.fillMaxWidth() else Modifier,
                    ),
                    style = if (expanded) {
                        MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else {
                        nextTopAppBarTitleStyle
                    },
                    textAlign = if (expanded) TextAlign.Center else TextAlign.Start,
                    maxLines = if (expanded) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        subtitle = { expanded ->
            Column(
                modifier = if (expanded) {
                    Modifier.fillMaxWidth().paddingFromBaseline(bottom = 24.dp)
                } else {
                    Modifier
                },
                horizontalAlignment = if (expanded) {
                    Alignment.CenterHorizontally
                } else {
                    Alignment.Start
                },
            ) {
                Text(
                    text = subtitle,
                    style = playlistDescriptionStyle,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (expanded) {
                    playlist.lastRefreshedAt?.let { refreshedAt ->
                        Text(
                            text = stringResource(
                                R.string.last_refreshed,
                                DateFormat.getDateTimeInstance().format(Date(refreshedAt)),
                            ),
                            style = playlistDescriptionStyle,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        },
        navigationIcon = {
            Box(modifier = Modifier.padding(start = NextTopAppBarHorizontalPadding)) {
                navigationIcon()
            }
        },
        actions = {
            Row(
                modifier = Modifier.padding(end = NextTopAppBarHorizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        },
        collapsedHeight = TopAppBarDefaults.LargeAppBarCollapsedHeight,
        expandedHeight = TopAppBarDefaults.LargeFlexibleAppBarWithSubtitleExpandedHeight,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.surfaceContainer,
            scrolledContainerColor = colors.surfaceContainer,
        ),
        scrollBehavior = scrollBehavior,
    )
}

@Composable
private fun PlaylistOverviewActions(
    playlist: Playlist,
    playbackStart: PlaylistItem?,
    actionsEnabled: Boolean,
    onRemove: () -> Unit,
    onAction: (PlaylistDetailUiAction) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isEditable = playlist.type == PlaylistType.LOCAL
    // The secondary buttons' touch targets add space above and below their visible surfaces.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 20.dp,
                top = 4.dp,
                end = 20.dp,
                bottom = if (isEditable) 4.dp else 16.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlaylistOverviewButton(
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                text = stringResource(R.string.play),
                icon = NextIcons.Play,
                iconSize = 24.dp,
                shape = RoundedCornerShape(
                    topStart = 60.dp,
                    topEnd = 14.dp,
                    bottomStart = 60.dp,
                    bottomEnd = 14.dp,
                ),
                enabled = playbackStart != null && actionsEnabled,
                colors = ButtonDefaults.buttonColors(),
                onClick = {
                    playbackStart?.let {
                        onAction(
                            PlaylistDetailUiAction.OnPlay(
                                startUri = it.uri.toUri(),
                                itemId = it.id,
                            ),
                        )
                    }
                },
            )
            PlaylistOverviewButton(
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                text = stringResource(R.string.playlist_shuffle),
                icon = Icons.Rounded.Shuffle,
                iconSize = 24.dp,
                shape = RoundedCornerShape(
                    topStart = 14.dp,
                    topEnd = 60.dp,
                    bottomStart = 14.dp,
                    bottomEnd = 60.dp,
                ),
                enabled = playlist.items.size > 1 && actionsEnabled,
                colors = ButtonDefaults.filledTonalButtonColors(),
                onClick = { onAction(PlaylistDetailUiAction.Shuffle) },
            )
        }
        if (isEditable) {
            val editButtonColors = ButtonDefaults.filledTonalButtonColors(
                containerColor = colors.surfaceContainerHigh,
                contentColor = colors.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlaylistOverviewButton(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.playlist_add),
                    icon = NextIcons.Add,
                    enabled = actionsEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.tertiaryContainer,
                        contentColor = colors.onTertiaryContainer,
                    ),
                    onClick = { onAction(PlaylistDetailUiAction.ShowAddVideos) },
                )
                PlaylistOverviewButton(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.remove),
                    icon = Icons.Rounded.RemoveCircleOutline,
                    enabled = playlist.items.isNotEmpty() && actionsEnabled,
                    colors = editButtonColors,
                    onClick = onRemove,
                )
                PlaylistOverviewButton(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.playlist_reorder_action),
                    icon = NextIcons.Reorder,
                    iconDescription = stringResource(R.string.reorder_playlist),
                    enabled = playlist.items.size > 1 && actionsEnabled,
                    colors = editButtonColors,
                    onClick = { onAction(PlaylistDetailUiAction.OnReorderClick) },
                )
            }
        }
    }
}

@Composable
private fun PlaylistOverviewButton(
    text: String,
    icon: ImageVector,
    enabled: Boolean,
    colors: ButtonColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconDescription: String = text,
    iconSize: Dp = 18.dp,
    shape: Shape = MaterialTheme.shapes.large,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.tvFocusRing(shape = shape),
        shape = shape,
        colors = colors,
        contentPadding = PaddingValues(
            horizontal = 8.dp,
            vertical = 8.dp,
        ),
    ) {
        Icon(
            icon,
            contentDescription = iconDescription,
            modifier = Modifier.size(iconSize),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            modifier = Modifier.clearAndSetSemantics {},
            style = listActionLabelStyle,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlaylistVideoRow(
    item: PlaylistItem,
    isFirstItem: Boolean,
    isLastItem: Boolean,
    isReordering: Boolean,
    isEditable: Boolean,
    isRemoving: Boolean = false,
    actionsEnabled: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    reorderHandle: (@Composable () -> Unit)? = null,
    selectionNumber: Int? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

    NextSegmentedListItem(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(8.dp),
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        selected = selectionNumber != null,
        animateSelection = !isReordering && !isRemoving,
        onLongClick = onLongClick,
        colors = selectableMediaListColors(
            containerColor = colors.surfaceContainerLow,
        ),
        shapes = mediaListItemShapes(),
        onClick = {
            when {
                isRemoving && actionsEnabled -> onRemove()
                !isRemoving && !isReordering -> onClick()
            }
        },
        leadingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                reorderHandle?.invoke()
                Box(
                    modifier = Modifier
                        .width(
                            width = min(
                                100.dp,
                                b =
                                    LocalConfiguration.current.screenWidthDp.dp * 0.30f,
                            ),
                        )
                        .aspectRatio(ratio = 16f / 10f)
                        .clip(MaterialTheme.shapes.small),
                ) {
                    val source = item.tvgLogo ?: item.video?.uriString ?: item.uri
                    PlaylistThumbnailImage(
                        model = remember(
                            context,
                            source,
                        ) {
                            ImageRequest.Builder(context = context)
                                .data(data = source)
                                .crossfade(enable = true)
                                .build()
                        },
                        contentScale = if (item.video != null) {
                            ContentScale.Crop
                        } else {
                            ContentScale.Fit
                        },
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(colors.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = NextIcons.Video,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.fillMaxSize(fraction = 0.5f),
                            )
                        }
                    }
                    MediaSelectionOverlay(selectionNumber)
                }
            }
        },
        content = {
            VideoTitle(
                text = item.displayTitle,
                style = mediaListTitleStyle,
            )
        },
        supportingContent = {
            Text(
                text = item.supportingText,
                maxLines = 1,
                style = mediaListDescriptionStyle,
                color = colors.onSurfaceVariant,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = if (isRemoving && isEditable) {
            {
                FilledIconButton(
                    onClick = onRemove,
                    enabled = actionsEnabled,
                    modifier = Modifier.minimumInteractiveComponentSize()
                        .size(
                            width = 28.dp,
                            height = 40.dp,
                        ),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(
                        imageVector = NextIcons.Close,
                        contentDescription = stringResource(R.string.remove_video),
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
private fun PlaylistEmptyState(
    playlistType: PlaylistType,
    isRemoving: Boolean,
    modifier: Modifier = Modifier,
) {
    NextEmptyState(
        icon = NextIcons.Playlist,
        title = stringResource(R.string.empty_playlist_title),
        description = stringResource(
            when {
                isRemoving -> R.string.playlist_save_removals_hint
                playlistType == PlaylistType.LOCAL -> R.string.empty_playlist_description
                else -> R.string.empty_m3u_playlist_description
            },
        ),
        modifier = modifier,
    )
}

@Composable
private fun PlaylistSearchEmptyState(modifier: Modifier = Modifier) {
    NextEmptyState(
        icon = NextIcons.Search,
        title = stringResource(R.string.no_matching_videos),
        description = stringResource(R.string.no_results_hint),
        modifier = modifier,
    )
}

@Composable
private fun PlaylistUnavailable(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.playlist_unavailable),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
