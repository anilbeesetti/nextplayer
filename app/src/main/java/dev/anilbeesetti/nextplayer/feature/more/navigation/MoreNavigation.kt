package dev.anilbeesetti.nextplayer.feature.more.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import dev.anilbeesetti.nextplayer.core.media.services.MediaOperationsService
import dev.anilbeesetti.nextplayer.feature.more.screens.history.HistoryScreen
import dev.anilbeesetti.nextplayer.feature.more.screens.history.HistoryViewModel
import dev.anilbeesetti.nextplayer.feature.more.screens.more.MoreScreen
import dev.anilbeesetti.nextplayer.feature.more.screens.more.MoreTab
import dev.anilbeesetti.nextplayer.feature.more.screens.more.MoreTabs
import dev.anilbeesetti.nextplayer.feature.more.screens.more.MoreViewModel
import dev.anilbeesetti.nextplayer.feature.more.screens.trash.TrashScreen
import dev.anilbeesetti.nextplayer.feature.more.screens.trash.TrashViewModel
import kotlinx.serialization.Serializable
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Serializable
object MoreRoute : NavKey

@Serializable
object HistoryRoute : NavKey

@Serializable
object TrashRoute : NavKey

fun EntryProviderScope<NavKey>.moreEntry(
    onPlayVideo: (String) -> Unit,
    onSettingsClick: () -> Unit,
    onVaultClick: () -> Unit,
) {
    entry<MoreRoute> {
        var selectedTab by rememberSaveable { mutableStateOf(MoreTab.Overview) }
        val tabState = rememberSaveableStateHolder()
        val showTrash = MediaOperationsService.supportsTrash()
        BackHandler(enabled = selectedTab != MoreTab.Overview) {
            selectedTab = MoreTab.Overview
        }

        val tabs: @Composable () -> Unit = {
            MoreTabs(
                selectedTab = selectedTab,
                showTrash = showTrash,
                onSelect = { selectedTab = it },
            )
        }
        tabState.SaveableStateProvider(selectedTab.name) {
            when (selectedTab) {
                MoreTab.Overview -> {
                    val output = MoreViewModel.Output(
                        openHistory = { selectedTab = MoreTab.History },
                        playVideo = onPlayVideo,
                        openSettings = onSettingsClick,
                        openTrash = { selectedTab = MoreTab.Trash },
                        openVault = onVaultClick,
                    )
                    val viewModel = koinViewModel<MoreViewModel>(
                        parameters = { parametersOf(output) },
                    )
                    SideEffect { viewModel.output = output }
                    MoreScreen(
                        viewModel = viewModel,
                        tabs = tabs,
                    )
                }

                MoreTab.History -> HistoryDestination(
                    onNavigateUp = { selectedTab = MoreTab.Overview },
                    onPlayVideo = onPlayVideo,
                    tabs = tabs,
                )

                MoreTab.Trash -> TrashDestination(
                    onNavigateUp = { selectedTab = MoreTab.Overview },
                    onPlayVideo = onPlayVideo,
                    tabs = tabs,
                )
            }
        }
    }
}

fun EntryProviderScope<NavKey>.historyEntry(
    onNavigateUp: () -> Unit,
    onPlayVideo: (String) -> Unit,
) {
    entry<HistoryRoute> {
        HistoryDestination(
            onNavigateUp = onNavigateUp,
            onPlayVideo = onPlayVideo,
        )
    }
}

@Composable
internal fun HistoryDestination(
    onNavigateUp: () -> Unit,
    onPlayVideo: (String) -> Unit,
    tabs: (@Composable () -> Unit)? = null,
) {
    val output = HistoryViewModel.Output(
        navigateUp = onNavigateUp,
        playVideo = onPlayVideo,
    )
    val viewModel = koinViewModel<HistoryViewModel>(
        parameters = { parametersOf(output) },
    )
    SideEffect { viewModel.output = output }
    HistoryScreen(
        viewModel = viewModel,
        tabs = tabs,
    )
}

fun EntryProviderScope<NavKey>.trashEntry(
    onNavigateUp: () -> Unit,
    onPlayVideo: (String) -> Unit,
) {
    entry<TrashRoute> {
        TrashDestination(
            onNavigateUp = onNavigateUp,
            onPlayVideo = onPlayVideo,
        )
    }
}

@Composable
internal fun TrashDestination(
    onNavigateUp: () -> Unit,
    onPlayVideo: (String) -> Unit,
    tabs: (@Composable () -> Unit)? = null,
) {
    val output = TrashViewModel.Output(
        navigateUp = onNavigateUp,
        playVideo = onPlayVideo,
    )
    val viewModel = koinViewModel<TrashViewModel>(
        parameters = { parametersOf(output) },
    )
    SideEffect { viewModel.output = output }
    TrashScreen(
        viewModel = viewModel,
        tabs = tabs,
    )
}

fun NavBackStack<NavKey>.navigateToMore() {
    add(element = MoreRoute)
}
