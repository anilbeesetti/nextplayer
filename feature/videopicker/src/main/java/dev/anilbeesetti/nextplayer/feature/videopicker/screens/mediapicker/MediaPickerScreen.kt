package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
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
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextListViewportShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.TextIconToggleButton
import dev.anilbeesetti.nextplayer.core.ui.components.TopAppBarActionStyle
import dev.anilbeesetti.nextplayer.core.ui.components.nextTopAppBarTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.components.nextTopLevelAppBarTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.components.rememberRestorableFocusState
import dev.anilbeesetti.nextplayer.core.ui.components.rememberScrollToTopOnSort
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.composables.PermissionDetailView
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.preview.DayNightPreview
import dev.anilbeesetti.nextplayer.core.ui.preview.VideoPickerPreviewParameterProvider
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.core.ui.theme.listActionLabelStyle
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.CenterCircularProgressBar
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.MediaPickerQuickSettingsSheet
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.MediaView
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.NoVideosFound
import dev.anilbeesetti.nextplayer.feature.videopicker.state.rememberSelectionManager
import kotlinx.coroutines.delay

@Composable
fun MediaPickerScreen(viewModel: MediaPickerViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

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
    val filePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            uri?.let { onAction(MediaPickerAction.OnPlayVideo(it)) }
        }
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
    val permissionState = rememberPermissionState(permission = storagePermission)
    val quickSettingsFocusRequester = remember { FocusRequester() }
    val headerDownModifier = if (isTv && permissionState.status.isGranted &&
        !selectionManager.isInSelectionMode
    ) {
        Modifier.focusProperties { down = quickSettingsFocusRequester }
    } else {
        topBarDownModifier
    }
    var wasPermissionGranted by remember { mutableStateOf(permissionState.status.isGranted) }

    LaunchedEffect(permissionState.status.isGranted) {
        val isPermissionGranted = permissionState.status.isGranted
        if (isPermissionGranted && !wasPermissionGranted) {
            onAction(MediaPickerAction.OnPermissionAccepted)
        }
        wasPermissionGranted = isPermissionGranted
    }
    val lazyGridState = rememberLazyGridState()
    var showQuickSettings by rememberSaveable { mutableStateOf(value = false) }
    val mediaHolder = (state.mediaDataState as? DataState.Success)?.value
    val scrollToTopOnSort = rememberScrollToTopOnSort(
        appliedSort = mediaHolder?.sort,
        state = lazyGridState,
    )
    val resumeAction = state.recentlyPlayedVideo?.let {
        MediaPickerAction.OnPlayVideo(it.uriString.toUri())
    }
    val isRoot = state.folderName == null
    MediaSelectionScaffold(
        state = state,
        mediaHolder = mediaHolder,
        selectionManager = selectionManager,
        topBarDownModifier = topBarDownModifier.tvFocusRing(isTv = isTv),
        onAction = onAction,
        topBar = {
            NextTopAppBar(
                title = state.folderName ?: stringResource(R.string.videos),
                titleStyle = if (isRoot) {
                    nextTopLevelAppBarTitleStyle
                } else {
                    nextTopAppBarTitleStyle
                },
                titleMaxLines = if (isRoot) 2 else 1,
                navigationIcon = {
                    if (!isRoot) {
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
                    if (isRoot) {
                        NextTopAppBarAction(
                            onClick = { filePicker.launch(input = "video/*") },
                            modifier = headerDownModifier.tvFocusRing(isTv = isTv),
                        ) {
                            Icon(
                                imageVector = NextIcons.FileOpen,
                                contentDescription = stringResource(R.string.pick_file),
                            )
                        }
                    }
                    NextTopAppBarAction(
                        onClick = { onAction(MediaPickerAction.OnSearchClick) },
                        style = if (isRoot) {
                            TopAppBarActionStyle.PRIMARY
                        } else {
                            TopAppBarActionStyle.PLAIN
                        },
                        modifier = headerDownModifier.tvFocusRing(isTv = isTv),
                    ) {
                        Icon(
                            imageVector = NextIcons.Search,
                            contentDescription = stringResource(id = R.string.search),
                        )
                    }
                    NextTopAppBarAction(
                        onClick = { onAction(MediaPickerAction.OnSettingsClick) },
                        style = if (isRoot) {
                            TopAppBarActionStyle.PRIMARY
                        } else {
                            TopAppBarActionStyle.TONAL
                        },
                        modifier = headerDownModifier.tvFocusRing(isTv = isTv),
                    ) {
                        Icon(
                            imageVector = NextIcons.Settings,
                            contentDescription = stringResource(id = R.string.settings),
                        )
                    }
                },
            )
        },
        listActions = {
            MediaPickerListActions(
                onResume = resumeAction?.let { action -> { onAction(action) } },
                canShuffle = hasMedia,
                onShuffle = { onAction(MediaPickerAction.Shuffle) },
                onQuickSettings = { showQuickSettings = true },
                quickSettingsFocusRequester = quickSettingsFocusRequester,
                focusModifier = topBarDownModifier,
                isTv = isTv,
            )
        },
    ) { scaffoldPadding, listActions ->
        val panelPadding = scaffoldPadding.copy(bottom = 0.dp)
        Column(
            Modifier
                .fillMaxSize()
                .padding(panelPadding)
                .consumeWindowInsets(panelPadding)
                .clip(NextListBackgroundShape)
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (!permissionState.status.isGranted) {
                PermissionDetailView(
                    text = stringResource(R.string.video_access_description),
                    onRequestVideoAccess = permissionState::launchPermissionRequest,
                )
                return@MediaSelectionScaffold
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = 13.dp,
                        bottom = 8.dp,
                    )
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                listActions()
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (state.mediaDataState) {
                    is DataState.Error -> {
                    }

                    is DataState.Loading -> {
                        var showProgress by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) {
                            delay(150)
                            showProgress = true
                        }
                        if (showProgress) CenterCircularProgressBar()
                    }

                    is DataState.Success -> {
                        val successContent: @Composable () -> Unit = {
                            val updatedScaffoldPadding = PaddingValues(
                                bottom =
                                    scaffoldPadding.calculateBottomPadding() +
                                        navigationBottomPadding,
                            )
                            val mediaHolder = state.mediaDataState.value
                            if (mediaHolder == null ||
                                (mediaHolder.folders.isEmpty() && mediaHolder.videos.isEmpty())
                            ) {
                                NoVideosFound(contentPadding = updatedScaffoldPadding)
                            } else {
                                MediaView(
                                    modifier = Modifier.clip(NextListViewportShape),
                                    recentlyPlayedVideo = state.recentlyPlayedVideo,
                                    recentlyPlayedFolder = state.recentlyPlayedFolder,
                                    mediaHolder = mediaHolder,
                                    preferences = state.preferences,
                                    showListItemBackgrounds =
                                        state.preferences.showVideoListItemBackgrounds,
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
    }

    if (showQuickSettings) {
        MediaPickerQuickSettingsSheet(
            applicationPreferences = state.preferences,
            onDismiss = { showQuickSettings = false },
            updatePreferences = { onAction(MediaPickerAction.UpdateMenu(transform = it)) },
            onSortChange = scrollToTopOnSort,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaPickerListActions(
    onResume: (() -> Unit)?,
    canShuffle: Boolean,
    onShuffle: () -> Unit,
    onQuickSettings: () -> Unit,
    focusModifier: Modifier,
    quickSettingsFocusRequester: FocusRequester,
    isTv: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val buttonHeight = 42.dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MediaPickerActionsHorizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            SplitButtonLayout(
                spacing = 4.dp,
                leadingButton = {
                    SplitButtonDefaults.TonalLeadingButton(
                        onClick = onShuffle,
                        enabled = canShuffle,
                        modifier = focusModifier.tvFocusRing(
                            isTv = isTv,
                            shape = SplitButtonDefaults.leadingButtonShapesFor(
                                SplitButtonDefaults.SmallContainerHeight,
                            ).shape,
                        ),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.tertiaryContainer,
                            contentColor = colors.onTertiaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.playlist_shuffle),
                            style = listActionLabelStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                trailingButton = {
                    SplitButtonDefaults.TrailingButton(
                        onClick = { onResume?.invoke() },
                        enabled = onResume != null,
                        modifier = focusModifier.tvFocusRing(
                            isTv = isTv,
                            shape = SplitButtonDefaults.trailingButtonShapesFor(
                                SplitButtonDefaults.SmallContainerHeight,
                            ).shape,
                        ),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.secondaryContainer,
                            contentColor = colors.onSecondaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(
                            imageVector = NextIcons.Play,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.resume),
                            style = listActionLabelStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            )
        }
        FilledTonalIconButton(
            onClick = onQuickSettings,
            modifier = Modifier.focusRequester(quickSettingsFocusRequester)
                .then(focusModifier)
                .tvFocusRing(isTv = isTv)
                .size(buttonHeight),
        ) {
            Icon(
                imageVector = NextIcons.Sort,
                contentDescription = stringResource(R.string.quick_settings),
            )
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
