package dev.anilbeesetti.nextplayer.feature.more.screens.trash

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.reversedCompat
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.SortSheet
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.nextTopAppBarTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.components.nextTopLevelAppBarTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.feature.more.components.moreListBottomPadding
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.CenterCircularProgressBar
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.MediaDragSelection
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.VideoListItem
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.AnimatedMediaSelectionToolbar
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerActionsHorizontalPadding
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaSelectionToolbar
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem
import dev.anilbeesetti.nextplayer.feature.videopicker.state.rememberSelectionManager
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedVideo
import kotlinx.coroutines.delay

@Composable
fun TrashScreen(viewModel: TrashViewModel, tabs: (@Composable () -> Unit)? = null) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    TrashScreenContent(
        state = state,
        onAction = viewModel::onAction,
        tabs = tabs,
    )
}

@Composable
internal fun TrashScreenContent(
    state: TrashUiState,
    tabs: (@Composable () -> Unit)? = null,
    onAction: (TrashAction) -> Unit,
) {
    val selectionManager = rememberSelectionManager()
    val navigationBottomPadding = LocalNavigationBottomPadding.current
    var sortBy by rememberSaveable { mutableStateOf(Sort.By.DATE) }
    var sortOrder by rememberSaveable { mutableStateOf(Sort.Order.DESCENDING) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    var pendingDeletion by remember { mutableStateOf<Set<SelectionItem>?>(null) }
    val sort = Sort(
        sortBy,
        sortOrder,
    )
    val videos = state.videos.result.orEmpty()
    val sortedVideos = remember(
        videos,
        sort,
    ) { videos.sortedForTrash(sort) }
    val listState = rememberLazyListState()
    val dragSelection = remember(
        sortedVideos,
        selectionManager,
    ) {
        MediaDragSelection(
            sortedVideos.map { it.toSelectedVideo() },
            selectionManager,
        )
    }
    val hapticFeedback = LocalHapticFeedback.current
    val nowSeconds by produceState(
        System.currentTimeMillis() / 1000,
        videos.isNotEmpty(),
    ) {
        while (videos.isNotEmpty()) {
            delay(60_000)
            value = System.currentTimeMillis() / 1000
        }
    }

    LaunchedEffect(videos) {
        val ids = videos.mapTo(mutableSetOf()) { it.uriString }
        selectionManager.retainSelection { it.id in ids }
    }

    BackHandler(enabled = selectionManager.isInSelectionMode) {
        selectionManager.exitSelectionMode()
    }

    Scaffold(
        topBar = {
            Column {
                NextTopAppBar(
                    title = {
                        Column {
                            val title = if (tabs == null) R.string.trash else R.string.more
                            val titleStyle = if (tabs == null) {
                                nextTopAppBarTitleStyle
                            } else {
                                nextTopLevelAppBarTitleStyle
                            }
                            Text(
                                text = stringResource(title),
                                style = titleStyle,
                            )
                            Text(
                                text = stringResource(
                                    R.string.trash_retention,
                                    30,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        if (tabs == null) {
                            FilledTonalIconButton(
                                onClick = { onAction(TrashAction.NavigateUp) },
                                modifier = Modifier.tvFocusRing(),
                            ) {
                                Icon(
                                    imageVector = NextIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.navigate_up),
                                )
                            }
                        }
                    },
                )
                tabs?.invoke()
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { scaffoldPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding.copy(bottom = 0.dp))
                .clip(NextListBackgroundShape)
                .background(MaterialTheme.colorScheme.background),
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
                AnimatedMediaSelectionToolbar(
                    selectionCount = selectionManager.selectionItems.size
                        .takeIf { selectionManager.isInSelectionMode },
                    normalActions = {
                        TrashListActions(
                            enabled = videos.isNotEmpty(),
                            onDeleteAll = {
                                pendingDeletion =
                                    videos.mapTo(linkedSetOf()) { it.toSelectedVideo() }
                            },
                            onSort = { showSortSheet = true },
                        )
                    },
                ) { count ->
                    MediaSelectionToolbar(
                        selectionCount = count,
                        totalItemsSize = videos.size,
                        selectionManager = selectionManager,
                        onSelectAll = { sortedVideos.forEach(selectionManager::selectVideo) },
                        modifier = Modifier.padding(
                            horizontal = MediaPickerActionsHorizontalPadding,
                        ),
                        focusModifier = Modifier.tvFocusRing(),
                    ) {
                        TrashSelectionActions(
                            enabled = count > 0,
                            onRestore = {
                                onAction(TrashAction.Restore(selectionManager.selectionItems))
                                selectionManager.exitSelectionMode()
                            },
                            onDelete = { pendingDeletion = selectionManager.selectionItems },
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (val data = state.videos) {
                    DataState.Loading -> CenterCircularProgressBar()

                    is DataState.Error -> Text(
                        text = data.value.message.orEmpty(),
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.error,
                    )

                    is DataState.Success -> if (sortedVideos.isEmpty()) {
                        TrashEmptyState()
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().then(
                                dragSelection.gestureModifier(listState) {
                                    listState.layoutInfo.afterContentPadding
                                },
                            ),
                            contentPadding = PaddingValues(
                                start = 8.dp,
                                top = 8.dp,
                                end = 8.dp,
                                bottom = if (tabs == null) {
                                    8.dp + navigationBottomPadding
                                } else {
                                    scaffoldPadding.moreListBottomPadding(navigationBottomPadding)
                                },
                            ),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            itemsIndexed(
                                sortedVideos,
                                key = { _, video -> video.uriString },
                            ) { index, video ->
                                VideoListItem(
                                    video = video,
                                    isRecentlyPlayedVideo = false,
                                    preferences = state.preferences,
                                    modifier = dragSelection.trackCell(video.uriString),
                                    extraTag = trashExpirationText(
                                        video,
                                        nowSeconds,
                                    ),
                                    selectionNumber = selectionManager.selectionNumber(
                                        video.uriString,
                                    ),
                                    isFirstItem = index == 0,
                                    isLastItem = index == sortedVideos.lastIndex,
                                    onClick = {
                                        if (selectionManager.isInSelectionMode) {
                                            selectionManager.toggleVideoSelection(video)
                                        } else {
                                            onAction(TrashAction.PlayVideo(video.uriString))
                                        }
                                    },
                                    onLongClick = {
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.LongPress,
                                        )
                                        selectionManager.toggleVideoSelection(video)
                                        dragSelection.arm(video.toSelectedVideo())
                                    },
                                )
                            }
                        }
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
            dateLabel = R.string.date_deleted,
        )
    }

    pendingDeletion?.let { items ->
        ExpressiveDialog(
            title = stringResource(R.string.delete_permanently),
            onDismissRequest = { pendingDeletion = null },
        ) {
            Text(
                text = pluralStringResource(
                    R.plurals.trash_delete_confirmation,
                    items.size,
                    items.size,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    space = 8.dp,
                    alignment = Alignment.End,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = { pendingDeletion = null },
                    modifier = Modifier.tvFocusRing(),
                ) { Text(text = stringResource(R.string.cancel)) }
                Button(
                    colors = destructiveButtonColors(),
                    modifier = Modifier.tvFocusRing(),
                    onClick = {
                        val trashedIds = videos.mapTo(mutableSetOf()) { it.uriString }
                        val stillTrashed = items.filterTo(linkedSetOf()) { it.id in trashedIds }
                        if (stillTrashed.isNotEmpty()) {
                            onAction(TrashAction.DeletePermanently(stillTrashed))
                        }
                        selectionManager.exitSelectionMode()
                        pendingDeletion = null
                    },
                ) { Text(text = stringResource(R.string.delete)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TrashSelectionActions(enabled: Boolean, onRestore: () -> Unit, onDelete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val buttonColors = ButtonDefaults.filledTonalButtonColors(
        containerColor = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    )
    val contentPadding = PaddingValues(horizontal = 12.dp)
    SplitButtonLayout(
        spacing = 4.dp,
        leadingButton = {
            SplitButtonDefaults.TonalLeadingButton(
                onClick = onRestore,
                enabled = enabled,
                modifier = Modifier.tvFocusRing(
                    shape = SplitButtonDefaults.leadingButtonShapesFor(
                        SplitButtonDefaults.SmallContainerHeight,
                    ).shape,
                ),
                colors = buttonColors,
                contentPadding = contentPadding,
            ) {
                Icon(
                    NextIcons.History,
                    contentDescription = stringResource(R.string.restore),
                )
            }
        },
        trailingButton = {
            SplitButtonDefaults.TrailingButton(
                onClick = onDelete,
                enabled = enabled,
                modifier = Modifier.tvFocusRing(
                    shape = SplitButtonDefaults.trailingButtonShapesFor(
                        SplitButtonDefaults.SmallContainerHeight,
                    ).shape,
                ),
                colors = buttonColors,
                contentPadding = contentPadding,
            ) {
                Icon(
                    NextIcons.Delete,
                    contentDescription = stringResource(R.string.delete),
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TrashListActions(enabled: Boolean, onDeleteAll: () -> Unit, onSort: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            horizontal = MediaPickerActionsHorizontalPadding,
        ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalButton(
            onClick = onDeleteAll,
            enabled = enabled,
            modifier = Modifier.tvFocusRing(),
            shapes = ButtonDefaults.shapes(),
            colors = destructiveButtonColors(),
            contentPadding = PaddingValues(horizontal = 14.dp),
        ) {
            Icon(
                NextIcons.DeleteSweep,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(6.dp))
            Text(text = stringResource(R.string.delete_all))
        }
        FilledTonalIconButton(
            onClick = onSort,
            modifier = Modifier.tvFocusRing().size(42.dp),
        ) {
            Icon(
                NextIcons.Sort,
                contentDescription = stringResource(R.string.sort_by),
            )
        }
    }
}

@Composable
private fun trashExpirationText(video: Video, nowSeconds: Long): String {
    val expiry = video.expiresAtEpochSeconds ?: return stringResource(R.string.trash_expiry_unknown)
    val totalSeconds = expiry - nowSeconds
    if (totalSeconds <= 0) return stringResource(R.string.trash_expiry_due)
    val days = ((totalSeconds - 1) / (24 * 60 * 60) + 1).coerceAtMost(
        Int.MAX_VALUE.toLong(),
    ).toInt()
    return pluralStringResource(
        R.plurals.trash_deletes_in_days,
        days,
        days,
    )
}

private fun List<Video>.sortedForTrash(sort: Sort): List<Video> {
    if (sort.by != Sort.By.DATE) return sortedWith(sort.videoComparator())
    val byExpiry = compareBy<Video> { it.expiresAtEpochSeconds }
    val byDateDeleted = if (sort.order ==
        Sort.Order.ASCENDING
    ) {
        byExpiry
    } else {
        byExpiry.reversedCompat()
    }
    // MediaStore exposes expiration, which is calculated when a video is moved to Trash.
    return sortedWith(compareBy<Video> { it.expiresAtEpochSeconds == null }.then(byDateDeleted))
}

@Composable
private fun TrashEmptyState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(state = rememberScrollState())
            .padding(
                horizontal = 24.dp,
                vertical = 40.dp,
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NextIcons.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
            )
        }
        Spacer(modifier = Modifier.size(16.dp))
        Text(
            text = stringResource(R.string.trash_empty_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = stringResource(R.string.trash_empty_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
