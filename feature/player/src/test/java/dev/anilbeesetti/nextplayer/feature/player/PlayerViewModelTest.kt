package dev.anilbeesetti.nextplayer.feature.player

import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.domain.GetSortedPlaylistUseCase
import dev.anilbeesetti.nextplayer.core.domain.GetSortedVideosUseCase
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderServiceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PlayerViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val preferences = FakePreferencesRepository()
    private val mediaRepository = FakeMediaRepository()
    private lateinit var viewModel: PlayerViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher = dispatcher)
        viewModel = PlayerViewModel(
            mediaRepository = mediaRepository,
            preferencesRepository = preferences,
            getSortedPlaylistUseCase = GetSortedPlaylistUseCase(
                getSortedVideosUseCase = GetSortedVideosUseCase(
                    mediaRepository = mediaRepository,
                    preferencesRepository = preferences,
                    defaultDispatcher = dispatcher,
                ),
                preferencesRepository = preferences,
                context = RuntimeEnvironment.getApplication(),
                defaultDispatcher = dispatcher,
            ),
            output = PlayerViewModel.Output(
                navigateUp = {},
                selectSubtitle = {},
                selectDualSubtitle = {},
                selectAudio = {},
                playInBackground = {},
                setVideoDecoderMode = {},
                setAudioDecoderMode = {},
                setHdrEnabled = {},
                setDolbyVisionConversion = {},
                tryDecoderFallback = {},
                requestRename = {},
            ),
        )
    }

    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun `tree playback queues only videos directly in the selected video's folder`() =
        runTest(context = dispatcher) {
            preferences.updateApplicationPreferences {
                it.copy(
                    mediaViewMode = MediaViewMode.FOLDER_TREE,
                    sortBy = Sort.By.TITLE,
                    sortOrder = Sort.Order.ASCENDING,
                )
            }
            val folder = "/storage/emulated/0/Movies"
            val first = Video.sample.copy(
                id = 1,
                nameWithExtension = "A.mp4",
                path = "$folder/A.mp4",
                parentPath = folder,
            )
            val selected = Video.sample.copy(
                id = 2,
                nameWithExtension = "C.mp4",
                path = "$folder/C.mp4",
                parentPath = folder,
            )
            val nestedFolder = "$folder/Nested"
            val nested = Video.sample.copy(
                id = 3,
                nameWithExtension = "B.mp4",
                path = "$nestedFolder/B.mp4",
                parentPath = nestedFolder,
            )
            mediaRepository.videos += listOf(
                selected,
                nested,
                first,
            )

            val queue = viewModel.getPlaylistFromUri(uri = "file://${selected.path}".toUri())

            val expected = listOf(
                first,
                selected,
            )
            assertEquals(
                expected,
                queue,
            )
        }

    @Test
    fun `preference and decoder updates preserve paused playback without a state subscriber`() =
        runTest(context = dispatcher) {
            viewModel.onAction(PlayerAction.UpdatePlayWhenReady(playWhenReady = false))
            assertFalse(viewModel.state.value.playWhenReady)
            val decoderState = DecoderServiceState(videoMode = DecoderMode.HW_PLUS)
            viewModel.onAction(PlayerAction.UpdateDecoderServiceState(state = decoderState))

            preferences.updatePlayerPreferences { it.copy(playerBrightness = 0.4f) }
            runCurrent()

            assertFalse(viewModel.state.value.playWhenReady)
            assertEquals(
                0.4f,
                viewModel.state.value.playerPreferences.playerBrightness,
            )
            assertEquals(
                decoderState,
                viewModel.state.value.decoderServiceState,
            )

            viewModel.onAction(PlayerAction.UpdatePlayWhenReady(playWhenReady = true))
            assertTrue(viewModel.state.value.playWhenReady)
            assertEquals(
                0.4f,
                viewModel.state.value.playerPreferences.playerBrightness,
            )
        }

    @Test
    fun `subtitle offset update is saved to preferences`() = runTest(context = dispatcher) {
        viewModel.onAction(PlayerAction.UpdateSubtitleOffset(y = -0.4f))
        runCurrent()

        assertEquals(
            -0.4f,
            viewModel.state.value.playerPreferences.subtitleOffsetY,
        )
    }

    @Test
    fun `queued toggles use latest preferences and preserve playback state`() =
        runTest(context = dispatcher) {
            preferences.updatePlayerPreferences { it.copy(showRemainingTime = false) }
            viewModel.onAction(PlayerAction.UpdatePlayWhenReady(playWhenReady = false))
            viewModel.onAction(action = PlayerAction.ToggleTimeDisplay)
            viewModel.onAction(PlayerAction.UpdatePlayerBrightness(value = 0.7f))
            viewModel.onAction(action = PlayerAction.ToggleTimeDisplay)
            runCurrent()

            assertFalse(viewModel.state.value.playerPreferences.showRemainingTime)
            assertEquals(
                0.7f,
                viewModel.state.value.playerPreferences.playerBrightness,
            )
            assertFalse(viewModel.state.value.playWhenReady)

            viewModel.onAction(action = PlayerAction.ToggleTimeDisplay)
            runCurrent()
            assertTrue(viewModel.state.value.playerPreferences.showRemainingTime)
        }
}
