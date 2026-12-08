package dev.anilbeesetti.nextplayer.feature.more.screens.liked

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.reversedCompat
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextListViewportShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.SortSheet
import dev.anilbeesetti.nextplayer.core.ui.components.rememberTvListFocusRequester
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusDown
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.CenterCircularProgressBar
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.VideoListItem
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerActionsHorizontalPadding

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LikedScreen(
    viewModel: LikedViewModel,
    onNavigateUp: () -> Unit,
    onPlayVideos: (List<String>, String?) -> Unit,
) {
    val data by viewModel.videos.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val focusRequester = rememberTvListFocusRequester()
    var sortBy by rememberSaveable { mutableStateOf(Sort.By.DATE) }
    var sortOrder by rememberSaveable { mutableStateOf(Sort.Order.DESCENDING) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    val sort = Sort(
        by = sortBy,
        order = sortOrder,
    )
    val sortedVideos = remember(
        data,
        preferences.excludeFolders,
        sort,
    ) {
        data.result.orEmpty()
            .filterNot { it.parentPath in preferences.excludeFolders }
            .sortedWith(sort.likedVideoComparator())
    }
    val sortedUris = remember(sortedVideos) { sortedVideos.map(Video::uriString) }

    Scaffold(
        topBar = {
            NextTopAppBar(
                title = stringResource(R.string.liked),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = onNavigateUp,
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
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { scaffoldPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding.copy(bottom = 0.dp))
                .clip(NextListBackgroundShape)
                .background(MaterialTheme.colorScheme.background)
                .tvListFocus(focusRequester),
        ) {
            LikedListActions(
                canShuffle = sortedUris.isNotEmpty(),
                onShuffle = {
                    onPlayVideos(
                        sortedUris.shuffled(),
                        null,
                    )
                },
                onSort = { showSortSheet = true },
            )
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
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .clip(NextListViewportShape),
                    contentPadding = PaddingValues(
                        top = 4.dp,
                        bottom = 8.dp + scaffoldPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(
                        items = sortedVideos,
                        key = { _, video -> video.uriString },
                    ) { index, video ->
                        VideoListItem(
                            video = video,
                            preferences = preferences,
                            isRecentlyPlayedVideo = false,
                            isFirstItem = index == 0,
                            isLastItem = index == sortedVideos.lastIndex,
                            onClick = {
                                onPlayVideos(
                                    sortedUris,
                                    video.uriString,
                                )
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
            onSortByChange = { sortBy = it },
            onOrderChange = { sortOrder = it },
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
            .padding(
                start = MediaPickerActionsHorizontalPadding,
                top = 13.dp,
                end = MediaPickerActionsHorizontalPadding,
                bottom = 8.dp,
            )
            .heightIn(min = 48.dp),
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
            Text(text = stringResource(R.string.playlist_shuffle))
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

internal fun Sort.likedVideoComparator(): Comparator<Video> {
    if (by != Sort.By.DATE) return videoComparator()
    val comparator = compareBy<Video> { it.likedAt }.thenBy { it.uriString }
    return if (order == Sort.Order.DESCENDING) comparator.reversedCompat() else comparator
}
