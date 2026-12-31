package dev.anilbeesetti.nextplayer.feature.playlist

import android.net.Uri
import androidx.activity.ComponentActivity
import dev.anilbeesetti.nextplayer.core.common.service.system.SystemService
import dev.anilbeesetti.nextplayer.core.data.repository.PlaylistRepository
import dev.anilbeesetti.nextplayer.core.model.M3UPlaylist
import dev.anilbeesetti.nextplayer.core.model.M3UPlaylistItem
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistRecord
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal data class CreateM3UCall(
    val type: PlaylistType,
    val source: String,
    val playlist: M3UPlaylist,
    val artwork: PlaylistArtwork?,
)

internal class FakePlaylistRepository : PlaylistRepository {
    val playlists = MutableStateFlow<List<PlaylistSummary>>(value = emptyList())
    val playlist = MutableStateFlow<PlaylistRecord?>(value = null)
    val records = mutableMapOf<Long, PlaylistRecord>()
    val deletedIds = mutableListOf<Long>()
    var deleteFailureId: Long? = null
    var createdUris: List<String>? = null
    val createM3UCalls = mutableListOf<CreateM3UCall>()
    val replacementCalls = mutableListOf<Pair<Long, List<M3UPlaylistItem>>>()
    var createM3UFailure: Throwable? = null
    var replaceFailure: Throwable? = null
    var createdId: Long = 42

    override fun observePlaylists(): Flow<List<PlaylistSummary>> = playlists

    override fun observePlaylist(playlistId: Long): Flow<PlaylistRecord?> = playlist

    override suspend fun getPlaylist(playlistId: Long): PlaylistRecord? =
        records[playlistId] ?: playlist.value

    override suspend fun create(
        name: String,
        videoUris: List<String>,
        artwork: PlaylistArtwork?,
    ): Long {
        createdUris = videoUris
        return createdId
    }

    override suspend fun createM3U(
        type: PlaylistType,
        source: String,
        playlist: M3UPlaylist,
        artwork: PlaylistArtwork?,
    ): Long {
        createM3UCalls += CreateM3UCall(
            type = type,
            source = source,
            playlist = playlist,
            artwork = artwork,
        )
        createM3UFailure?.let { throw it }
        return createdId
    }

    override suspend fun replaceM3UItems(playlistId: Long, items: List<M3UPlaylistItem>) {
        replacementCalls += playlistId to items
        replaceFailure?.let { throw it }
    }

    override suspend fun updateDetails(playlistId: Long, name: String, artwork: PlaylistArtwork?) {
        val current = playlist.value ?: return
        if (current.id == playlistId) {
            playlist.value = current.copy(
                name = name,
                artwork = artwork,
            )
        }
    }

    override suspend fun delete(playlistId: Long) {
        check(deleteFailureId != playlistId)
        deletedIds += playlistId
        records.remove(playlistId)
        playlists.value = playlists.value.filterNot { it.id == playlistId }
        if (playlist.value?.id == playlistId) playlist.value = null
    }

    override suspend fun addVideos(playlistId: Long, videoUris: List<String>): Int = 0

    val addVideosToPlaylistsCalls = mutableListOf<Pair<Set<Long>, List<String>>>()

    override suspend fun addVideosToPlaylists(
        playlistIds: Set<Long>,
        videoUris: List<String>,
    ): Int {
        addVideosToPlaylistsCalls.add(playlistIds to videoUris)
        return playlistIds.size * videoUris.size
    }

    val removalCalls = mutableListOf<Set<String>>()
    var removalFailure: Throwable? = null

    override suspend fun removeVideos(playlistId: Long, videoUris: Set<String>) {
        removalFailure?.let { throw it }
        removalCalls.add(videoUris)
        playlist.value = playlist.value?.let { record ->
            record.copy(items = record.items.filterNot { it.uri in videoUris })
        }
    }

    var reorderedUris: List<String>? = null

    override suspend fun replaceOrder(playlistId: Long, orderedUris: List<String>) {
        reorderedUris = orderedUris
    }

    override suspend fun markVideoPlayed(playlistId: Long, itemId: Long) = Unit

    var countFilePlaylistsFailure: Exception? = null

    override suspend fun countFilePlaylistsBySource(source: String): Int {
        countFilePlaylistsFailure?.let { throw it }
        return 0
    }
}

internal class FakeSystemService : SystemService {
    val toasts = mutableListOf<String>()

    override fun initialize(activity: ComponentActivity) = Unit

    override suspend fun pickFolder(): Uri? = null

    override fun getString(stringResId: Int): String = "string-$stringResId"

    override fun getQuantityString(
        pluralsResId: Int,
        quantity: Int,
        vararg formatArgs: Any,
    ): String = "plurals-$pluralsResId-$quantity"

    override fun showToast(text: String, duration: Int) {
        toasts += text
    }
}
