package dev.anilbeesetti.nextplayer.feature.videopicker.screens.search

import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.SearchHistoryRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.domain.GetPopularFoldersUseCase
import dev.anilbeesetti.nextplayer.core.domain.GetSortedFoldersUseCase
import dev.anilbeesetti.nextplayer.core.domain.GetSortedVideosUseCase
import dev.anilbeesetti.nextplayer.core.domain.SearchMediaUseCase
import dev.anilbeesetti.nextplayer.core.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val mediaRepository = FakeMediaRepository()
    private val preferencesRepository = FakePreferencesRepository()
    private val historyRepository = FakeSearchHistoryRepository()
    private val avengers = Video.sample
    private val dune = avengers.copy(
        id = 9,
        path = "/storage/emulated/0/Download/Dune.mp4",
        nameWithExtension = "Dune.mp4",
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher = dispatcher)
        mediaRepository.videos.addAll(
            listOf(
                avengers,
                dune,
            ),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `selecting the active search history item preserves its results`() = runTest(dispatcher) {
        withViewModel { viewModel ->
            viewModel.onAction(SearchUiEvent.OnQueryChange(query = "Avengers"))
            advanceTimeBy(delayTimeMillis = 300)
            runCurrent()
            assertEquals(
                listOf(avengers),
                viewModel.state.value.searchResults.videos,
            )

            viewModel.onAction(SearchUiEvent.OnHistoryItemClick(query = "Avengers"))
            runCurrent()

            assertFalse(viewModel.state.value.isSearching)
            assertEquals(
                listOf(avengers),
                viewModel.state.value.searchResults.videos,
            )
            assertEquals(
                listOf("Avengers"),
                historyRepository.searchHistory.value,
            )
        }
    }

    @Test
    fun `media updates for the previous query cannot finish the new search`() =
        runTest(dispatcher) {
            withViewModel { viewModel ->
                viewModel.onAction(SearchUiEvent.OnQueryChange(query = "Avengers"))
                advanceTimeBy(delayTimeMillis = 300)
                runCurrent()
                assertEquals(
                    listOf(avengers),
                    viewModel.state.value.searchResults.videos,
                )

                viewModel.onAction(SearchUiEvent.OnQueryChange(query = "Dune"))
                runCurrent()
                mediaRepository.videos[0] = avengers.copy(size = avengers.size + 1)
                mediaRepository.notifyMediaChanged()
                runCurrent()

                assertTrue(viewModel.state.value.isSearching)
                assertTrue(viewModel.state.value.searchResults.isEmpty)
                advanceTimeBy(delayTimeMillis = 300)
                runCurrent()
                assertFalse(viewModel.state.value.isSearching)
                assertEquals(
                    listOf(dune),
                    viewModel.state.value.searchResults.videos,
                )
            }
        }

    private suspend fun withViewModel(block: suspend (SearchViewModel) -> Unit) {
        val viewModel = createViewModel()
        try {
            block(viewModel)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    private fun createViewModel(): SearchViewModel {
        val sortedVideos = GetSortedVideosUseCase(
            mediaRepository,
            preferencesRepository,
            dispatcher,
        )
        val sortedFolders = GetSortedFoldersUseCase(
            mediaRepository,
            preferencesRepository,
            dispatcher,
        )
        return SearchViewModel(
            searchMediaUseCase = SearchMediaUseCase(
                sortedVideos,
                sortedFolders,
                dispatcher,
            ),
            getPopularFoldersUseCase = GetPopularFoldersUseCase(
                sortedFolders,
                sortedVideos,
                dispatcher,
            ),
            searchHistoryRepository = historyRepository,
            preferencesRepository = preferencesRepository,
            output = SearchViewModel.Output(
                navigateUp = {},
                playVideo = {},
                openFolder = {},
            ),
        )
    }

    private class FakeSearchHistoryRepository : SearchHistoryRepository {
        override val searchHistory = MutableStateFlow<List<String>>(value = emptyList())

        override suspend fun addSearchQuery(query: String) {
            searchHistory.value += query
        }

        override suspend fun removeSearchQuery(query: String) {
            searchHistory.value -= query
        }

        override suspend fun clearHistory() {
            searchHistory.value = emptyList()
        }
    }
}
