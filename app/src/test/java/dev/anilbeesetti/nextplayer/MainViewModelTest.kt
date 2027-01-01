package dev.anilbeesetti.nextplayer

import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun staysLoadingUntilThePreferencesAreRead() = runTest {
        val stored = MutableSharedFlow<ApplicationPreferences>()
        val repository = object : PreferencesRepository by FakePreferencesRepository() {
            override val storedApplicationPreferences = stored
        }
        val viewModel = MainViewModel(repository)

        assertEquals(
            MainActivityUiState.Loading,
            viewModel.state.value,
        )

        val preferences = ApplicationPreferences(rememberLastFolder = true)
        stored.emit(preferences)
        assertEquals(
            MainActivityUiState.Success(preferences),
            viewModel.state.value,
        )
    }
}
