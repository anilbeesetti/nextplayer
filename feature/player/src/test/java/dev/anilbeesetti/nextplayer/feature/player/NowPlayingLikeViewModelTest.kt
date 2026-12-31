package dev.anilbeesetti.nextplayer.feature.player

import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NowPlayingLikeViewModelTest {
    private val repository = FakeMediaRepository()

    @Test
    fun librarySnapshotKeepsBothTracksAvailableAndUpdatesTheCorrectLike() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = NowPlayingLikeViewModel(repository)
        try {
            val firstUri = "content://media/external/video/media/8"
            val secondUri = "content://media/external/video/media/9"
            repository.videos += Video.sample.copy(uriString = firstUri)
            repository.videos += Video.sample.copy(
                uriString = secondUri,
                likedAt = 1,
            )
            val likes = viewModel.libraryLikes
            backgroundScope.launch { likes.collect {} }
            runCurrent()

            assertEquals(
                mapOf(
                    firstUri to false,
                    secondUri to true,
                ),
                likes.value,
            )
            viewModel.setLiked(
                like = NowPlayingLike(
                    secondUri,
                    true,
                ),
                liked = false,
            )
            runCurrent()
            assertEquals(
                mapOf(
                    firstUri to false,
                    secondUri to false,
                ),
                likes.value,
            )
        } finally {
            viewModel.viewModelScope.cancel()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun likeChangesAreSharedWithTheLibrary() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = NowPlayingLikeViewModel(repository)
        try {
            val uri = "content://media/external/video/media/8"
            repository.videos += Video.sample.copy(uriString = uri)
            val like = viewModel.observeLike(uri).first()!!
            assertEquals(
                false,
                like.liked,
            )
            viewModel.setLiked(
                like,
                liked = true,
            )
            runCurrent()
            assertEquals(
                uri,
                repository.observeLikedVideos().first().single().uriString,
            )

            repository.setVideosLiked(
                uris = setOf(uri),
                liked = false,
            )
            assertEquals(
                false,
                viewModel.observeLike(uri).first()?.liked,
            )
            assertNull(viewModel.observeLike("https://example.com/video.mp4").firstOrNull())
        } finally {
            viewModel.viewModelScope.cancel()
            runCurrent()
            Dispatchers.resetMain()
        }
    }
}
