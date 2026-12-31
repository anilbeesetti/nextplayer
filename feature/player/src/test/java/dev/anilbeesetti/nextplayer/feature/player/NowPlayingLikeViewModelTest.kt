package dev.anilbeesetti.nextplayer.feature.player

import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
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
    @Test
    fun likeChangesAreSharedWithTheLibrary() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val uri = "content://media/external/video/media/8"
            val repository = FakeMediaRepository().apply {
                videos += Video.sample.copy(uriString = uri)
            }
            val viewModel = NowPlayingLikeViewModel(repository)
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
            Dispatchers.resetMain()
        }
    }
}
