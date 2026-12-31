package dev.anilbeesetti.nextplayer.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

internal data class NowPlayingLike(val uri: String, val liked: Boolean)

@KoinViewModel
internal class NowPlayingLikeViewModel(private val mediaRepository: MediaRepository) : ViewModel() {
    val libraryLikes: StateFlow<Map<String, Boolean>?> = mediaRepository.observeLibraryVideoLikes()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
            initialValue = null,
        )

    fun observeLike(uri: String): Flow<NowPlayingLike?> = flow {
        val video = mediaRepository.getVideoByUri(uri) ?: return@flow
        emitAll(
            mediaRepository.observeVideoLiked(video.uriString).map { liked ->
                NowPlayingLike(
                    uri = video.uriString,
                    liked = liked,
                )
            },
        )
    }

    fun setLiked(like: NowPlayingLike, liked: Boolean) {
        viewModelScope.launch {
            mediaRepository.setVideosLiked(
                uris = setOf(like.uri),
                liked = liked,
            )
        }
    }
}
