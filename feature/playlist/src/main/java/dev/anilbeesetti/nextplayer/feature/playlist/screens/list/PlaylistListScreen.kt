package dev.anilbeesetti.nextplayer.feature.playlist.screens.list

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UUrlProgress
import dev.anilbeesetti.nextplayer.core.data.playlist.isValidM3UHttpSource
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.AnimatedListSelectionToolbar
import dev.anilbeesetti.nextplayer.core.ui.components.DragSelection
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog
import dev.anilbeesetti.nextplayer.core.ui.components.ListActionsWithSort
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.components.MediaListItemSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.NameAndDateSortSheet
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextListViewportShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistArtworkImage
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistEditorScreen
import dev.anilbeesetti.nextplayer.core.ui.components.mediaListItemShapes
import dev.anilbeesetti.nextplayer.core.ui.components.nextTopLevelAppBarTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.components.rememberScrollToTopOnSort
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListDescriptionStyle
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListTitleStyle

@Composable
fun PlaylistListScreen(viewModel: PlaylistListViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(key1 = viewModel) { viewModel.onAction(action = PlaylistUiAction.Synchronize) }

    PlaylistListScreenContent(
        state = state,
        onAction = viewModel::onAction,
        readSelectedIds = { viewModel.state.value.selectedIds },
    )
}

