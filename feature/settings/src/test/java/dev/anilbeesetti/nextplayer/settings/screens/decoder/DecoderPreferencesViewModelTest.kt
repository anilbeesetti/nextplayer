package dev.anilbeesetti.nextplayer.settings.screens.decoder

import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.VideoDecoderPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DecoderPreferencesViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun decoderChoicesUpdateIndependently() = runTest(context = dispatcher) {
        val repository = FakePreferencesRepository()
        val viewModel = DecoderPreferencesViewModel(repository)

        viewModel.setLocalDecoder(VideoDecoderPreference.HW_PLUS)
        viewModel.setNetworkDecoder(VideoDecoderPreference.SOFTWARE)
        advanceUntilIdle()

        assertEquals(
            VideoDecoderPreference.HW_PLUS,
            viewModel.preferences.value.localVideoDecoder,
        )
        assertEquals(
            VideoDecoderPreference.SOFTWARE,
            viewModel.preferences.value.networkVideoDecoder,
        )
        assertEquals(
            repository.playerPreferences.value,
            viewModel.preferences.value,
        )
    }
}
