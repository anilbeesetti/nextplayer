package dev.anilbeesetti.nextplayer.core.data.repository

import dev.anilbeesetti.nextplayer.core.database.dao.PlaylistDao
import dev.anilbeesetti.nextplayer.core.database.entities.PlaylistEntity
import dev.anilbeesetti.nextplayer.core.database.entities.PlaylistItemEntity
import dev.anilbeesetti.nextplayer.core.database.entities.PlaylistSummaryEntity
import dev.anilbeesetti.nextplayer.core.database.entities.PlaylistWithItems
import dev.anilbeesetti.nextplayer.core.model.M3UPlaylist
import dev.anilbeesetti.nextplayer.core.model.M3UPlaylistItem
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistItemRecord
import dev.anilbeesetti.nextplayer.core.model.PlaylistRecord
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single

@Single
class LocalPlaylistRepository(private val playlistDao: PlaylistDao) : PlaylistRepository {

    override fun observePlaylists(): Flow<List<PlaylistSummary>> =
        playlistDao.observeSummaries().map { summaries ->
            summaries.map(transform = PlaylistSummaryEntity::toModel)
        }.flowOn(Dispatchers.Default)

    override fun observePlaylist(playlistId: Long): Flow<PlaylistRecord?> =
        playlistDao.observePlaylist(playlistId = playlistId)
            .map { it?.toModel() }
            .flowOn(Dispatchers.Default)

    override suspend fun getPlaylist(playlistId: Long): PlaylistRecord? =
        withContext(Dispatchers.Default) {
            playlistDao.getPlaylist(playlistId = playlistId)?.toModel()
        }

    override suspend fun create(
        name: String,
        videoUris: List<String>,
        artwork: PlaylistArtwork?,
    ): Long = playlistDao.createPlaylist(
        name = name.validatedName(),
        uris = videoUris.distinct(),
        artwork = artwork?.encodeForStorage(),
    )

    override suspend fun createM3U(
        type: PlaylistType,
        source: String,
        playlist: M3UPlaylist,
        artwork: PlaylistArtwork?,
    ): Long = withContext(Dispatchers.Default) {
        require(value = type == PlaylistType.M3U_URL || type == PlaylistType.M3U_FILE)
        val refreshedAt = System.currentTimeMillis()
        playlistDao.createM3UPlaylist(
            playlist = PlaylistEntity(
                name = playlist.playlistName.validatedName(),
                type = type.name,
                source = source,
                lastRefreshedAt = refreshedAt,
                artwork = artwork?.encodeForStorage(),
            ),
            items = playlist.items.toEntities(),
        )
    }

    override suspend fun replaceM3UItems(playlistId: Long, items: List<M3UPlaylistItem>) {
        val entries = withContext(Dispatchers.Default) { items.toEntities(playlistId = playlistId) }
        playlistDao.replaceM3UItems(
            playlistId = playlistId,
            items = entries,
            refreshedAt = System.currentTimeMillis(),
        )
    }

    override suspend fun updateDetails(playlistId: Long, name: String, artwork: PlaylistArtwork?) {
        playlistDao.updatePlaylistDetails(
            playlistId = playlistId,
            name = name.validatedName(),
            artwork = artwork?.encodeForStorage(),
        )
    }

    override suspend fun delete(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId = playlistId)
    }

    override suspend fun addVideos(playlistId: Long, videoUris: List<String>): Int {
        playlistDao.requireLocalPlaylist(playlistId = playlistId)
        return playlistDao.addItems(
            playlistId = playlistId,
            videoUris.distinct(),
        )
    }

    override suspend fun addVideosToPlaylists(
        playlistIds: Set<Long>,
        videoUris: List<String>,
    ): Int = playlistDao.addItemsToPlaylists(
        playlistIds,
        videoUris.distinct(),
    )

    override suspend fun removeVideos(playlistId: Long, videoUris: Set<String>) {
        playlistDao.removeItems(
            playlistId = playlistId,
            uris = videoUris,
        )
    }

    override suspend fun replaceOrder(playlistId: Long, orderedUris: List<String>) {
        playlistDao.requireLocalPlaylist(playlistId = playlistId)
        playlistDao.replaceOrder(
            playlistId = playlistId,
            orderedUris = orderedUris,
        )
    }

    override suspend fun markVideoPlayed(playlistId: Long, itemId: Long) {
        playlistDao.markItemPlayed(
            playlistId = playlistId,
            itemId = itemId,
            playedAt = System.currentTimeMillis(),
        )
    }

    override suspend fun countFilePlaylistsBySource(source: String): Int =
        playlistDao.countPlaylistsByTypeAndSource(
            PlaylistType.M3U_FILE.name,
            source = source,
        )
}

private fun String.validatedName(): String =
    trim().also { require(it.isNotEmpty()) { "Playlist name cannot be blank" } }

private fun PlaylistSummaryEntity.toModel() = PlaylistSummary(
    id = id,
    name = name,
    type = PlaylistType.valueOf(value = type),
    itemCount = itemCount,
    lastRefreshedAt = lastRefreshedAt,
    artwork = artwork.decodeArtwork(),
    collageVideoUris = collageVideoUris?.lines().orEmpty(),
    createdAt = createdAt,
)

private fun PlaylistWithItems.toModel() = PlaylistRecord(
    id = playlist.id,
    name = playlist.name,
    type = PlaylistType.valueOf(playlist.type),
    source = playlist.source,
    items = items.sortedBy { it.position }.map { item ->
        PlaylistItemRecord(
            id = item.id,
            position = item.position,
            uri = item.uri,
            title = item.title,
            tvgLogo = item.tvgLogo,
            duration = item.duration,
            groupTitle = item.groupTitle,
            lastPlayedAt = item.lastPlayedAt,
        )
    },
    lastRefreshedAt = playlist.lastRefreshedAt,
    artwork = playlist.artwork.decodeArtwork(),
)

private fun String?.decodeArtwork(): PlaylistArtwork? = this?.let {
    try {
        Json.decodeFromString<PlaylistArtwork>(it)
    } catch (_: SerializationException) {
        null
    }
}

private fun List<M3UPlaylistItem>.toEntities(playlistId: Long = 0): List<PlaylistItemEntity> =
    mapIndexed { position, item ->
        PlaylistItemEntity(
            playlistId = playlistId,
            uri = item.uri,
            position = position,
            title = item.title,
            tvgLogo = item.tvgLogo,
            duration = item.duration,
            groupTitle = item.groupTitle,
        )
    }

private fun PlaylistArtwork.encodeForStorage(): String {
    require(this !is PlaylistArtwork.Image || thumbnail.length <= 128 * 1024) {
        "Playlist image exceeds the thumbnail size limit"
    }
    return Json.encodeToString<PlaylistArtwork>(this)
}
