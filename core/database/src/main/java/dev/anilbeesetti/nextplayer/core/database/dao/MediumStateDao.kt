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
    suspend fun setVideosLiked(uris: Set<String>, likedAt: Long?) {
        for (uri in uris) {
            val state = get(uri = uri)
            if (likedAt != null && state?.likedAt == null) {
                upsert((state ?: MediumStateEntity(uriString = uri)).copy(likedAt = likedAt))
            } else if (likedAt == null && state?.likedAt != null) {
                upsert(state.copy(likedAt = null))
            }
        }
    }

    @Query("SELECT * FROM media_state WHERE uri = :uri")
    suspend fun get(uri: String): MediumStateEntity?

    @Query("SELECT * FROM media_state WHERE uri = :uri")
    fun getAsFlow(uri: String): Flow<MediumStateEntity?>

    @Query("SELECT * FROM media_state")
    fun getAll(): Flow<List<MediumStateEntity>>

    @Query("UPDATE media_state SET last_played_time = NULL")
    suspend fun clearPlaybackHistory()

    @Query("UPDATE media_state SET last_played_time = NULL WHERE uri IN (:uris)")
    suspend fun clearLastPlayedTimes(uris: List<String>)

    @Query("DELETE FROM media_state WHERE uri in (:uris)")
    suspend fun delete(uris: List<String>)
}
