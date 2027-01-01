package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.Video
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchMediaUseCaseTest {
    @Test
    fun changingQueriesKeepsTheLibrarySubscriptionsAndStillObservesMediaChanges() = runTest {
        val library = FakeMediaRepository()
        val original = Video.sample
        library.videos += original
        var subscriptions = 0
        val repository = object : MediaRepository by library {
            override fun observeVideos(folderPath: String?) =
                library.observeVideos(folderPath).onStart { subscriptions++ }
        }
        val preferences = FakePreferencesRepository()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val search = SearchMediaUseCase(
            GetSortedVideosUseCase(
                repository,
                preferences,
                dispatcher,
            ),
            GetSortedFoldersUseCase(
                repository,
                preferences,
                dispatcher,
            ),
            dispatcher,
        )
        val query = MutableStateFlow("Avengers")
        var latest = SearchResults()
        backgroundScope.launch { search(query).collect { (_, results) -> latest = results } }
        runCurrent()
        assertEquals(
            listOf(original),
            latest.videos,
        )

        query.value = "unmatched"
        runCurrent()
        assertEquals(
            emptyList<Video>(),
            latest.videos,
        )

        val added = original.copy(nameWithExtension = "Unmatched.mp4")
        library.videos += added
        library.notifyMediaChanged()
        runCurrent()
        assertEquals(
            listOf(added),
            latest.videos,
        )
        assertEquals(
            2,
            subscriptions,
        )
    }
}
