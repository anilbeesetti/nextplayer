package dev.anilbeesetti.nextplayer.feature.player.extensions

import android.net.Uri
import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.service.decoderMode

private const val MEDIA_METADATA_EXTERNAL_AUDIO_KEY = "external_audio"

val MediaMetadata.externalAudio: List<Uri>
    get() = extras?.getStringArrayList(MEDIA_METADATA_EXTERNAL_AUDIO_KEY)?.map {
        it.toUri()
    }.orEmpty()

fun MediaItem.withExternalAudio(uris: List<Uri>): MediaItem = buildUpon()
    .setMediaMetadata(
        mediaMetadata.buildUpon().setExtras(
            (mediaMetadata.extras?.let(block = ::Bundle) ?: Bundle()).apply {
                putStringArrayList(
                    MEDIA_METADATA_EXTERNAL_AUDIO_KEY,
                    ArrayList(
                        uris.map { it.toString() },
                    ),
                )
            },
        ).build(),
    ).build()

private const val MEDIA_METADATA_POSITION_KEY = "media_metadata_position"
private const val MEDIA_METADATA_AUDIO_TRACK_INDEX_KEY = "audio_track_index"
private const val MEDIA_METADATA_SUBTITLE_TRACK_INDEX_KEY = "subtitle_track_index"
private const val MEDIA_METADATA_VIDEO_ZOOM_KEY = "media_metadata_video_zoom"
private const val MEDIA_METADATA_SUBTITLE_DELAY_KEY = "media_metadata_subtitle_delay"
private const val MEDIA_METADATA_SUBTITLE_SPEED_KEY = "media_metadata_subtitle_speed"
private const val MEDIA_METADATA_VIDEO_DECODER_MODE_KEY = "media_metadata_video_decoder_mode"
private const val MEDIA_METADATA_AUDIO_DECODER_MODE_KEY = "media_metadata_audio_decoder_mode"
private const val MEDIA_METADATA_FFMPEG_EXTRACTION_KEY = "media_metadata_ffmpeg_extraction"

internal val VideoZoomRange = 0.25f..4f

private fun Bundle.setExtras(
    positionMs: Long?,
    videoScale: Float?,
    audioTrackIndex: Int?,
    subtitleTrackIndex: Int?,
    subtitleDelayMilliseconds: Long? = null,
    subtitleSpeed: Float? = null,
    videoDecoderMode: DecoderMode? = null,
    audioDecoderMode: DecoderMode? = null,
    ffmpegExtraction: Boolean? = null,
) = apply {
    positionMs?.let {
        putLong(
            MEDIA_METADATA_POSITION_KEY,
            it,
        )
    }
    videoScale?.let {
        putFloat(
            MEDIA_METADATA_VIDEO_ZOOM_KEY,
            it,
        )
    }
    audioTrackIndex?.let {
        putInt(
            MEDIA_METADATA_AUDIO_TRACK_INDEX_KEY,
            it,
        )
    }
    subtitleTrackIndex?.let {
        putInt(
            MEDIA_METADATA_SUBTITLE_TRACK_INDEX_KEY,
            it,
        )
    }
    subtitleDelayMilliseconds?.let {
        putLong(
            MEDIA_METADATA_SUBTITLE_DELAY_KEY,
            it,
        )
    }
    subtitleSpeed?.let {
        putFloat(
            MEDIA_METADATA_SUBTITLE_SPEED_KEY,
            it,
        )
    }
    videoDecoderMode?.let {
        putString(
            MEDIA_METADATA_VIDEO_DECODER_MODE_KEY,
            it.name,
        )
    }
    ffmpegExtraction?.let {
        putBoolean(
            MEDIA_METADATA_FFMPEG_EXTRACTION_KEY,
            it,
        )
    }
    audioDecoderMode?.let {
        putString(
            MEDIA_METADATA_AUDIO_DECODER_MODE_KEY,
            it.name,
        )
    }
}

fun MediaMetadata.Builder.setExtras(
    positionMs: Long? = null,
    videoScale: Float? = null,
    audioTrackIndex: Int? = null,
    subtitleTrackIndex: Int? = null,
    subtitleDelayMilliseconds: Long? = null,
    subtitleSpeed: Float? = null,
    videoDecoderMode: DecoderMode? = null,
    audioDecoderMode: DecoderMode? = null,
    ffmpegExtraction: Boolean? = null,
): MediaMetadata.Builder = setExtras(
    Bundle().setExtras(
        positionMs = positionMs,
        videoScale = videoScale,
        audioTrackIndex = audioTrackIndex,
        subtitleTrackIndex = subtitleTrackIndex,
        subtitleDelayMilliseconds = subtitleDelayMilliseconds,
        subtitleSpeed = subtitleSpeed,
        videoDecoderMode = videoDecoderMode,
        audioDecoderMode = audioDecoderMode,
        ffmpegExtraction = ffmpegExtraction,
    ),
)

