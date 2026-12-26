package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class GetSortedMediaUseCaseTest {

    @Test
    fun viewModeChangesReuseVideoObservationAndKeepRecentlyPlayedInScope() = runTest {
        val path = "/storage/emulated/0/Movies"
        val directVideo = Video.sample.copy(
            path = "$path/direct.mp4",
            parentPath = path,
            lastPlayedAt = Date(1),
        )
        val nestedVideo = Video.sample.copy(
            path = "$path/Nested/nested.mp4",
            parentPath = "$path/Nested",
            lastPlayedAt = Date(2),
        )
        val fakeMediaRepository = FakeMediaRepository().apply {
            videos.addAll(
                listOf(
                    directVideo,
                    nestedVideo,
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
                sortOrder = Sort.Order.ASCENDING,
            )
        }
        val useCase = GetSortedMediaUseCase(
            mediaRepository = mediaRepository,
            getFolderTreeMediaUseCase = GetFolderTreeMediaUseCase(
                mediaRepository = mediaRepository,
                preferencesRepository = preferencesRepository,
                defaultDispatcher = Dispatchers.Unconfined,
            ),
            preferencesRepository = preferencesRepository,
            defaultDispatcher = Dispatchers.Unconfined,
        )

        val results = Channel<MediaPickerContent>(capacity = Channel.CONFLATED)
        backgroundScope.launch { useCase(path).collect { results.send(it) } }

        val flat = results.receive()
        assertEquals(
            listOf(directVideo),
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
            listOf(directVideo),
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
        assertEquals(
            Sort.Order.DESCENDING,
            results.receive().media.sort?.order,
        )
        assertEquals(
            1,
            collections,
        )
    }
}
