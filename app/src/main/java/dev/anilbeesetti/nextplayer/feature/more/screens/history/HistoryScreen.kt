package dev.anilbeesetti.nextplayer.feature.more.screens.history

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.AnimatedListSelectionToolbar
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.components.MediaListItemSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextListViewportShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.WatchHistoryConfirmationDialog
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.nextTopAppBarTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.components.nextTopLevelAppBarTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.listActionLabelStyle
import dev.anilbeesetti.nextplayer.feature.more.components.HistoryEmptyState
import dev.anilbeesetti.nextplayer.feature.more.components.moreListBottomPadding
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.CenterCircularProgressBar
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.MediaDragSelection
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.VideoListItem
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerActionsHorizontalPadding
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaSelectionToolbar
import dev.anilbeesetti.nextplayer.feature.videopicker.state.rememberSelectionManager
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedVideo

@Composable
fun HistoryScreen(viewModel: HistoryViewModel, tabs: (@Composable () -> Unit)? = null) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    HistoryScreenContent(
        state = state,
        onAction = viewModel::onAction,
        tabs = tabs,
    )
}

@Composable
internal fun HistoryScreenContent(
    state: HistoryUiState,
    tabs: (@Composable () -> Unit)? = null,
    onAction: (HistoryAction) -> Unit,
) {
    val selectionManager = rememberSelectionManager()
    val navigationBottomPadding = LocalNavigationBottomPadding.current
    var showClearConfirmation by rememberSaveable { mutableStateOf(value = false) }
    var enableHistoryConfirmation by rememberSaveable { mutableStateOf<Boolean?>(value = null) }
    val videos = state.history.result.orEmpty()
    val listState = rememberLazyListState()
    val dragSelection = remember(
        videos,
        selectionManager,
    ) {
        MediaDragSelection(
            { videos.map { it.toSelectedVideo() } },
            selectionManager,
        )
    }
    val hapticFeedback = LocalHapticFeedback.current

    LaunchedEffect(
        videos,
        state.preferences.isHistoryPaused,
    ) {
        if (state.preferences.isHistoryPaused) {
            selectionManager.exitSelectionMode()
        } else {
            val ids = videos.mapTo(mutableSetOf()) { it.uriString }
            selectionManager.retainSelection { it.id in ids }
        }
    }

    BackHandler(enabled = selectionManager.isInSelectionMode) {
        selectionManager.exitSelectionMode()
    }

    Scaffold(
        contentWindowInsets = playbackScreenInsets(),
        topBar = {
            Column {
                NextTopAppBar(
                    title = stringResource(if (tabs == null) R.string.history else R.string.more),
                    titleStyle = if (tabs == null) {
                        nextTopAppBarTitleStyle
                    } else {
                        nextTopLevelAppBarTitleStyle
                    },
                    navigationIcon = {
                        if (tabs == null) {
                            FilledTonalIconButton(
                                onClick = { onAction(HistoryAction.NavigateUp) },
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
                AnimatedListSelectionToolbar(
                    selectionCount = selectionManager.selectionItems.size
                        .takeIf { selectionManager.isInSelectionMode },
                    normalActions = {
                        HistoryListActions(
                            canClear = videos.isNotEmpty() && !state.preferences.isHistoryPaused,
                            isHistoryPaused = state.preferences.isHistoryPaused,
                            onClear = { showClearConfirmation = true },
                            onToggleHistory = {
                                enableHistoryConfirmation = state.preferences.isHistoryPaused
                            },
                        )
                    },
                ) { count ->
                    MediaSelectionToolbar(
                        selectionCount = count,
                        totalItemsSize = videos.size,
                        selectionManager = selectionManager,
                        onSelectAll = { selectionManager.selectAll(videos) },
                        modifier = Modifier.padding(
                            horizontal = MediaPickerActionsHorizontalPadding,
                        ),
                        focusModifier = Modifier.tvFocusRing(),
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                onAction(
                                    HistoryAction.RemoveFromHistory(
                                        uris = selectionManager.selectionItems.map { it.id },
                                    ),
                                )
                                selectionManager.exitSelectionMode()
                            },
                            enabled = count > 0,
                            modifier = Modifier.tvFocusRing().size(42.dp),
                        ) {
                            Icon(
                                imageVector = NextIcons.RemoveCircleOutline,
                                contentDescription = stringResource(R.string.remove_from_history),
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (state.preferences.isHistoryPaused) {
                    HistoryEmptyState(
                        isHistoryOff = true,
                        modifier = Modifier.fillMaxSize()
                            .padding(
                                bottom =
                                    scaffoldPadding.calculateBottomPadding() +
                                        navigationBottomPadding,
                            ),
                    )
                } else {
                    when (val history = state.history) {
                        is DataState.Loading -> CenterCircularProgressBar()

                        is DataState.Error -> Text(
                            text = history.value.message.orEmpty(),
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.error,
                        )

                        is DataState.Success -> if (history.value.isEmpty()) {
                            HistoryEmptyState(
                                isHistoryOff = false,
                                modifier = Modifier.fillMaxSize()
                                    .padding(
                                        bottom =
                                            scaffoldPadding.calculateBottomPadding() +
                                                navigationBottomPadding,
                                    ),
                            )
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(NextListViewportShape)
                                    .then(
                                        dragSelection.gestureModifier(listState) {
                                            listState.layoutInfo.afterContentPadding
                                        },
                                    ),
                                contentPadding = PaddingValues(
                                    start = 8.dp,
                                    top = 4.dp,
                                    end = 8.dp,
                                    bottom = if (tabs == null) {
                                        8.dp + navigationBottomPadding
                                    } else {
                                        scaffoldPadding.moreListBottomPadding(
                                            navigationBottomPadding,
                                        )
                                    },
                                ),
                                verticalArrangement = Arrangement.spacedBy(MediaListItemSpacing),
                            ) {
                                itemsIndexed(
                                    history.value,
                                    key = { _, video ->
                                        video.uriString
                                    },
                                ) { index, video ->
                                    VideoListItem(
                                        video = video,
                                        isRecentlyPlayedVideo = false,
                                        preferences = state.preferences,
                                        modifier = dragSelection.trackCell(video.uriString),
                                        selectionNumber = selectionManager.selectionNumber(
                                            video.uriString,
                                        ),
                                        isFirstItem = index == 0,
                                        isLastItem = index == history.value.lastIndex,
                                        onClick = {
                                            if (selectionManager.isInSelectionMode) {
                                                selectionManager.toggleVideoSelection(video = video)
                                            } else {
                                                onAction(HistoryAction.PlayVideo(video.uriString))
                                            }
                                        },
                                        onLongClick = {
                                            hapticFeedback.performHapticFeedback(
                                                HapticFeedbackType.LongPress,
                                            )
                                            selectionManager.toggleVideoSelection(video = video)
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
    }

    enableHistoryConfirmation?.let { enableHistory ->
        WatchHistoryConfirmationDialog(
            enableHistory = enableHistory,
            onConfirm = {
                onAction(HistoryAction.SetHistoryEnabled(enabled = enableHistory))
                enableHistoryConfirmation = null
            },
            onDismiss = { enableHistoryConfirmation = null },
        )
    }

    if (showClearConfirmation) {
        ExpressiveDialog(
            title = stringResource(R.string.clear_history),
            onDismissRequest = { showClearConfirmation = false },
        ) {
            Text(
                text = stringResource(R.string.clear_history_confirmation),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    8.dp,
                    Alignment.End,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = { showClearConfirmation = false },
                    modifier = Modifier.tvFocusRing(),
                ) { Text(text = stringResource(R.string.cancel)) }
                Button(
                    colors = destructiveButtonColors(),
                    modifier = Modifier.tvFocusRing(),
                    onClick = {
                        onAction(HistoryAction.ClearHistory)
                        showClearConfirmation = false
                    },
                ) { Text(text = stringResource(R.string.clear_all)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistoryListActions(
    canClear: Boolean,
    isHistoryPaused: Boolean,
    onClear: () -> Unit,
    onToggleHistory: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            horizontal = MediaPickerActionsHorizontalPadding,
        ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalButton(
            onClick = onClear,
            enabled = canClear,
            modifier = Modifier.weight(
                1f,
                fill = false,
            ).tvFocusRing(),
            shapes = ButtonDefaults.shapes(),
            colors = destructiveButtonColors(),
            contentPadding = PaddingValues(horizontal = 14.dp),
        ) {
            Icon(
                imageVector = NextIcons.DeleteSweep,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(6.dp))
            Text(
                text = stringResource(R.string.clear_history),
                style = listActionLabelStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FilledTonalIconButton(
            onClick = onToggleHistory,
            modifier = Modifier.tvFocusRing().size(42.dp),
        ) {
            Icon(
                imageVector = if (isHistoryPaused) {
                    NextIcons.History
                } else {
                    NextIcons.HistoryToggleOff
                },
                contentDescription = stringResource(
                    if (isHistoryPaused) {
                        R.string.turn_on_watch_history
                    } else {
                        R.string.turn_off_watch_history
                    },
                ),
            )
        }
    }
}
