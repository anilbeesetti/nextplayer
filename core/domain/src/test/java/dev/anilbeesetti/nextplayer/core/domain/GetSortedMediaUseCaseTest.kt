package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import java.util.Date
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class GetSortedMediaUseCaseTest {

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun viewModeChangesReuseVideoObservationAndKeepRecentlyPlayedInScope() = runTest {
        val path = "/storage/emulated/0/Movies"
        val directVideo = Video.sample.copy(
            path = "$path/direct.mp4",
            parentPath = path,
            nameWithExtension = "Video 10.mp4",
            lastPlayedAt = Date(2),
        )
        val nestedVideo = Video.sample.copy(
            path = "$path/Nested/nested.mp4",
            parentPath = "$path/Nested",
            nameWithExtension = "Video 2.mp4",
            lastPlayedAt = Date(2),
        )
        val directTie = directVideo.copy(
            path = "$path/tie.mp4",
            lastPlayedAt = null,
        )
        val firstVideo = directTie.copy(
            path = "$path/first.mp4",
            nameWithExtension = "Video 1.mp4",
        )
        val ascendingVideos = listOf(
            firstVideo,
            directVideo,
            directTie,
        )
        val fakeMediaRepository = FakeMediaRepository().apply {
            videos.addAll(
                listOf(
                    directVideo,
                    directTie,
                    nestedVideo,
                    firstVideo,
                ),
            )
        }
        var collections = 0
        val mediaRepository = object : MediaRepository by fakeMediaRepository {
            override fun observePickerVideos(folderPath: String?): Flow<List<Video>> =
                fakeMediaRepository.observeVideos(folderPath).onStart { collections++ }
        }
        val preferencesRepository = FakePreferencesRepository()
        preferencesRepository.updateApplicationPreferences {
            it.copy(
                mediaViewMode = MediaViewMode.FOLDERS,
                sortBy = Sort.By.TITLE,
                sortOrder = Sort.Order.ASCENDING,
            )
        }
        val dispatcher = StandardTestDispatcher(testScheduler)
        val useCase = GetSortedMediaUseCase(
            mediaRepository = mediaRepository,
            getFolderTreeMediaUseCase = GetFolderTreeMediaUseCase(
                mediaRepository = mediaRepository,
                preferencesRepository = preferencesRepository,
                defaultDispatcher = dispatcher,
            ),
            preferencesRepository = preferencesRepository,
            defaultDispatcher = dispatcher,
        )

        val results = Channel<MediaPickerContent>(capacity = Channel.CONFLATED)
        backgroundScope.launch { useCase(path).collect { results.send(it) } }

        val flat = results.receive()
        assertEquals(
            ascendingVideos,
            flat.media.videos,
        )
        assertEquals(
            emptyList<Any>(),
            flat.media.folders,
        )
        assertEquals(
            directVideo,
            flat.recentlyPlayedVideo,
        )

        preferencesRepository.updateApplicationPreferences {
            it.copy(mediaViewMode = MediaViewMode.FOLDER_TREE)
        }

        val tree = results.receive()
        assertEquals(
            ascendingVideos,
            tree.media.videos,
        )
        assertEquals(
            listOf(nestedVideo.parentPath),
            tree.media.folders.map { it.path },
        )
        assertEquals(
            nestedVideo,
            tree.recentlyPlayedVideo,
        )
        preferencesRepository.updateApplicationPreferences {
            it.copy(sortOrder = Sort.Order.DESCENDING)
        }
        val descending = results.receive()
        assertEquals(
            Sort.Order.DESCENDING,
            descending.media.sort?.order,
        )
        assertEquals(
            directVideo,
            descending.recentlyPlayedVideo,
        )
        val descendingVideos = listOf(
            directVideo,
            directTie,
            firstVideo,
        )
        assertEquals(
            descendingVideos,
            descending.media.videos,
        )

        preferencesRepository.updateApplicationPreferences {
            it.copy(excludeFolders = listOf(nestedVideo.parentPath))
        }
        val excluded = results.receive()
        assertEquals(
            emptyList<Any>(),
            excluded.media.folders,
        )
        assertEquals(
            descendingVideos,
            excluded.media.videos,
        )
        assertEquals(
            directVideo,
            excluded.recentlyPlayedVideo,
        )

        preferencesRepository.updateApplicationPreferences {
            it.copy(sortBy = Sort.By.SIZE)
        }
        preferencesRepository.updateApplicationPreferences {
            it.copy(
                sortBy = Sort.By.LENGTH,
                sortOrder = Sort.Order.ASCENDING,
            )
        }
        runCurrent()
        assertEquals(
            Sort(
                by = Sort.By.LENGTH,
                order = Sort.Order.ASCENDING,
            ),
            results.receive().media.sort,
        )
        assertEquals(
            1,
            collections,
        )
    }
}
