package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.domain.MediaHolder
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.BindTopLevelBottomBarVisible
import dev.anilbeesetti.nextplayer.core.ui.components.BindTopLevelFab
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.TextIconToggleButton
import dev.anilbeesetti.nextplayer.core.ui.components.TopLevelFabKey
import dev.anilbeesetti.nextplayer.core.ui.components.rememberRestorableFocusState
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.composables.PermissionMissingView
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.preview.DayNightPreview
import dev.anilbeesetti.nextplayer.core.ui.preview.VideoPickerPreviewParameterProvider
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.CenterCircularProgressBar
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.MediaPickerQuickSettingsSheet
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.MediaView
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.NoVideosFound
import dev.anilbeesetti.nextplayer.feature.videopicker.extensions.name
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem
import dev.anilbeesetti.nextplayer.feature.videopicker.state.rememberSelectionManager
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedFolder
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedVideo

@Composable
fun MediaPickerScreen(viewModel: MediaPickerViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle(
        minActiveState = Lifecycle.State.RESUMED,
    )

    MediaPickerScreenContent(
        state = state,
        onAction = viewModel::onAction,
    )
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalPermissionsApi::class,
)
@Composable
internal fun MediaPickerScreenContent(
    state: MediaPickerUiState,
    onAction: (MediaPickerAction) -> Unit = {},
) {
    val selectionManager = rememberSelectionManager()
    val context = LocalContext.current
    val isTv = remember { context.isTelevision }
    val focusState = rememberRestorableFocusState()
    val hasMedia = (state.mediaDataState as? DataState.Success)?.value
        ?.let { it.folders.isNotEmpty() || it.videos.isNotEmpty() } == true
    val navigationBottomPadding = LocalNavigationBottomPadding.current

    // Re-enter the content region so its previously focused item is restored.
    val topBarDownModifier = if (isTv && hasMedia) {
        Modifier.focusProperties { down = focusState.requester }
    } else {
        Modifier
    }
    val isTopLevel = state.folderName == null
    val videoPillFocusRequester = remember { FocusRequester() }
    val headerDownModifier = if (isTv && isTopLevel) {
        Modifier.focusProperties { down = videoPillFocusRequester }
    } else {
        topBarDownModifier
    }
    val permissionState = rememberPermissionState(permission = storagePermission)
    var wasPermissionGranted by remember { mutableStateOf(permissionState.status.isGranted) }

    LaunchedEffect(permissionState.status.isGranted) {
        val isPermissionGranted = permissionState.status.isGranted
        if (isPermissionGranted && !wasPermissionGranted) {
            onAction(MediaPickerAction.OnPermissionAccepted)
        }
        wasPermissionGranted = isPermissionGranted
    }
    val lazyGridState = rememberLazyGridState()
    val selectVideoFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri -> uri?.let { onAction(MediaPickerAction.OnPlayVideo(uri = it)) } },
    )

    var showQuickSettings by rememberSaveable { mutableStateOf(value = false) }
    val mediaHolder = (state.mediaDataState as? DataState.Success)?.value
    val onFabClick = {
        val selectedItem = state.recentlyPlayedVideo?.toSelectedVideo()
            ?: mediaHolder?.folders?.firstOrNull()?.toSelectedFolder()
            ?: mediaHolder?.videos?.firstOrNull()?.toSelectedVideo()

        when (selectedItem) {
            is SelectionItem.Video -> onAction(
                MediaPickerAction.OnPlayVideo(selectedItem.uriString.toUri()),
            )

            is SelectionItem.Folder -> onAction(
                MediaPickerAction.PlaySelectedItems(selectionItems = setOf(element = selectedItem)),
            )

            null -> selectVideoFileLauncher.launch(input = "video/*")
        }
    }

    BindTopLevelBottomBarVisible(
        visible =
            state.folderName != null || !selectionManager.isInSelectionMode,
    )

    if (state.folderName == null) {
        BindTopLevelFab(
            key = TopLevelFabKey.MEDIA,
            icon = NextIcons.Play,
            onClick = onFabClick,
        )
    }

    MediaSelectionScaffold(
        state = state,
        mediaHolder = mediaHolder,
        selectionManager = selectionManager,
        topBarDownModifier = topBarDownModifier.tvFocusRing(isTv = isTv),
        onAction = onAction,
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer)) {
                NextTopAppBar(
                    title = state.folderName ?: stringResource(R.string.video),
                    isTopLevel = isTopLevel,
                    titleMaxLines = if (isTopLevel) 2 else 1,
                    navigationIcon = {
                        if (state.folderName != null) {
                            FilledTonalIconButton(
                                onClick = { onAction(MediaPickerAction.OnNavigateUpClick) },
                                modifier = headerDownModifier.tvFocusRing(isTv = isTv),
                            ) {
                                Icon(
                                    imageVector = NextIcons.ArrowBack,
                                    contentDescription = stringResource(id = R.string.navigate_up),
                                )
                            }
                        }
                    },
                    actions = {
                        NextTopAppBarAction(
                            onClick = { onAction(MediaPickerAction.OnSearchClick) },
                            modifier = headerDownModifier.tvFocusRing(isTv = isTv),
                        ) {
                            Icon(
                                imageVector = NextIcons.Search,
                                contentDescription = stringResource(id = R.string.search),
                            )
                        }
                        NextTopAppBarAction(
                            onClick = { showQuickSettings = true },
                            modifier = headerDownModifier.tvFocusRing(isTv = isTv),
                        ) {
                            Icon(
                                imageVector = NextIcons.Sort,
                                contentDescription = stringResource(id = R.string.menu),
                            )
                        }
                        NextTopAppBarAction(
                            onClick = { onAction(MediaPickerAction.OnSettingsClick) },
                            modifier = headerDownModifier.tvFocusRing(isTv = isTv),
                        ) {
                            Icon(
                                imageVector = NextIcons.Settings,
                                contentDescription = stringResource(id = R.string.settings),
                            )
                        }
                    },
                )
                if (isTopLevel) {
                    MediaViewModePills(
                        selectedMode = state.preferences.mediaViewMode,
                        onSelect = { onAction(MediaPickerAction.ChangeViewMode(it)) },
                        videoFocusRequester = videoPillFocusRequester,
                        downModifier = topBarDownModifier,
                        isTv = isTv,
                    )
                }
            }
        },
        floatingActionButton = {
            if (state.folderName != null && !selectionManager.isInSelectionMode) {
                FloatingActionButton(
                    onClick = onFabClick,
                    modifier = Modifier
                        .tvFocusRing(shape = MaterialTheme.shapes.large)
                        .focusProperties { if (isTv && hasMedia) up = focusState.requester },
                    shape = MaterialTheme.shapes.large,
                ) {
                    Icon(
                        imageVector = NextIcons.Play,
                        contentDescription = stringResource(R.string.play),
                    )
                }
            }
        },
    ) { scaffoldPadding ->
        val panelPadding = scaffoldPadding.copy(bottom = 0.dp)
        Box(
            Modifier
                .fillMaxSize()
                .padding(panelPadding)
                .consumeWindowInsets(panelPadding)
                .clip(NextListBackgroundShape)
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (!permissionState.status.isGranted) {
                PermissionMissingView(
                    isGranted = permissionState.status.isGranted,
                    showRationale = permissionState.status.shouldShowRationale,
                    permission = permissionState.permission,
                    launchPermissionRequest = { permissionState.launchPermissionRequest() },
                ) {}
                return@MediaSelectionScaffold
            }
            when (state.mediaDataState) {
                is DataState.Error -> {
                }

                is DataState.Loading -> {
                    CenterCircularProgressBar()
                }

                is DataState.Success -> {
                    val successContent: @Composable () -> Unit = {
                        val updatedScaffoldPadding = PaddingValues(
                            bottom =
                                scaffoldPadding.calculateBottomPadding() + navigationBottomPadding,
                        )
                        val mediaHolder = state.mediaDataState.value
                        if (mediaHolder == null ||
                            (mediaHolder.folders.isEmpty() && mediaHolder.videos.isEmpty())
                        ) {
                            NoVideosFound(contentPadding = updatedScaffoldPadding)
                        } else {
                            MediaView(
                                recentlyPlayedVideo = state.recentlyPlayedVideo,
                                recentlyPlayedFolder = state.recentlyPlayedFolder,
                                mediaHolder = mediaHolder,
                                preferences = state.preferences,
                                onFolderClick = {
                                    onAction(MediaPickerAction.OnFolderClick(folderPath = it))
                                },
                                onVideoClick = {
                                    onAction(MediaPickerAction.OnPlayVideo(uri = it))
                                },
                                selectionManager = selectionManager,
                                lazyGridState = lazyGridState,
                                focusState = focusState,
                                contentPadding = updatedScaffoldPadding,
                            )
                        }
                    }
                    if (isTv) {
                        successContent()
                    } else {
                        val pullToRefreshState = rememberPullToRefreshState()
                        PullToRefreshBox(
                            isRefreshing = state.refreshing,
                            onRefresh = { onAction(MediaPickerAction.Refresh) },
                            state = pullToRefreshState,
                            indicator = {
                                PullToRefreshDefaults.LoadingIndicator(
                                    state = pullToRefreshState,
                                    isRefreshing = state.refreshing,
                                    modifier = Modifier.align(Alignment.TopCenter),
                                )
                            },
                        ) { successContent() }
                    }
                }
            }
        }
    }

    if (showQuickSettings) {
        MediaPickerQuickSettingsSheet(
            applicationPreferences = state.preferences,
            onDismiss = { showQuickSettings = false },
            updatePreferences = { onAction(MediaPickerAction.UpdateMenu(preferences = it)) },
        )
    }
}

