package dev.anilbeesetti.nextplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import dev.anilbeesetti.nextplayer.core.database.entities.MediumStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MediumStateDao {

    @Upsert
    suspend fun upsert(mediumState: MediumStateEntity)

    @Upsert
    suspend fun upsertAll(mediaStates: List<MediumStateEntity>)

    @Transaction
    suspend fun update(uri: String, transform: (MediumStateEntity) -> MediumStateEntity) {
        upsert(mediumState = transform(get(uri = uri) ?: MediumStateEntity(uriString = uri)))
    }

    @Transaction
    suspend fun setVideosLiked(uris: Set<String>, likedAt: Long?): Int {
        var changedCount = 0
        for (batch in uris.chunked(999)) {
            if (likedAt == null) {
                changedCount += clearLikedTimes(batch)
            } else {
                val states = getByUris(batch).associateBy { it.uriString }
                val updates = batch.mapNotNull { uri ->
                    val state = states[uri] ?: MediumStateEntity(uriString = uri)
                    if (state.likedAt == null) state.copy(likedAt = likedAt) else null
                }
                if (updates.isNotEmpty()) {
                    upsertAll(updates)
                    changedCount += updates.size
                }
            }
        }
        return changedCount
    }

    @Query("SELECT * FROM media_state WHERE uri IN (:uris)")
    suspend fun getByUris(uris: List<String>): List<MediumStateEntity>

    @Query("UPDATE media_state SET liked_at = NULL WHERE uri IN (:uris) AND liked_at IS NOT NULL")
    suspend fun clearLikedTimes(uris: List<String>): Int

    @Query("SELECT * FROM media_state WHERE uri = :uri")
    suspend fun get(uri: String): MediumStateEntity?

    @Query("SELECT * FROM media_state WHERE uri = :uri")
    fun getAsFlow(uri: String): Flow<MediumStateEntity?>

    @Query("SELECT * FROM media_state")
    fun getAll(): Flow<List<MediumStateEntity>>

    @Query("SELECT * FROM media_state WHERE liked_at IS NOT NULL")
    fun getLiked(): Flow<List<MediumStateEntity>>

    @Query("UPDATE media_state SET last_played_time = NULL")
    suspend fun clearPlaybackHistory()

    @Transaction
    suspend fun clearLastPlayedTimes(uris: List<String>) {
        for (batch in uris.chunked(999)) clearLastPlayedTimesBatch(batch)
    }

    @Query("UPDATE media_state SET last_played_time = NULL WHERE uri IN (:uris)")
    suspend fun clearLastPlayedTimesBatch(uris: List<String>)

    @Transaction
    suspend fun delete(uris: List<String>) {
        for (batch in uris.chunked(999)) deleteBatch(batch)
    }

    @Query("DELETE FROM media_state WHERE uri IN (:uris)")
    suspend fun deleteBatch(uris: List<String>)
}
