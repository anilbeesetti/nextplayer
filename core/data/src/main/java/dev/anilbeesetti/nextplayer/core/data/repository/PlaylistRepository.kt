package dev.anilbeesetti.nextplayer.core.data.repository

import dev.anilbeesetti.nextplayer.core.model.M3UPlaylist
import dev.anilbeesetti.nextplayer.core.model.M3UPlaylistItem
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistRecord
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import kotlinx.coroutines.flow.Flow

interface PlaylistRepository {

    fun observePlaylists(): Flow<List<PlaylistSummary>>

    fun observePlaylist(playlistId: Long): Flow<PlaylistRecord?>

    suspend fun getPlaylist(playlistId: Long): PlaylistRecord?

    suspend fun create(
        name: String,
        videoUris: List<String> = emptyList(),
        artwork: PlaylistArtwork? = null,
    ): Long

    suspend fun createM3U(
        type: PlaylistType,
        source: String,
        playlist: M3UPlaylist,
        artwork: PlaylistArtwork? = null,
    ): Long

    suspend fun replaceM3UItems(playlistId: Long, items: List<M3UPlaylistItem>)

    suspend fun updateDetails(playlistId: Long, name: String, artwork: PlaylistArtwork?)

    suspend fun delete(playlistId: Long)

    suspend fun addVideos(playlistId: Long, videoUris: List<String>): Int

    suspend fun addVideosToPlaylists(playlistIds: Set<Long>, videoUris: List<String>): Int

    suspend fun removeVideos(playlistId: Long, videoUris: Set<String>)

    suspend fun replaceOrder(playlistId: Long, orderedUris: List<String>)

    suspend fun markVideoPlayed(playlistId: Long, itemId: Long)

    suspend fun countFilePlaylistsBySource(source: String): Int
}
