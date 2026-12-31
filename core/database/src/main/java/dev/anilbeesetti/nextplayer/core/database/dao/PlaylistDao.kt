package dev.anilbeesetti.nextplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import dev.anilbeesetti.nextplayer.core.database.entities.PlaylistEntity
import dev.anilbeesetti.nextplayer.core.database.entities.PlaylistItemEntity
import dev.anilbeesetti.nextplayer.core.database.entities.PlaylistSummaryEntity
import dev.anilbeesetti.nextplayer.core.database.entities.PlaylistWithItems
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {

    @Query(
        """
        SELECT playlist.id, playlist.name, playlist.type, playlist.last_refreshed_at, playlist.artwork,
            playlist.created_at,
            COUNT(playlist_item.uri) AS item_count,
            CASE WHEN playlist.artwork IS NULL THEN (
                SELECT group_concat(cover_uri, char(10)) FROM (
                    SELECT COALESCE(tvg_logo, uri) AS cover_uri FROM playlist_item
                    WHERE playlist_id = playlist.id
                        AND (tvg_logo IS NOT NULL OR uri LIKE 'content://%' OR uri LIKE 'file://%')
                    ORDER BY position
                    LIMIT 4
                )
            ) END AS collage_video_uris
        FROM playlist
        LEFT JOIN playlist_item ON playlist.id = playlist_item.playlist_id
        GROUP BY playlist.id
        ORDER BY playlist.created_at, playlist.id
        """,
    )
    fun observeSummaries(): Flow<List<PlaylistSummaryEntity>>

    @Transaction
    @Query("SELECT * FROM playlist WHERE id = :playlistId")
    fun observePlaylist(playlistId: Long): Flow<PlaylistWithItems?>

    @Transaction
    @Query("SELECT * FROM playlist WHERE id = :playlistId")
    suspend fun getPlaylist(playlistId: Long): PlaylistWithItems?

    @Query("SELECT * FROM playlist WHERE id = :playlistId")
    suspend fun getPlaylistEntity(playlistId: Long): PlaylistEntity?

    @Query("SELECT * FROM playlist_item WHERE playlist_id = :playlistId ORDER BY position")
    suspend fun getItems(playlistId: Long): List<PlaylistItemEntity>

    @Query("SELECT * FROM playlist_item")
    suspend fun getAllItems(): List<PlaylistItemEntity>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItems(items: List<PlaylistItemEntity>): List<Long>

    @Query("UPDATE playlist SET name = :name, artwork = :artwork WHERE id = :playlistId")
    suspend fun updatePlaylistDetails(playlistId: Long, name: String, artwork: String?)

    @Query("DELETE FROM playlist WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_item WHERE playlist_id = :playlistId")
    suspend fun deleteItemsForPlaylist(playlistId: Long)

    @Query(
        """
        UPDATE playlist
        SET last_refreshed_at = :refreshedAt
        WHERE id = :playlistId
        """,
    )
    suspend fun updateLastRefreshedAt(playlistId: Long, refreshedAt: Long)

    @Query("SELECT COUNT(*) FROM playlist WHERE type = :type AND source = :source")
    suspend fun countPlaylistsByTypeAndSource(type: String, source: String): Int

    @Query(
        """
        UPDATE playlist_item
        SET last_played_at = :playedAt
        WHERE playlist_id = :playlistId AND id = :itemId
        """,
    )
    suspend fun updateLastPlayedAt(playlistId: Long, itemId: Long, playedAt: Long): Int

    @Delete
    suspend fun deleteItems(items: List<PlaylistItemEntity>)

    @Query("UPDATE playlist_item SET position = position + :offset WHERE playlist_id = :playlistId")
    suspend fun shiftPositions(playlistId: Long, offset: Int)

    @Update
    suspend fun updateItems(items: List<PlaylistItemEntity>)

    @Transaction
    suspend fun createPlaylist(name: String, uris: List<String>, artwork: String? = null): Long {
        val playlistId = insertPlaylist(
            playlist = PlaylistEntity(
                name = name,
                artwork = artwork,
            ),
        )
        addItems(
            playlistId = playlistId,
            uris = uris,
        )
        return playlistId
    }

    @Transaction
    suspend fun createM3UPlaylist(
        playlist: PlaylistEntity,
        items: List<PlaylistItemEntity>,
    ): Long {
        val playlistId = insertPlaylist(playlist = playlist)
        insertItems(items.map { it.copy(playlistId = playlistId) })
        return playlistId
    }

    @Transaction
    suspend fun replaceM3UItems(
        playlistId: Long,
        items: List<PlaylistItemEntity>,
        refreshedAt: Long,
    ) {
        require(value = getPlaylistEntity(playlistId = playlistId)?.type in LINKED_PLAYLIST_TYPES) {
            "Only linked playlists can be refreshed"
        }
        val previousItems = getItems(playlistId = playlistId)
        val previousByUri = previousItems.groupBy { it.uri }
        val newCountsByUri = items.groupingBy { it.uri }.eachCount()
        val previousByTitle = previousItems.groupBy { it.uri to it.title }
            .mapValues { (_, matches) -> ArrayDeque(matches) }
        deleteItemsForPlaylist(playlistId = playlistId)
        insertItems(
            items.map { item ->
                val previous = previousByUri[item.uri]?.singleOrNull()
                    ?.takeIf { newCountsByUri[item.uri] == 1 }
                    ?: previousByTitle[item.uri to item.title]?.removeFirstOrNull()
                item.copy(
                    id = previous?.id ?: 0,
                    playlistId = playlistId,
                    lastPlayedAt = previous?.lastPlayedAt,
                )
            },
        )
        updateLastRefreshedAt(
            playlistId = playlistId,
            refreshedAt = refreshedAt,
        )
    }

    suspend fun requireLocalPlaylist(playlistId: Long) {
        require(value = getPlaylistEntity(playlistId = playlistId)?.type == LOCAL_PLAYLIST_TYPE) {
            "Only local playlists can be edited"
        }
    }

    @Transaction
    suspend fun addItemsToPlaylists(playlistIds: Set<Long>, uris: List<String>): Int =
        playlistIds.sumOf { playlistId ->
            requireLocalPlaylist(playlistId)
            addItems(
                playlistId,
                uris,
            )
        }

    @Transaction
    suspend fun addItems(playlistId: Long, uris: List<String>): Int {
        val currentItems = getItems(playlistId = playlistId)
        val knownUris = currentItems.mapTo(destination = mutableSetOf()) { it.uri }
        var nextPosition = currentItems.size
        val newItems = uris.mapNotNull { uri ->
            if (knownUris.add(element = uri)) {
                PlaylistItemEntity(
                    playlistId = playlistId,
                    uri = uri,
                    position = nextPosition++,
                )
            } else {
                null
            }
        }
        return insertItems(items = newItems).count { it != -1L }
    }

    @Transaction
    suspend fun removeItems(playlistId: Long, uris: Set<String>) {
        requireLocalPlaylist(playlistId)
        val itemsToDelete = getItems(playlistId).filter { it.uri in uris }
        if (itemsToDelete.isEmpty()) return

        deleteItems(itemsToDelete)
        normalizePositions(playlistId = playlistId)
    }

    @Transaction
    suspend fun markItemPlayed(playlistId: Long, itemId: Long, playedAt: Long) {
        require(
            value =
                updateLastPlayedAt(
                    playlistId = playlistId,
                    itemId = itemId,
                    playedAt = playedAt,
                ) == 1,
        ) { "Last played item must belong to the playlist" }
    }

    @Transaction
    suspend fun replaceOrder(playlistId: Long, orderedUris: List<String>) {
        val currentItems = getItems(playlistId = playlistId)
        require(value = orderedUris.size == orderedUris.distinct().size) {
            "Playlist order must not contain duplicate URIs"
        }
        val itemsByUri = currentItems.associateBy { it.uri }
        require(orderedUris.all(itemsByUri::containsKey)) {
            "Playlist order must contain only current items"
        }
        val visibleUris = orderedUris.toSet()
        val reordered = orderedUris.iterator()
        // Keep currently unavailable entries in their stored slots.
        val completeOrder = currentItems.map {
            if (it.uri in visibleUris) reordered.next() else it.uri
        }
        if (completeOrder == currentItems.map { it.uri }) return

        shiftPositions(
            playlistId = playlistId,
            offset = currentItems.size + 1,
        )
        updateItems(
            completeOrder.mapIndexed { position, uri ->
                itemsByUri.getValue(key = uri).copy(position = position)
            },
        )
    }

    @Transaction
    suspend fun removeMissingLocalItems(existingUris: Set<String>) {
        val localPlaylistIds = getLocalPlaylistIds().toSet()
        val missingItems = getAllItems().filter {
            it.playlistId in localPlaylistIds && it.uri !in existingUris
        }
        if (missingItems.isEmpty()) return

        deleteItems(items = missingItems)
        missingItems.map { it.playlistId }.distinct().forEach { playlistId ->
            normalizePositions(playlistId = playlistId)
        }
    }

    private suspend fun normalizePositions(playlistId: Long) {
        val items = getItems(playlistId = playlistId)
        if (items.withIndex().all { (index, item) -> item.position == index }) return

        shiftPositions(
            playlistId = playlistId,
            offset = items.last().position + 1,
        )
        updateItems(items.mapIndexed { position, item -> item.copy(position = position) })
    }

    @Query("SELECT id FROM playlist WHERE type = 'LOCAL'")
    suspend fun getLocalPlaylistIds(): List<Long>

    companion object {
        private const val LOCAL_PLAYLIST_TYPE = "LOCAL"
        private val LINKED_PLAYLIST_TYPES = setOf(
            "M3U_URL",
            "M3U_FILE",
        )
    }
}
