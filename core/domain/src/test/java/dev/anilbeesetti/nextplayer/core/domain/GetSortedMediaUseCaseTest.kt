package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class GetSortedMediaUseCaseTest {

    @Test
    fun switchingSortReusesTheActiveMediaObservation() = runTest {
        val first = Video.sample.copy(nameWithExtension = "First.mp4")
        val second = Video.sample.copy(nameWithExtension = "Second.mp4")
        var subscriptions = 0
        val mediaRepository = object : MediaRepository by FakeMediaRepository() {
            override fun observeVideos(folderPath: String?) = flowOf(
                listOf(
                    first,
                    second,
                ),
            ).onStart { subscriptions++ }
        }
        val preferences = FakePreferencesRepository()
        preferences.updateApplicationPreferences {
            it.copy(
                mediaViewMode = MediaViewMode.VIDEOS,
                sortBy = Sort.By.TITLE,
                sortOrder = Sort.Order.ASCENDING,
            )
        }
        val dispatcher = Dispatchers.Unconfined
        val useCase = GetSortedMediaUseCase(
            GetSortedVideosUseCase(
                mediaRepository,
                preferences,
                dispatcher,
            ),
            GetSortedFoldersUseCase(
                mediaRepository,
                preferences,
                dispatcher,
            ),
            GetFolderTreeMediaUseCase(
                mediaRepository,
                preferences,
                dispatcher,
            ),
            preferences,
            dispatcher,
        )
        val results = Channel<MediaHolder?>(Channel.UNLIMITED)
        backgroundScope.launch { useCase().collect { results.send(it) } }

        assertEquals(
            first,
            results.receive()?.videos?.first(),
        )
        preferences.updateApplicationPreferences { it.copy(sortOrder = Sort.Order.DESCENDING) }

        val result = results.receive()
        assertEquals(
            second,
            result?.videos?.first(),
        )
        assertEquals(
            Sort.Order.DESCENDING,
            result?.sort?.order,
        )
        assertEquals(
            1,
            subscriptions,
        )
    }
}