@Composable
internal fun PlaylistListScreenContent(
    state: PlaylistListUiState,
    onAction: (PlaylistUiAction) -> Unit = {},
    readSelectedIds: () -> Set<Long> = { state.selectedIds },
) {
    val openM3UFileLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { onAction(PlaylistUiAction.LoadM3UFile(uri = it)) }
        }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    var showSelectionSheet by rememberSaveable { mutableStateOf(false) }
    val selectionCount = state.selectedIds.size
    BackHandler(enabled = selectionCount > 0) { onAction(PlaylistUiAction.ClearSelection) }
    val sort = state.sort
    val playlistListState = rememberLazyListState()
    val scrollToTopOnSort = rememberScrollToTopOnSort(
        appliedSort = sort,
        state = playlistListState,
    )

    val hapticFeedback = LocalHapticFeedback.current
    val playlists = state.playlists
    val latestSelection by rememberUpdatedState(readSelectedIds)
    val latestAction by rememberUpdatedState(onAction)
    val dragSelection = remember(playlists) {
        DragSelection(
            items = playlists.map(PlaylistSummary::id),
            keyOf = { it },
            selected = { latestSelection() },
            onSelectionChange = { latestAction(PlaylistUiAction.SetDragSelection(it)) },
        )
    }
    val navigationBottomPadding = LocalNavigationBottomPadding.current

    Scaffold(
        topBar = {
            NextTopAppBar(
                title = stringResource(R.string.playlists),
                titleStyle = nextTopLevelAppBarTitleStyle,
                actions = {
                    NextTopAppBarAction(
                        onClick = { onAction(PlaylistUiAction.OnSettingsClick) },
                        modifier = Modifier.tvFocusRing(),
                    ) {
                        Icon(
                            imageVector = NextIcons.Settings,
                            contentDescription = stringResource(R.string.settings),
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { scaffoldPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding.copy(bottom = 0.dp))
                .clip(NextListBackgroundShape)
                .background(MaterialTheme.colorScheme.background)
                .tvListFocus(),
        ) {
            AnimatedListSelectionToolbar(
                selectionCount = selectionCount.takeIf { it > 0 },
                normalActions = {
                    ListActionsWithSort(
                        leadingLabel = stringResource(R.string.playlist_add),
                        leadingIcon = NextIcons.PlaylistAdd,
                        onLeadingClick = { onAction(PlaylistUiAction.ChooseLocalPlaylist) },
                        trailingLabel = stringResource(R.string.import_action),
                        trailingIcon = NextIcons.FileOpen,
                        onTrailingClick = { onAction(PlaylistUiAction.ShowImportChooser) },
                        onSort = { showSortSheet = true },
                    )
                },
                selectionActions = { count ->
                    PlaylistSelectionToolbar(
                        count = count,
                        totalItems = playlists.size,
                        enabled = !state.batchRunning,
                        onSelectAll = { onAction(PlaylistUiAction.SelectAll) },
                        onDeselect = { onAction(PlaylistUiAction.ClearSelection) },
                        onOptions = { showSelectionSheet = true },
                    )
                },
            )
            if (state.playlistsDataState is DataState.Loading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            } else {
                val sortedPlaylists = playlists
                val playlistEndPadding = if (sortedPlaylists.isEmpty()) 0.dp else 96.dp
                LazyColumn(
                    state = playlistListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(NextListViewportShape)
                        .then(
                            dragSelection.gestureModifier(playlistListState) {
                                playlistListState.layoutInfo.afterContentPadding
                            },
                        ),
                    contentPadding = PaddingValues(
                        top = 8.dp,
                        bottom = scaffoldPadding.calculateBottomPadding() +
                            navigationBottomPadding + playlistEndPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(MediaListItemSpacing),
                ) {
                    if (sortedPlaylists.isEmpty()) {
                        item {
                            NextEmptyState(
                                modifier = Modifier.fillParentMaxHeight(),
                                icon = NextIcons.Playlist,
                                title = stringResource(R.string.no_playlists_title),
                                description = stringResource(R.string.no_playlists_description),
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = sortedPlaylists,
                            key = { _, playlist -> playlist.id },
                        ) { index, playlist ->
                            PlaylistRow(
                                playlist = playlist,
                                isFirstItem = index == 0,
                                isLastItem = index == sortedPlaylists.lastIndex,
                                selected = playlist.id in state.selectedIds,
                                modifier = dragSelection.trackCell(playlist.id),
                                onLongClick = {
                                    hapticFeedback.performHapticFeedback(
                                        HapticFeedbackType.LongPress,
                                    )
                                    onAction(PlaylistUiAction.ToggleSelection(playlist.id))
                                    dragSelection.arm(playlist.id)
                                },
                                onClick = {
                                    onAction(
                                        PlaylistUiAction.OnPlaylistClick(playlist = playlist),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSelectionSheet && selectionCount > 0) {
        PlaylistSelectionSheet(
            playlists = state.selectedPlaylists,
            onDismiss = { showSelectionSheet = false },
            onAction = { action ->
                showSelectionSheet = false
                onAction(action)
            },
        )
    }

    state.batchDialog?.let {
        PlaylistBatchConfirmation(
            state,
            it,
            onAction,
        )
    }

    if (showSortSheet) {
        NameAndDateSortSheet(
            sort = sort,
            onSortChange = {
                scrollToTopOnSort(it)
                onAction(PlaylistUiAction.ChangeSort(it))
            },
            onDismiss = { showSortSheet = false },
        )
    }

    when (state.creationDialog) {
        PlaylistCreationDialog.NONE -> Unit

        PlaylistCreationDialog.IMPORT_CHOOSER -> ImportChooserDialog(
            onDismissRequest = { onAction(PlaylistUiAction.DismissCreation) },
            onCreateUrl = { onAction(PlaylistUiAction.ChooseM3UUrl) },
            onCreateFile = {
                onAction(PlaylistUiAction.DismissCreation)
                openM3UFileLauncher.launch(input = M3U_MIME_TYPES)
            },
        )

        PlaylistCreationDialog.LOCAL_NAME -> PlaylistEditorScreen(
            isSaving = state.saveActionState.isRunning,
            error = state.saveActionState.errorMessage,
            onDismissRequest = { onAction(PlaylistUiAction.DismissCreation) },
            videos = state.playlistVideos,
            onSubmit = { name, artwork, videoUris ->
                onAction(
                    PlaylistUiAction.CreateLocal(
                        name = name,
                        artwork = artwork,
                        videoUris = videoUris,
                    ),
                )
            },
        )

        PlaylistCreationDialog.M3U_FILE_LOADING -> ExpressiveDialog(
            title = stringResource(R.string.playlist_loading_m3u),
            onDismissRequest = { onAction(PlaylistUiAction.DismissCreation) },
        ) {
            M3ULoadingStatus(text = stringResource(R.string.playlist_reading_m3u_file))
            FilledTonalButton(
                onClick = { onAction(PlaylistUiAction.DismissCreation) },
                modifier = Modifier.align(Alignment.End).tvFocusRing(),
            ) { Text(text = stringResource(R.string.cancel)) }
        }

        PlaylistCreationDialog.M3U_REVIEW -> state.importedM3U?.let { imported ->
            PlaylistEditorScreen(
                initialName = imported.playlist.playlistName,
                importedItems = imported.playlist.items,
                videos = emptyList(),
                isSaving = state.saveActionState.isRunning,
                error = state.saveActionState.errorMessage,
                onDismissRequest = { onAction(PlaylistUiAction.DismissCreation) },
                onSubmit = { name, artwork, _ ->
                    onAction(
                        PlaylistUiAction.CreateImportedM3U(
                            name = name,
                            artwork = artwork,
                        ),
                    )
                },
            )
        }

        PlaylistCreationDialog.M3U_URL -> M3UUrlDialog(
            isSaving = state.saveActionState.isRunning,
            progress = state.m3uUrlProgress,
            error = state.saveActionState.errorMessage,
            onDismissRequest = { onAction(PlaylistUiAction.DismissCreation) },
            onConfirm = { onAction(PlaylistUiAction.LoadM3UUrl(url = it)) },
        )
    }
}

@Composable
private fun ImportChooserDialog(
    onDismissRequest: () -> Unit,
    onCreateUrl: () -> Unit,
    onCreateFile: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ExpressiveDialog(
        title = stringResource(R.string.import_action),
        onDismissRequest = onDismissRequest,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CreationChoice(
                label = stringResource(R.string.add_m3u_url_playlist),
                icon = NextIcons.Link,
                containerColor = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
                onClick = onCreateUrl,
            )
            CreationChoice(
                label = stringResource(R.string.add_m3u_file_playlist),
                icon = NextIcons.FileOpen,
                containerColor = colors.tertiaryContainer,
                contentColor = colors.onTertiaryContainer,
                onClick = onCreateFile,
            )
        }
        TextButton(
            onClick = onDismissRequest,
            modifier = Modifier.align(Alignment.End).tvFocusRing(),
        ) {
            Text(text = stringResource(R.string.cancel))
        }
    }
}

@Composable
private fun CreationChoice(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        modifier = Modifier.fillMaxWidth().tvFocusRing(shape = shape),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .background(contentColor.copy(alpha = 0.12f))
                    .padding(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun M3UUrlDialog(
    isSaving: Boolean,
    progress: M3UUrlProgress?,
    error: String?,
    onDismissRequest: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var url by rememberSaveable { mutableStateOf(value = "") }
    val trimmedUrl = url.trim()
    val isValid = remember(trimmedUrl) { isValidM3UHttpSource(trimmedUrl) }
    val fieldShape = MaterialTheme.shapes.large
    val actionShapes = ButtonDefaults.shapes()

    ExpressiveDialog(
        title = stringResource(R.string.new_m3u_playlist),
        onDismissRequest = onDismissRequest,
    ) {
        if (isSaving) {
            M3UUrlLoadingStatus(progress)
        } else {
            NextOutlinedTextField(
                value = url,
                onValueChange = { url = it },
                modifier = Modifier.fillMaxWidth().tvFocusRing(shape = fieldShape),
                label = { Text(text = stringResource(R.string.playlist_url)) },
                singleLine = true,
                shape = fieldShape,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                isError = error != null || (trimmedUrl.isNotEmpty() && !isValid),
                supportingText = {
                    when {
                        error != null -> Text(text = error)
                        trimmedUrl.isEmpty() -> Text(text = stringResource(R.string.url_required))
                        !isValid -> Text(text = stringResource(R.string.invalid_url))
                    }
                },
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                space = 8.dp,
                alignment = Alignment.End,
            ),
        ) {
            FilledTonalButton(
                onClick = onDismissRequest,
                shapes = actionShapes,
                modifier = Modifier.tvFocusRing(shape = actionShapes.shape),
            ) { Text(text = stringResource(R.string.cancel)) }
            if (!isSaving) {
                Button(
                    onClick = { if (isValid) onConfirm(trimmedUrl) },
                    enabled = isValid,
                    shapes = actionShapes,
                    modifier = Modifier.tvFocusRing(shape = actionShapes.shape),
                ) { Text(text = stringResource(R.string.playlist_load)) }
            }
        }
    }
}

@Composable
private fun M3UUrlLoadingStatus(progress: M3UUrlProgress?) {
    val percent = (progress as? M3UUrlProgress.Downloading)?.percent
    val status = when (progress) {
        null, M3UUrlProgress.Connecting -> R.string.playlist_connecting_m3u_url
        is M3UUrlProgress.Downloading -> R.string.playlist_downloading_m3u_url
        M3UUrlProgress.ReadingEntries -> R.string.playlist_reading_m3u_url
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (percent != null) {
            LinearProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(status),
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (percent != null) {
                Text(
                    text = stringResource(
                        R.string.playlist_download_percent,
                        percent,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun M3ULoadingStatus(text: String) {
    Column(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LoadingIndicator()
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlaylistRow(
    playlist: PlaylistSummary,
    isFirstItem: Boolean,
    isLastItem: Boolean,
    selected: Boolean,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val videoCount = pluralStringResource(
        R.plurals.playlist_video_count,
        playlist.itemCount,
        playlist.itemCount,
    )
    val colors = MaterialTheme.colorScheme
    val showCollagePlaceholder = playlist.type != PlaylistType.LOCAL
    val hasArtwork = showCollagePlaceholder ||
        playlist.artwork != null ||
        playlist.collageVideoUris.isNotEmpty()

    NextSegmentedListItem(
        modifier = modifier,
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        onClick = onClick,
        onLongClick = onLongClick,
        selected = selected,
        animateSelection = true,
        contentPadding = PaddingValues(12.dp),
        colors = ListItemDefaults.segmentedColors(
            containerColor = colors.surfaceContainerLow,
            selectedContainerColor = colors.secondaryContainer,
            selectedContentColor = colors.onSecondaryContainer,
        ),
        shapes = mediaListItemShapes(),
        leadingContent = {
            if (hasArtwork) {
                PlaylistArtworkImage(
                    artwork = playlist.artwork,
                    collageVideoUris = playlist.collageVideoUris,
                    showCollagePlaceholder = showCollagePlaceholder,
                    tint = colors.onSecondaryContainer,
                    modifier = Modifier.size(48.dp).clip(MaterialTheme.shapes.small),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = colors.secondaryContainer,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = NextIcons.Playlist,
                        contentDescription = null,
                        tint = colors.onSecondaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        },
        content = {
            Text(
                text = playlist.name,
                style = mediaListTitleStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = "${playlist.type.label()} · $videoCount",
                style = mediaListDescriptionStyle,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
private fun PlaylistType.label(): String = stringResource(
    id = when (this) {
        PlaylistType.LOCAL -> R.string.local_playlist
        PlaylistType.M3U_URL -> R.string.m3u_url_playlist
        PlaylistType.M3U_FILE -> R.string.m3u_file_playlist
    },
)

private val M3U_MIME_TYPES = arrayOf(
    "application/vnd.apple.mpegurl",
    "application/x-mpegURL",
    "audio/mpegurl",
    "audio/x-mpegurl",
    "text/plain",
    "application/octet-stream",
)
