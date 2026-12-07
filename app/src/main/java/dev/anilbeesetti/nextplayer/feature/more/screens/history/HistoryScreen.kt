package dev.anilbeesetti.nextplayer.feature.more.screens.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenu
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenuItem
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.WatchHistoryConfirmationDialog
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.nextTopAppBarTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.components.nextTopLevelAppBarTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.feature.more.components.HistoryEmptyState
import dev.anilbeesetti.nextplayer.feature.more.components.moreListBottomPadding
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.CenterCircularProgressBar
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.VideoListItem
import dev.anilbeesetti.nextplayer.feature.videopicker.state.rememberSelectionManager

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
    var menuExpanded by remember { mutableStateOf(value = false) }

    BackHandler(enabled = selectionManager.isInSelectionMode) {
        selectionManager.exitSelectionMode()
    }

    Scaffold(
        topBar = {
            Column {
                NextTopAppBar(
                    title = if (selectionManager.isInSelectionMode) {
                        stringResource(
                            R.string.m_n_selected,
                            selectionManager.selectionItems.size,
                            state.history.result.orEmpty().size,
                        )
                    } else {
                        stringResource(if (tabs == null) R.string.history else R.string.more)
                    },
                    titleStyle = if (tabs != null && !selectionManager.isInSelectionMode) {
                        nextTopLevelAppBarTitleStyle
                    } else {
                        nextTopAppBarTitleStyle
                    },
                    navigationIcon = {
                        if (tabs == null || selectionManager.isInSelectionMode) {
                            FilledTonalIconButton(
                                onClick = {
                                    if (selectionManager.isInSelectionMode) {
                                        selectionManager.exitSelectionMode()
                                    } else {
                                        onAction(HistoryAction.NavigateUp)
                                    }
                                },
                                modifier = Modifier.tvFocusRing(),
                            ) {
                                Icon(
                                    imageVector = if (selectionManager.isInSelectionMode) {
                                        NextIcons.Close
                                    } else {
                                        NextIcons.ArrowBack
                                    },
                                    contentDescription = stringResource(
                                        if (selectionManager.isInSelectionMode) {
                                            R.string.cancel
                                        } else {
                                            R.string.navigate_up
                                        },
                                    ),
                                )
                            }
                        }
                    },
                    actions = {
                        if (selectionManager.isInSelectionMode) {
                            TextButton(
                                onClick = {
                                    onAction(
                                        HistoryAction.RemoveFromHistory(
                                            uris = selectionManager.selectionItems.map { it.id },
                                        ),
                                    )
                                    selectionManager.exitSelectionMode()
                                },
                                modifier = Modifier.tvFocusRing(),
                            ) { Text(text = stringResource(R.string.remove_from_history)) }
                        } else {
                            Box {
                                NextTopAppBarAction(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.tvFocusRing(),
                                ) {
                                    Icon(
                                        imageVector = NextIcons.MoreVert,
                                        contentDescription = stringResource(R.string.menu),
                                    )
                                }
                                NextOverflowMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                ) {
                                    NextOverflowMenuItem(
                                        label = stringResource(
                                            id = if (state.preferences.isHistoryPaused) {
                                                R.string.turn_on_watch_history
                                            } else {
                                                R.string.turn_off_watch_history
                                            },
                                        ),
                                        icon = NextIcons.History,
                                        onClick = {
                                            menuExpanded = false
                                            enableHistoryConfirmation =
                                                state.preferences.isHistoryPaused
                                        },
                                    )
                                    NextOverflowMenuItem(
                                        label = stringResource(R.string.clear_history),
                                        icon = NextIcons.DeleteSweep,
                                        enabled = state.history.result.orEmpty().isNotEmpty(),
                                        onClick = {
                                            menuExpanded = false
                                            showClearConfirmation = true
                                        },
                                    )
                                }
                            }
                        }
                    },
                )
                tabs?.invoke()
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { scaffoldPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding.copy(bottom = 0.dp))
                .clip(NextListBackgroundShape)
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (state.preferences.isHistoryPaused) {
                HistoryEmptyState(
                    isHistoryOff = true,
                    modifier = Modifier.fillMaxSize()
                        .padding(
                            bottom =
                                scaffoldPadding.calculateBottomPadding() + navigationBottomPadding,
                        )
                        .verticalScroll(rememberScrollState()),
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
                                )
                                .verticalScroll(rememberScrollState()),
                        )
                    } else {
                        LazyColumn(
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
                                history.value,
                                key = { _, video ->
                                    video.uriString
                                },
                            ) { index, video ->
                                VideoListItem(
                                    video = video,
                                    isRecentlyPlayedVideo = false,
                                    preferences = state.preferences,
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
                                        selectionManager.toggleVideoSelection(video = video)
                                    },
                                )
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
        NextDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text(text = stringResource(R.string.clear_history)) },
            confirmButton = {
                Button(
                    colors = destructiveButtonColors(),
                    onClick = {
                        onAction(HistoryAction.ClearHistory)
                        showClearConfirmation = false
                    },
                ) { Text(text = stringResource(R.string.clear_all)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmation = false }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
            content = { Text(text = stringResource(R.string.clear_history_confirmation)) },
        )
    }
}
