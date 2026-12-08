package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PlaylistRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.PlaylistRecord
import dev.anilbeesetti.nextplayer.core.model.Sort
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory
import org.koin.core.annotation.Named

@Factory
class GetSavedPlaylistPlaybackUseCase(
    private val playlists: PlaylistRepository,
    private val media: MediaRepository,
    private val preferences: PreferencesRepository,
    @Named(DiQualifiers.DEFAULT_DISPATCHER) private val dispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(playlistId: Long): PlaylistRecord? = withContext(dispatcher) {
        val record = playlists.getPlaylist(playlistId) ?: return@withContext null
        val sort = preferences.storedApplicationPreferences.first().playlistItemSorts[playlistId]
        if (sort == null || sort.by == Sort.By.DEFAULT) return@withContext record

        val order = record.resolve(media.observeVideos().first()).sortedItems(sort)
        val byId = record.items.associateBy { it.id }
        val orderedRecords = order.mapNotNull { byId[it.id] }
        val resolvedIds = orderedRecords.mapTo(hashSetOf()) { it.id }
        record.copy(items = orderedRecords + record.items.filterNot { it.id in resolvedIds })
    }
}
