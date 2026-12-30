package dev.anilbeesetti.nextplayer.core.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "media_state",
    indices = [
        Index(
            value = ["uri"],
            unique = true,
        ),
    ],
)
data class MediumStateEntity(
    @PrimaryKey
    @ColumnInfo(name = "uri")
    val uriString: String,
    @ColumnInfo(name = "playback_position")
    val playbackPosition: Long = 0,
    @ColumnInfo(name = "audio_track_index")
    val audioTrackIndex: Int? = null,
    @ColumnInfo(name = "subtitle_track_index")
    val subtitleTrackIndex: Int? = null,
    @ColumnInfo(name = "last_played_time")
    val lastPlayedTime: Long? = null,
    @ColumnInfo(name = "duration")
    val duration: Long? = null,
    @ColumnInfo(name = "external_subs")
    val externalSubs: String = "",
    @ColumnInfo(
        name = "external_audio",
        defaultValue = "''",
    )
    val externalAudio: String = "",
    @ColumnInfo(name = "video_scale")
    val videoScale: Float = 1f,
    @ColumnInfo(name = "subtitle_delay")
    val subtitleDelayMilliseconds: Long = 0,
    @ColumnInfo(name = "subtitle_speed")
    val subtitleSpeed: Float = 1f,
    @ColumnInfo(name = "liked_at")
    val likedAt: Long? = null,

    @ColumnInfo(name = "video_decoder")
    val videoDecoder: String? = null,
)
