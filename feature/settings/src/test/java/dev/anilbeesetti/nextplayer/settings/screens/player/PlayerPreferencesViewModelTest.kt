package dev.anilbeesetti.nextplayer.settings.screens.player

import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutPresets
import dev.anilbeesetti.nextplayer.core.model.SavedPlayerLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerPreferencesViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakePreferencesRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher = dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun applyingControlLayoutSavesSelectionBeforeReturningToSettings() =
        runTest(context = dispatcher) {
            val layout = SavedPlayerLayout(
                "test",
                "Test layout",
                PlayerLayoutPresets.emptyControls,
            )
            var returned = false
            val viewModel = PlayerPreferencesViewModel(
                preferencesRepository = repository,
                output = PlayerPreferencesViewModel.Output(
                    navigateUp = {
                        assertEquals(
                            layout,
                            repository.playerPreferences.value.activePlayerLayout,
                        )
                        returned = true
                    },
                ),
            )

            viewModel.saveControlLayout(layout)
            advanceUntilIdle()
            assertEquals(
                listOf(layout),
                repository.playerPreferences.value.savedPlayerLayouts,
            )
            assertFalse(returned)

            viewModel.applyControlLayout(layout)
            advanceUntilIdle()
            assertTrue(returned)
        }

    @Test
    fun exitingControlLayoutsWaitsForPendingSaves() = runTest(context = dispatcher) {
        val layout = SavedPlayerLayout(
            "test",
            "Test layout",
            PlayerLayoutPresets.emptyControls,
        )
        var layoutsAtExit: List<SavedPlayerLayout>? = null
        val viewModel = PlayerPreferencesViewModel(
            preferencesRepository = repository,
            output = PlayerPreferencesViewModel.Output(
                navigateUp = {
                    layoutsAtExit = repository.playerPreferences.value.savedPlayerLayouts
                },
            ),
        )

        viewModel.saveControlLayout(layout)
        viewModel.exitControlLayouts()
        advanceUntilIdle()
        assertEquals(
            listOf(layout),
            layoutsAtExit,
        )
    }

    @Test
    fun toggleTunneledPlaybackUpdatesRepositoryAndScreenState() = runTest(context = dispatcher) {
        repository.updatePlayerPreferences {
            it.copy(
                autoplay = false,
                preferredAudioLanguage = "en",
            )
        }
        val original = repository.playerPreferences.value
        val viewModel = PlayerPreferencesViewModel(
            preferencesRepository = repository,
            PlayerPreferencesViewModel.Output(navigateUp = {}),
        )

        viewModel.onAction(action = PlayerPreferencesUiEvent.ToggleTunneledPlayback)
        advanceUntilIdle()

        assertTrue(repository.playerPreferences.value.enableTunneledPlayback)
        assertEquals(
            original.copy(enableTunneledPlayback = true),
            viewModel.state.value.preferences,
        )

        viewModel.onAction(action = PlayerPreferencesUiEvent.ToggleTunneledPlayback)
        advanceUntilIdle()

        assertFalse(repository.playerPreferences.value.enableTunneledPlayback)
        assertEquals(
            original,
            viewModel.state.value.preferences,
        )
    }

    @Test
    fun screenRestoresSavedTunneledPlaybackPreference() = runTest(context = dispatcher) {
        repository.updatePlayerPreferences { it.copy(enableTunneledPlayback = true) }
        val viewModel = PlayerPreferencesViewModel(
            preferencesRepository = repository,
            PlayerPreferencesViewModel.Output(navigateUp = {}),
        )

        assertTrue(viewModel.state.value.preferences.enableTunneledPlayback)
    }

    @Test
    fun systemBarsWithControlsDefaultToVisibleAndCanBeDisabled() = runTest(context = dispatcher) {
        val viewModel = PlayerPreferencesViewModel(
            preferencesRepository = repository,
            PlayerPreferencesViewModel.Output(navigateUp = {}),
        )
        assertTrue(viewModel.state.value.preferences.showSystemBarsWithControls)

        viewModel.onAction(PlayerPreferencesUiEvent.ToggleShowSystemBarsWithControls)
        advanceUntilIdle()

        assertFalse(repository.playerPreferences.value.showSystemBarsWithControls)
        assertFalse(viewModel.state.value.preferences.showSystemBarsWithControls)
    }

    @Test
    fun toggleControlsCutoutAvoidanceSavesIndependentlyOfOverlayAvoidance() =
        runTest(context = dispatcher) {
            val viewModel = PlayerPreferencesViewModel(
                preferencesRepository = repository,
                PlayerPreferencesViewModel.Output(navigateUp = {}),
            )
            assertTrue(viewModel.state.value.preferences.avoidControlsDisplayCutout)

            viewModel.onAction(PlayerPreferencesUiEvent.ToggleAvoidControlsDisplayCutout)
            advanceUntilIdle()

            assertFalse(repository.playerPreferences.value.avoidControlsDisplayCutout)
            assertFalse(viewModel.state.value.preferences.avoidControlsDisplayCutout)
            assertFalse(repository.playerPreferences.value.avoidOverlayDisplayCutout)
        }

    @Test
    fun toggleOverlayCutoutAvoidanceUpdatesTheSavedPreference() = runTest(context = dispatcher) {
        val viewModel = PlayerPreferencesViewModel(
            preferencesRepository = repository,
            PlayerPreferencesViewModel.Output(navigateUp = {}),
        )
        assertFalse(viewModel.state.value.preferences.avoidOverlayDisplayCutout)

        viewModel.onAction(PlayerPreferencesUiEvent.ToggleAvoidOverlayDisplayCutout)
        advanceUntilIdle()

        assertTrue(repository.playerPreferences.value.avoidOverlayDisplayCutout)
        val reopenedViewModel = PlayerPreferencesViewModel(
            preferencesRepository = repository,
            PlayerPreferencesViewModel.Output(navigateUp = {}),
        )
        assertTrue(reopenedViewModel.state.value.preferences.avoidOverlayDisplayCutout)
    }
}