@Composable
private fun MediaViewModePills(
    selectedMode: MediaViewMode,
    onSelect: (MediaViewMode) -> Unit,
    videoFocusRequester: FocusRequester,
    downModifier: Modifier,
    isTv: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(
                start = 16.dp,
                end = 16.dp,
                bottom = 8.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            MediaViewMode.VIDEOS,
            MediaViewMode.FOLDERS,
            MediaViewMode.FOLDER_TREE,
        ).forEach { mode ->
            val selected = mode == selectedMode
            val focusModifier = if (mode == MediaViewMode.VIDEOS && isTv) {
                Modifier.focusRequester(videoFocusRequester)
            } else {
                Modifier
            }
            Surface(
                selected = selected,
                onClick = { onSelect(mode) },
                modifier = focusModifier
                    .then(downModifier)
                    .tvFocusRing(
                        isTv = isTv,
                        color = colors.onSurface,
                    )
                    .heightIn(min = 48.dp)
                    .semantics { role = Role.Tab },
                shape = CircleShape,
                color = if (selected) colors.primary else colors.background,
                contentColor = if (selected) colors.onPrimary else colors.onSurface,
            ) {
                Box(
                    modifier = Modifier.padding(
                        horizontal = 20.dp,
                        vertical = 8.dp,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = mode.name(),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

@PreviewScreenSizes
@PreviewLightDark
@Composable
private fun MediaPickerScreenPreview(
    @PreviewParameter(VideoPickerPreviewParameterProvider::class)
    videos: List<Video>,
) {
    NextPlayerTheme {
        MediaPickerScreenContent(
            state = MediaPickerUiState(
                folderName = null,
                mediaDataState = DataState.Success(
                    value = MediaHolder(
                        folders = listOf(
                            Folder(
                                name = "Folder 1",
                                path = "/root/folder1",
                                dateModified = System.currentTimeMillis(),
                            ),
                            Folder(
                                name = "Folder 2",
                                path = "/root/folder2",
                                dateModified = System.currentTimeMillis(),
                            ),
                        ),
                        videos = videos,
                    ),
                ),
                preferences = ApplicationPreferences().copy(
                    mediaViewMode = MediaViewMode.FOLDER_TREE,
                    mediaLayoutMode = MediaLayoutMode.GRID,
                ),
            ),
        )
    }
}

@Preview
@Composable
private fun ButtonPreview() {
    Surface {
        TextIconToggleButton(
            text = "Title",
            icon = NextIcons.Title,
            onClick = {},
        )
    }
}

@DayNightPreview
@Composable
private fun MediaPickerNoVideosFoundPreview() {
    NextPlayerTheme {
        Surface {
            MediaPickerScreenContent(
                state = MediaPickerUiState(
                    folderName = null,
                    mediaDataState = DataState.Success(value = null),
                    preferences = ApplicationPreferences(),
                ),
            )
        }
    }
}

@DayNightPreview
@Composable
private fun MediaPickerLoadingPreview() {
    NextPlayerTheme {
        Surface {
            MediaPickerScreenContent(
                state = MediaPickerUiState(
                    folderName = null,
                    mediaDataState = DataState.Loading,
                    preferences = ApplicationPreferences(),
                ),
            )
        }
    }
}
