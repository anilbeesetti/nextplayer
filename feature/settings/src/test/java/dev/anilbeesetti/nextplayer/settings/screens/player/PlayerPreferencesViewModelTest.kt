package dev.anilbeesetti.nextplayer.settings.screens.player

import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.PlayerControlsLayout
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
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
    fun seekbarLayoutSelectionPersistsThroughThePreferencesRepository() = runTest(dispatcher) {
        val original = repository.playerPreferences.value
        val viewModel = PlayerPreferencesViewModel(
            preferencesRepository = repository,
            PlayerPreferencesViewModel.Output(navigateUp = {}),
        )

        viewModel.onAction(
            PlayerPreferencesUiEvent.UpdateSeekbarLayout(SeekbarLayout.TIME_ON_SIDES),
        )
        advanceUntilIdle()

        val expected = original.copy(seekbarLayout = SeekbarLayout.TIME_ON_SIDES)
        assertEquals(
            expected,
            repository.playerPreferences.value,
        )
        assertEquals(
            expected,
            viewModel.state.value.preferences,
        )
    }

    @Test
    fun controlsLayoutSelectionPersistsThroughThePreferencesRepository() = runTest(dispatcher) {
        val viewModel = PlayerPreferencesViewModel(
            preferencesRepository = repository,
            PlayerPreferencesViewModel.Output(navigateUp = {}),
        )

        viewModel.onAction(
            PlayerPreferencesUiEvent.UpdateControlsLayout(PlayerControlsLayout.BOTTOM),
        )
        advanceUntilIdle()

        assertEquals(
            PlayerControlsLayout.BOTTOM,
            repository.playerPreferences.value.controlsLayout,
        )
        assertEquals(
            PlayerControlsLayout.BOTTOM,
            viewModel.state.value.preferences.controlsLayout,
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
            assertFalse(viewModel.state.value.preferences.avoidControlsDisplayCutout)

            viewModel.onAction(PlayerPreferencesUiEvent.ToggleAvoidControlsDisplayCutout)
            advanceUntilIdle()

            assertTrue(repository.playerPreferences.value.avoidControlsDisplayCutout)
            assertTrue(viewModel.state.value.preferences.avoidControlsDisplayCutout)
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
