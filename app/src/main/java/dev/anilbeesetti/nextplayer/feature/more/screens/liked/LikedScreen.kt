package dev.anilbeesetti.nextplayer.feature.more.screens.liked

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.domain.MediaHolder
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.MediaListItemSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextListViewportShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.SortSheet
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.components.rememberScrollToTopOnSort
import dev.anilbeesetti.nextplayer.core.ui.components.rememberTvListFocusRequester
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusDown
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.listActionLabelStyle
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.CenterCircularProgressBar
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.MediaDragSelection
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.VideoListItem
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerAction
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerActionsHorizontalPadding
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerUiState
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerViewModel
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaSelectionScaffold
import dev.anilbeesetti.nextplayer.feature.videopicker.state.rememberSelectionManager
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedVideo

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LikedScreen(
    viewModel: LikedViewModel,
    pickerViewModel: MediaPickerViewModel,
    onNavigateUp: () -> Unit,
    onPlayVideos: (List<String>, String?) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pickerState by pickerViewModel.state.collectAsStateWithLifecycle()
    LikedScreenContent(
        state = state,
        pickerState = pickerState,
        onNavigateUp = onNavigateUp,
        onPlay = {
            viewModel.play(
                it,
                onPlayVideos,
            )
        },
        onSort = viewModel::changeSort,
        onSelectionAction = pickerViewModel::onAction,
    )
}

@Composable
internal fun LikedScreenContent(
    state: LikedUiState,
    pickerState: MediaPickerUiState,
    onNavigateUp: () -> Unit,
    onPlay: (String?) -> Unit,
    onSort: (Sort) -> Unit = {},
    onSelectionAction: (MediaPickerAction) -> Unit,
) {
    val preferences = pickerState.preferences
    val focusRequester = rememberTvListFocusRequester()
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    val sort = state.sort
    val data = state.data
    val sortedVideos = data.result.orEmpty()
    val sortedUris = remember(sortedVideos) { sortedVideos.map(Video::uriString) }

    val mediaHolder = remember(sortedVideos) {
        MediaHolder(
            videos = sortedVideos,
            folders = emptyList(),
        )
    }
    val selectionManager = rememberSelectionManager()
    val listState = rememberLazyListState()
    val scrollToTopOnSort = rememberScrollToTopOnSort(
        appliedSort = sort,
        state = listState,
    )
    val hapticFeedback = LocalHapticFeedback.current
    val dragSelection = remember(
        sortedVideos,
        selectionManager,
    ) {
        MediaDragSelection(
            { sortedVideos.map(Video::toSelectedVideo) },
            selectionManager,
        )
    }

    LaunchedEffect(
        data,
        sortedUris,
    ) {
        if (data !is DataState.Loading) {
            val visibleUris = sortedUris.toHashSet()
            selectionManager.retainSelection { it.id in visibleUris }
        }
    }

    MediaSelectionScaffold(
        contentWindowInsets = playbackScreenInsets(),
        state = pickerState,
        mediaHolder = mediaHolder,
        selectionManager = selectionManager,
        onAction = onSelectionAction,
        topBarDownModifier = Modifier.tvFocusDown(focusRequester),
        topBar = {
            NextTopAppBar(
                title = stringResource(R.string.liked),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = {
                            if (selectionManager.isInSelectionMode) {
                                selectionManager.exitSelectionMode()
                            } else {
                                onNavigateUp()
                            }
                        },
                        modifier = Modifier.tvFocusDown(focusRequester),
                    ) {
                        Icon(
                            imageVector = NextIcons.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_up),
                        )
                    }
                },
            )
        },
        listActions = {
            LikedListActions(
                canShuffle = sortedUris.isNotEmpty(),
                onShuffle = { onPlay(null) },
                onSort = { showSortSheet = true },
            )
        },
    ) { scaffoldPadding, listActions ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding.copy(bottom = 0.dp))
                .clip(NextListBackgroundShape)
                .background(MaterialTheme.colorScheme.background)
                .tvListFocus(focusRequester),
        ) {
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
            when {
                data is DataState.Loading -> CenterCircularProgressBar()

                data is DataState.Error -> NextEmptyState(
                    icon = NextIcons.Info,
                    title = stringResource(R.string.liked_load_error),
                    modifier = Modifier.weight(1f).padding(
                        bottom = scaffoldPadding.calculateBottomPadding(),
                    ),
                )

                sortedVideos.isEmpty() -> NextEmptyState(
                    icon = NextIcons.Favorite,
                    title = stringResource(R.string.liked_empty_title),
                    description = stringResource(R.string.liked_empty_description),
                    modifier = Modifier.weight(1f).padding(
                        bottom = scaffoldPadding.calculateBottomPadding(),
                    ),
                )

                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .clip(NextListViewportShape)
                        .then(
                            dragSelection.gestureModifier(listState) {
                                listState.layoutInfo.afterContentPadding
                            },
                        ),
                    contentPadding = PaddingValues(
                        top = 4.dp,
                        bottom = 8.dp + scaffoldPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(MediaListItemSpacing),
                ) {
                    itemsIndexed(
                        items = sortedVideos,
                        key = { _, video -> video.uriString },
                    ) { index, video ->
                        VideoListItem(
                            video = video,
                            preferences = preferences,
                            modifier = dragSelection.trackCell(video.uriString),
                            selectionNumber = selectionManager.selectionNumber(video.uriString),
                            isRecentlyPlayedVideo = false,
                            isFirstItem = index == 0,
                            isLastItem = index == sortedVideos.lastIndex,
                            onClick = {
                                if (selectionManager.isInSelectionMode) {
                                    selectionManager.toggleVideoSelection(video)
                                } else {
                                    onPlay(video.uriString)
                                }
                            },
                            onLongClick = {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectionManager.toggleVideoSelection(video)
                                dragSelection.arm(video.toSelectedVideo())
                            },
                        )
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        SortSheet(
            sort = sort,
            sortOptions = listOf(
                Sort.By.DATE,
                Sort.By.TITLE,
                Sort.By.LENGTH,
                Sort.By.SIZE,
            ),
            onSortChange = {
                scrollToTopOnSort(it)
                onSort(it)
            },
            onDismiss = { showSortSheet = false },
            dateLabel = R.string.date_liked,
        )
    }
}

@Composable
private fun LikedListActions(canShuffle: Boolean, onShuffle: () -> Unit, onSort: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MediaPickerActionsHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalButton(
            onClick = onShuffle,
            enabled = canShuffle,
            modifier = Modifier.tvFocusRing(),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = colors.tertiaryContainer,
                contentColor = colors.onTertiaryContainer,
            ),
            contentPadding = PaddingValues(horizontal = 14.dp),
        ) {
            Icon(
                imageVector = NextIcons.Shuffle,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(6.dp))
            Text(
                text = stringResource(R.string.playlist_shuffle),
                style = listActionLabelStyle,
            )
        }
        Spacer(Modifier.weight(1f))
        FilledTonalIconButton(
            onClick = onSort,
            modifier = Modifier.tvFocusRing().size(42.dp),
        ) {
            Icon(
                imageVector = NextIcons.Sort,
                contentDescription = stringResource(R.string.sort_by),
            )
        }
    }
}
