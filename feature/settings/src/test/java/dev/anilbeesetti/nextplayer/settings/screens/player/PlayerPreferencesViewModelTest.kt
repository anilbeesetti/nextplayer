package dev.anilbeesetti.nextplayer.settings.screens.player

import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutPresets
import dev.anilbeesetti.nextplayer.core.model.SavedPlayerLayout
import dev.anilbeesetti.nextplayer.core.model.resolvePlayerLayout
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
    fun portraitSelectionsStayInThePickerAndPersistInOrderOnBack() = runTest(context = dispatcher) {
        val portrait = BottomControlsOrientation.PORTRAIT
        val mx = requireNotNull(PlayerLayoutPresets.find(PlayerLayoutPresets.Mx))
        val custom = SavedPlayerLayout(
            "test",
            "Test layout",
            PlayerLayoutPresets.emptyControls,
        )
        var selectedAtExit: SavedPlayerLayout? = null
        val viewModel = PlayerPreferencesViewModel(
            preferencesRepository = repository,
            output = PlayerPreferencesViewModel.Output(
                navigateUp = {
                    selectedAtExit = repository.playerPreferences.value
                        .resolvePlayerLayout(portrait)
                },
            ),
        )

        viewModel.selectControlLayout(
            mx,
            portrait,
        )
        advanceUntilIdle()
        assertEquals(
            null,
            selectedAtExit,
        )
        assertEquals(
            mx,
            repository.playerPreferences.value.resolvePlayerLayout(portrait),
        )

        viewModel.saveControlLayout(
            custom,
            portrait,
        )
        viewModel.selectControlLayout(
            custom,
            portrait,
        )
        viewModel.selectControlLayout(
            mx,
            portrait,
        )
        viewModel.exitControlLayouts()
        advanceUntilIdle()
        assertEquals(
            mx,
            selectedAtExit,
        )
        assertEquals(
            listOf(custom),
            repository.playerPreferences.value.savedPlayerLayouts,
        )
        assertEquals(
            PlayerLayoutPresets.YouTube,
            repository.playerPreferences.value
                .resolvePlayerLayout(BottomControlsOrientation.LANDSCAPE).id,
        )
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

    @Test
    fun disablingFastSeekingUpdatesRepositoryAndScreenState() = runTest(context = dispatcher) {
        val viewModel = PlayerPreferencesViewModel(
            preferencesRepository = repository,
            PlayerPreferencesViewModel.Output(navigateUp = {}),
        )

        assertTrue(viewModel.state.value.preferences.enableFastSeeking)
        viewModel.onAction(action = PlayerPreferencesUiEvent.ToggleFastSeeking)
        advanceUntilIdle()

        assertFalse(repository.playerPreferences.value.enableFastSeeking)
        assertFalse(viewModel.state.value.preferences.enableFastSeeking)
    }
}
