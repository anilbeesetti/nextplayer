package dev.anilbeesetti.nextplayer.feature.videopicker.screens.search

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.domain.MediaHolder
import dev.anilbeesetti.nextplayer.core.domain.SearchResults
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionBottomSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionFirstTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.MediaListItemSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.RestorableFocusState
import dev.anilbeesetti.nextplayer.core.ui.components.mediaListItemShapes
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.components.rememberRestorableFocusState
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.extensions.plus
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.FolderItem
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.MediaView
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerAction
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerUiState
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerViewModel
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaSelectionScaffold
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionManager
import dev.anilbeesetti.nextplayer.feature.videopicker.state.rememberSelectionManager

@Composable
internal fun SearchScreen(viewModel: SearchViewModel, pickerViewModel: MediaPickerViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle(
        minActiveState = Lifecycle.State.RESUMED,
    )

    val pickerState by pickerViewModel.state.collectAsStateWithLifecycle(
        minActiveState = Lifecycle.State.RESUMED,
    )

    SearchScreenContent(
        state = state,
        pickerState = pickerState,
        onSelectionAction = pickerViewModel::onAction,
        onAction = viewModel::onAction,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchScreenContent(
    state: SearchUiState,
    onAction: (SearchUiEvent) -> Unit,
    pickerState: MediaPickerUiState = MediaPickerUiState(folderName = null),
    onSelectionAction: (MediaPickerAction) -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var isSearchFocused by remember { mutableStateOf(value = false) }

    val selectionManager = key(state.query) { rememberSelectionManager() }
    val focusState = rememberRestorableFocusState()
    val isTv = LocalContext.current.isTelevision
    val mediaHolder = MediaHolder(
        videos = state.searchResults.videos,
        folders = state.searchResults.folders,
    )

    LaunchedEffect(Unit) {
        if (!selectionManager.isInSelectionMode) focusRequester.requestFocus()
    }
    LaunchedEffect(selectionManager.isInSelectionMode) {
        if (selectionManager.isInSelectionMode) keyboardController?.hide()
    }
    LaunchedEffect(mediaHolder) {
        if (selectionManager.selectionItems.isEmpty()) return@LaunchedEffect
        val folderPaths = mediaHolder.folders.mapTo(
            mutableSetOf(),
            Folder::path,
        )
        val videoUris = mediaHolder.videos.mapTo(
            mutableSetOf(),
            Video::uriString,
        )
        selectionManager.retainSelection { item ->
            when (item) {
                is SelectionItem.Folder -> item.path in folderPaths
                is SelectionItem.Video -> item.uriString in videoUris
            }
        }
    }

    MediaSelectionScaffold(
        state = pickerState,
        mediaHolder = mediaHolder,
        selectionManager = selectionManager,
        onAction = onSelectionAction,
        contentWindowInsets = playbackScreenInsets(),
        topBarDownModifier = Modifier
            .focusProperties { if (isTv) down = focusState.requester }
            .tvFocusRing(isTv = isTv),
        topBar = {
            NextTopAppBar(
                title = {
                    NextOutlinedTextField(
                        value = state.query,
                        onValueChange = { onAction(SearchUiEvent.OnQueryChange(query = it)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester = focusRequester)
                            .onFocusChanged { isSearchFocused = it.hasFocus }
                            .tvFocusRing(shape = CircleShape),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_videos_and_folders),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyLarge,
                        trailingIcon = {
                            if (state.query.isNotEmpty()) {
                                IconButton(onClick = {
                                    onAction(SearchUiEvent.OnQueryChange(query = ""))
                                }) {
                                    Icon(
                                        imageVector = NextIcons.Close,
                                        contentDescription = stringResource(R.string.clear_history),
                                    )
                                }
                            } else if (state.isSearching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp,
                                )
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                onAction(SearchUiEvent.OnSearch(state.query))
                                keyboardController?.hide()
                            },
                        ),
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = Color.Transparent,
                            focusedBorderColor = Color.Transparent,
                            errorBorderColor = Color.Transparent,
                            disabledBorderColor = Color.Transparent,
                        ),
                    )
                },
                navigationIcon = {
                    FilledTonalIconButton(onClick = { onAction(SearchUiEvent.NavigateUp) }) {
                        Icon(
                            imageVector = NextIcons.ArrowBack,
                            contentDescription = stringResource(id = R.string.navigate_up),
                        )
                    }
                },
            )
        },
    ) { scaffoldPadding, _ ->
        val panelPadding = scaffoldPadding.copy(bottom = 0.dp)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(panelPadding)
                .consumeWindowInsets(panelPadding)
                .clip(NextListBackgroundShape)
                .background(MaterialTheme.colorScheme.background),
        ) {
            val contentPadding = PaddingValues(
                top = 8.dp,
                bottom = scaffoldPadding.calculateBottomPadding(),
            )
            if (state.query.isBlank()) {
                SuggestionsContent(
                    searchHistory = state.searchHistory,
                    popularFolders = state.popularFolders,
                    preferences = state.preferences,
                    contentPadding = contentPadding,
                    onHistoryItemClick = {
                        onAction(SearchUiEvent.OnHistoryItemClick(query = it))
                    },
                    onRemoveHistoryItem = {
                        onAction(SearchUiEvent.OnRemoveHistoryItem(query = it))
                    },
                    onClearHistory = { onAction(SearchUiEvent.OnClearHistory) },
                    onFolderClick = { onAction(SearchUiEvent.OpenFolder(path = it)) },
                )
            } else {
                SearchResultsContent(
                    mediaHolder = mediaHolder,
                    selectionManager = selectionManager,
                    focusState = focusState,
                    preferences = state.preferences,
                    isSearching = state.isSearching,
                    autoFocus = !isSearchFocused,
                    contentPadding = contentPadding,
                    onFolderClick = { onAction(SearchUiEvent.OpenFolder(path = it)) },
                    onVideoClick = { onAction(SearchUiEvent.PlayVideo(uri = it)) },
                )
            }
        }
    }
}

