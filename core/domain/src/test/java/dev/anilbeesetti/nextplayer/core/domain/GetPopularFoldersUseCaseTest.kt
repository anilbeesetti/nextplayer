package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.Video
import java.util.Date
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class GetPopularFoldersUseCaseTest {
    @Test
    fun ranksByPlayedCountThenRecencyThenVideoCount() = runTest {
        val library = FakeMediaRepository()
        val preferences = FakePreferencesRepository()
        val dispatcher = StandardTestDispatcher(testScheduler)
        listOf(
            "/playedMore" to 100L,
            "/playedMore" to 200L,
            "/playedRecently" to 900L,
            "/moreVideos" to 300L,
            "/moreVideos" to null,
            "/fewerVideos" to 300L,
            "/neverPlayed" to null,
        ).forEachIndexed { index, (folder, playedAt) ->
            library.videos += Video.sample.copy(
                id = index.toLong(),
                path = "$folder/$index.mp4",
                parentPath = folder,
                lastPlayedAt = playedAt?.let(::Date),
            )
        }
        val useCase = GetPopularFoldersUseCase(
            GetSortedFoldersUseCase(
                library,
                preferences,
                dispatcher,
            ),
            GetSortedVideosUseCase(
                library,
                preferences,
                dispatcher,
            ),
            dispatcher,
        )

        assertEquals(
            listOf(
                "/playedMore",
                "/playedRecently",
                "/moreVideos",
                "/fewerVideos",
            ),
            useCase(limit = 4).first().map { it.path },
        )
    }
}