val MediaMetadata.positionMs: Long?
    get() = extras?.run {
        getLong(MEDIA_METADATA_POSITION_KEY)
            .takeIf { containsKey(MEDIA_METADATA_POSITION_KEY) }
    }

internal fun MediaItem.withoutResumePosition(): MediaItem {
    val extras = mediaMetadata.extras?.takeIf { it.containsKey(MEDIA_METADATA_POSITION_KEY) }
        ?: return this
    return buildUpon().setMediaMetadata(
        mediaMetadata.buildUpon().setExtras(
            Bundle(extras).apply { remove(MEDIA_METADATA_POSITION_KEY) },
        ).build(),
    ).build()
}

val MediaMetadata.audioTrackIndex: Int?
    get() = extras?.run {
        getInt(MEDIA_METADATA_AUDIO_TRACK_INDEX_KEY)
            .takeIf { containsKey(MEDIA_METADATA_AUDIO_TRACK_INDEX_KEY) }
    }

val MediaMetadata.subtitleTrackIndex: Int?
    get() = extras?.run {
        getInt(MEDIA_METADATA_SUBTITLE_TRACK_INDEX_KEY)
            .takeIf { containsKey(MEDIA_METADATA_SUBTITLE_TRACK_INDEX_KEY) }
    }

val MediaMetadata.videoZoom: Float?
    get() = extras?.run {
        getFloat(MEDIA_METADATA_VIDEO_ZOOM_KEY)
            .takeIf { containsKey(MEDIA_METADATA_VIDEO_ZOOM_KEY) }
    }

val MediaMetadata.subtitleDelayMilliseconds: Long?
    get() = extras?.run {
        getLong(MEDIA_METADATA_SUBTITLE_DELAY_KEY)
            .takeIf { containsKey(MEDIA_METADATA_SUBTITLE_DELAY_KEY) }
    }

val MediaMetadata.subtitleSpeed: Float?
    get() = extras?.run {
        getFloat(MEDIA_METADATA_SUBTITLE_SPEED_KEY)
            .takeIf { containsKey(MEDIA_METADATA_SUBTITLE_SPEED_KEY) }
    }

val MediaMetadata.videoDecoderMode: DecoderMode?
    get() = extras?.decoderMode(key = MEDIA_METADATA_VIDEO_DECODER_MODE_KEY)

val MediaMetadata.audioDecoderMode: DecoderMode?
    get() = extras?.decoderMode(key = MEDIA_METADATA_AUDIO_DECODER_MODE_KEY)

fun MediaItem.copy(
    positionMs: Long? = this.mediaMetadata.positionMs,
    durationMs: Long? = this.mediaMetadata.durationMs,
    videoZoom: Float? = this.mediaMetadata.videoZoom,
    audioTrackIndex: Int? = this.mediaMetadata.audioTrackIndex,
    subtitleTrackIndex: Int? = this.mediaMetadata.subtitleTrackIndex,
    subtitleDelayMilliseconds: Long? = this.mediaMetadata.subtitleDelayMilliseconds,
    subtitleSpeed: Float? = this.mediaMetadata.subtitleSpeed,
    videoDecoderMode: DecoderMode? = this.mediaMetadata.videoDecoderMode,
    audioDecoderMode: DecoderMode? = this.mediaMetadata.audioDecoderMode,
    ffmpegExtraction: Boolean = this.mediaMetadata.ffmpegExtraction,
): MediaItem = buildUpon().setMediaMetadata(
    mediaMetadata.buildUpon()
        .setDurationMs(durationMs)
        .setExtras(
            (mediaMetadata.extras?.let(block = ::Bundle) ?: Bundle()).setExtras(
                positionMs = positionMs,
                videoScale = videoZoom,
                audioTrackIndex = audioTrackIndex,
                subtitleTrackIndex = subtitleTrackIndex,
                subtitleDelayMilliseconds = subtitleDelayMilliseconds,
                subtitleSpeed = subtitleSpeed,
                videoDecoderMode = videoDecoderMode,
                audioDecoderMode = audioDecoderMode,
                ffmpegExtraction = ffmpegExtraction,
            ),
        ).build(),
).build()

val MediaMetadata.ffmpegExtraction: Boolean
    get() = videoDecoderMode == DecoderMode.HW_PLUS ||
        extras?.getBoolean(MEDIA_METADATA_FFMPEG_EXTRACTION_KEY) == true