@Composable
private fun SuggestionsContent(
    searchHistory: List<String>,
    popularFolders: List<Folder>,
    preferences: ApplicationPreferences,
    contentPadding: PaddingValues = PaddingValues(),
    onHistoryItemClick: (String) -> Unit,
    onRemoveHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    onFolderClick: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = 16.dp,
        ) + contentPadding,
        verticalArrangement = Arrangement.spacedBy(MediaListItemSpacing),
    ) {
        if (searchHistory.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(
                            top = ListSectionFirstTopSpacing,
                            bottom = ListSectionBottomSpacing - MediaListItemSpacing,
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ListSectionTitle(
                        text = stringResource(R.string.recent_searches),
                        startPadding = 0.dp,
                        bottomPadding = 0.dp,
                    )
                    TextButton(onClick = onClearHistory) {
                        Text(text = stringResource(R.string.clear_history))
                    }
                }
            }

            itemsIndexed(
                items = searchHistory,
                key = { _, query -> "history_$query" },
            ) { index, query ->
                SearchHistoryItem(
                    query = query,
                    isFirstItem = index == 0,
                    isLastItem = index == searchHistory.lastIndex,
                    onClick = { onHistoryItemClick(query) },
                    onRemove = { onRemoveHistoryItem(query) },
                )
            }
        }

        if (popularFolders.isNotEmpty()) {
            val headerTopPadding = if (searchHistory.isEmpty()) {
                ListSectionFirstTopSpacing
            } else {
                ListSectionTopSpacing - MediaListItemSpacing
            }
            item {
                ListSectionTitle(
                    bottomPadding = ListSectionBottomSpacing - MediaListItemSpacing,
                    modifier = Modifier.padding(top = headerTopPadding),
                    text = stringResource(R.string.popular_folders),
                    startPadding = 16.dp,
                )
            }

            itemsIndexed(
                items = popularFolders,
                key = { _, folder -> "popular_${folder.path}" },
            ) { index, folder ->
                FolderItem(
                    folder = folder,
                    isRecentlyPlayedFolder = false,
                    preferences = preferences.copy(mediaLayoutMode = MediaLayoutMode.LIST),
                    modifier = Modifier.padding(horizontal = 8.dp),
                    isFirstItem = index == 0,
                    isLastItem = index == popularFolders.lastIndex,
                    onClick = { onFolderClick(folder.path) },
                )
            }
        }

        if (searchHistory.isEmpty() && popularFolders.isEmpty()) {
            item {
                NextEmptyState(
                    icon = NextIcons.Search,
                    title = stringResource(R.string.search_videos_and_folders),
                    modifier = Modifier.fillParentMaxHeight(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchHistoryItem(
    query: String,
    isFirstItem: Boolean,
    isLastItem: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    NextSegmentedListItem(
        modifier = Modifier.padding(horizontal = 8.dp),
        shapes = mediaListItemShapes(),
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        contentPadding = PaddingValues(
            horizontal = 16.dp,
            vertical = 12.dp,
        ),
        onClick = onClick,
        leadingContent = {
            Icon(
                imageVector = NextIcons.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(24.dp),
            ) {
                Icon(
                    imageVector = NextIcons.Close,
                    contentDescription = stringResource(R.string.delete),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        content = {
            Text(
                text = query,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
private fun SearchResultsContent(
    mediaHolder: MediaHolder,
    selectionManager: SelectionManager,
    focusState: RestorableFocusState,
    preferences: ApplicationPreferences,
    isSearching: Boolean,
    autoFocus: Boolean,
    contentPadding: PaddingValues = PaddingValues(),
    onFolderClick: (String) -> Unit,
    onVideoClick: (Uri) -> Unit,
) {
    AnimatedVisibility(
        visible = isSearching,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(top = 100.dp),
            contentAlignment = Alignment.TopCenter,
        ) { CircularProgressIndicator() }
    }

    AnimatedVisibility(
        visible = !isSearching,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        if (mediaHolder.folders.isEmpty() && mediaHolder.videos.isEmpty()) {
            NextEmptyState(
                icon = NextIcons.Search,
                title = stringResource(R.string.no_results_found),
                description = stringResource(R.string.no_results_hint),
                modifier = Modifier.fillMaxSize()
                    .padding(bottom = contentPadding.calculateBottomPadding()),
            )
        } else {
            MediaView(
                recentlyPlayedVideo = null,
                recentlyPlayedFolder = null,
                mediaHolder = mediaHolder,
                selectionManager = selectionManager,
                preferences = preferences,
                focusState = focusState,
                autoFocus = autoFocus,
                onFolderClick = onFolderClick,
                onVideoClick = onVideoClick,
                showHeaders = true,
                contentPadding = contentPadding + PaddingValues(bottom = 8.dp),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun SearchScreenEmptyPreview() {
    NextPlayerTheme {
        SearchScreenContent(
            state = SearchUiState(),
            onAction = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun SearchScreenWithHistoryPreview() {
    NextPlayerTheme {
        SearchScreenContent(
            onAction = {},
            state = SearchUiState(
                searchHistory = listOf(
                    "avengers",
                    "movie",
                    "trailer",
                ),
                popularFolders = listOf(
                    Folder(
                        name = "Movies",
                        path = "/storage/Movies",
                        dateModified = System.currentTimeMillis(),
                    ),
                    Folder(
                        name = "Downloads",
                        path = "/storage/Downloads",
                        dateModified = System.currentTimeMillis(),
                    ),
                ),
            ),
        )
    }
}

@PreviewLightDark
@Composable
private fun SearchScreenWithResultsPreview() {
    NextPlayerTheme {
        SearchScreenContent(
            onAction = {},
            state = SearchUiState(
                query = "movie",
                searchResults = SearchResults(
                    folders = listOf(
                        element = Folder(
                            name = "Movies",
                            path = "/storage/Movies",
                            dateModified = System.currentTimeMillis(),
                        ),
                    ),
                    videos = listOf(
                        Video.sample.copy(
                            nameWithExtension = "Movie_Clip.mp4",
                            uriString = "content://sample/movie_clip.mp4",
                        ),
                        Video.sample.copy(
                            nameWithExtension = "My_Movie.mp4",
                            uriString = "content://sample/my_movie.mp4",
                        ),
                    ),
                ),
            ),
        )
    }
}

@PreviewLightDark
@Composable
private fun SearchScreenNoResultsPreview() {
    NextPlayerTheme {
        SearchScreenContent(
            onAction = {},
            state = SearchUiState(
                query = "xyz123",
                searchResults = SearchResults(),
            ),
        )
    }
}
