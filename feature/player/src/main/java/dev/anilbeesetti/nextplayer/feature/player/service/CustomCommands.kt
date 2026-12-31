package dev.anilbeesetti.nextplayer.feature.player.service

import android.net.Uri
import android.os.Bundle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderRecoveryState
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderRecoveryStatus
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderServiceState
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderTrackType
import dev.anilbeesetti.nextplayer.feature.player.model.ResumePrompt
import dev.anilbeesetti.nextplayer.feature.player.model.VideoDynamicRange
import kotlinx.coroutines.guava.await

enum class CustomCommands(val customAction: String) {
    CONNECT_DIRECT_CAST(customAction = "CONNECT_DIRECT_CAST"),
    CANCEL_CAST(customAction = "CANCEL_CAST"),
    RETRY_CAST(customAction = "RETRY_CAST"),
    PLAY_ON_PHONE(customAction = "PLAY_ON_PHONE"),
    ADD_SUBTITLE_TRACK(customAction = "ADD_SUBTITLE_TRACK"),
    ADD_AUDIO_TRACK(customAction = "ADD_AUDIO_TRACK"),
    SET_SKIP_SILENCE_ENABLED(customAction = "SET_SKIP_SILENCE_ENABLED"),
    GET_SKIP_SILENCE_ENABLED(customAction = "GET_SKIP_SILENCE_ENABLED"),
    SET_IS_SCRUBBING_MODE_ENABLED(customAction = "SET_IS_SCRUBBING_MODE_ENABLED"),
    GET_SUBTITLE_DELAY(customAction = "GET_SUBTITLE_DELAY"),
    SET_SUBTITLE_DELAY(customAction = "SET_SUBTITLE_DELAY"),
    GET_SUBTITLE_SPEED(customAction = "GET_SUBTITLE_SPEED"),
    SET_SUBTITLE_SPEED(customAction = "SET_SUBTITLE_SPEED"),
    DISMISS_PLAYBACK(customAction = "DISMISS_PLAYBACK"),
    UNDO_DISMISSAL(customAction = "UNDO_DISMISSAL"),
    SET_AUDIO_OUTPUT(customAction = "SET_AUDIO_OUTPUT"),
    STOP_PLAYER_SESSION(customAction = "STOP_PLAYER_SESSION"),
    START_BACKGROUND_PLAYBACK(customAction = "START_BACKGROUND_PLAYBACK"),
    IS_LOUDNESS_GAIN_SUPPORTED(customAction = "IS_LOUDNESS_GAIN_SUPPORTED"),
    SET_LOUDNESS_GAIN(customAction = "SET_LOUDNESS_GAIN"),
    GET_LOUDNESS_GAIN(customAction = "GET_LOUDNESS_GAIN"),
    SET_VIDEO_DECODER_MODE(customAction = "SET_VIDEO_DECODER_MODE"),
    SET_HDR_ENABLED(customAction = "SET_HDR_ENABLED"),
    SET_PLAYBACK_DISPLAY(customAction = "SET_PLAYBACK_DISPLAY"),
    SET_DOLBY_VISION_CONVERSION(customAction = "SET_DOLBY_VISION_CONVERSION"),
    SET_AUDIO_DECODER_MODE(customAction = "SET_AUDIO_DECODER_MODE"),
    GET_PLAYBACK_STATS(customAction = "GET_PLAYBACK_STATS"),
    TRY_DECODER_FALLBACK(customAction = "TRY_DECODER_FALLBACK"),
    RESOLVE_RESUME_PROMPT(customAction = "RESOLVE_RESUME_PROMPT"),
    SET_QUEUE_SHUFFLE_ENABLED(customAction = "SET_QUEUE_SHUFFLE_ENABLED"),
    EDIT_SHUFFLED_QUEUE(customAction = "EDIT_SHUFFLED_QUEUE"),
    GET_VIDEO_ZOOM(customAction = "GET_VIDEO_ZOOM"),
    SET_VIDEO_ZOOM(customAction = "SET_VIDEO_ZOOM"),
    SET_SLEEP_TIMER(customAction = "SET_SLEEP_TIMER"),
    ;

    val sessionCommand = SessionCommand(
        customAction,
        Bundle.EMPTY,
    )

    companion object {
        internal const val REPLACE_CAST_QUEUE_KEY = "replace_cast_queue"
        fun fromSessionCommand(sessionCommand: SessionCommand): CustomCommands? =
            entries.find { it.customAction == sessionCommand.customAction }

        fun asSessionCommands(): List<SessionCommand> = entries.map { it.sessionCommand }

        internal const val RESUME_PROMPT_ID_KEY = "resume_prompt_id"
        internal const val RESUME_PROMPT_EXPIRY_KEY = "resume_prompt_expiry"
        internal const val RESUME_START_OVER_KEY = "resume_start_over"
        internal const val QUEUE_SHUFFLE_ENABLED_KEY = "queue_shuffle_enabled"
        internal const val SLEEP_TIMER_MINUTES_KEY = "sleep_timer_minutes"
        internal const val VIDEO_ZOOM_MEDIA_ID_KEY = "video_zoom_media_id"

        const val CAST_PLATFORM_TOKEN_KEY = "cast_platform_token"
        const val SESSION_RELEASE_BLOCKED_KEY = "session_release_blocked"
        const val DISMISSAL_DEADLINE_KEY = "dismissal_deadline"
        const val AUDIO_OUTPUT_KEY = "audio_output"
        const val SYSTEM_AUDIO_OUTPUT = -1
        const val BACKGROUND_MEDIA_ITEMS_KEY = "background_media_items"
        const val BACKGROUND_START_INDEX_KEY = "background_start_index"
        const val BACKGROUND_START_POSITION_KEY = "background_start_position_ms"
        const val PLAYBACK_SPEED_KEY = "playback_speed"
        const val BACKGROUND_MEDIA_URI_KEY = "background_media_uri"
        const val BACKGROUND_POSITION_KEY = "background_position"
        const val BACKGROUND_DURATION_KEY = "background_duration"
        const val AUDIO_TRACK_URI_KEY = "audio_track_uri"
        const val SUBTITLE_MEDIA_ID_KEY = "subtitle_media_id"
        const val SUBTITLE_TRACK_URI_KEY = "subtitle_track_uri"
        const val SKIP_SILENCE_ENABLED_KEY = "skip_silence_enabled"
        const val IS_SCRUBBING_MODE_ENABLED_KEY = "is_scrubbing_mode_enabled"
        const val VIDEO_ZOOM_KEY = "video_zoom"
        const val SAVE_SUBTITLE_SPEED_KEY = "save_subtitle_speed"
        const val SAVE_SUBTITLE_DELAY_KEY = "save_subtitle_delay"
        internal const val MEDIA_ITEM_INDEX_KEY = "media_item_index"
        const val SUBTITLE_TIMING_ITEM_ID_KEY = "subtitle_timing_item_id"
        const val SUBTITLE_DELAY_KEY = "subtitle_delay"
        const val SUBTITLE_SPEED_KEY = "subtitle_speed"
        const val LOUDNESS_GAIN_KEY = "loudness_gain"
        const val IS_LOUDNESS_GAIN_SUPPORTED_KEY = "is_loudness_gain_supported"
        internal const val PLAYBACK_DISPLAY_ID_KEY = "playback_display_id"
        internal const val DOLBY_VISION_CONVERSION_KEY = "dolby_vision_conversion"
        internal const val HDR_ENABLED_KEY = "hdr_enabled"
        internal const val HDR_SWITCH_IN_PROGRESS_KEY = "hdr_switch_in_progress"
        internal const val CAN_TOGGLE_HDR_KEY = "can_toggle_hdr"
        internal const val OUTPUT_DYNAMIC_RANGE_KEY = "output_dynamic_range"
        internal const val VIDEO_DYNAMIC_RANGE_KEY = "video_dynamic_range"
        const val VIDEO_DECODER_MODE_KEY = "video_decoder_mode"
        const val AUDIO_DECODER_MODE_KEY = "audio_decoder_mode"
        const val DECODER_RECOVERY_STATUS_KEY = "decoder_recovery_status"
        const val DECODER_RECOVERY_TRACK_TYPE_KEY = "decoder_recovery_track_type"
        const val UNSUPPORTED_DECODER_MODE_KEY = "unsupported_decoder_mode"
    }
}

internal suspend fun MediaController.getVideoZoom(mediaId: String): Float? {
    val result = sendCustomCommand(
        CustomCommands.GET_VIDEO_ZOOM.sessionCommand,
        Bundle().apply {
            putString(
                CustomCommands.VIDEO_ZOOM_MEDIA_ID_KEY,
                mediaId,
            )
        },
    ).await()
    return result.extras.getFloat(CustomCommands.VIDEO_ZOOM_KEY)
        .takeIf { result.resultCode == SessionResult.RESULT_SUCCESS }
}

internal fun MediaController.setVideoZoom(mediaId: String, zoom: Float) {
    sendCustomCommand(
        CustomCommands.SET_VIDEO_ZOOM.sessionCommand,
        Bundle().apply {
            putString(
                CustomCommands.VIDEO_ZOOM_MEDIA_ID_KEY,
                mediaId,
            )
            putFloat(
                CustomCommands.VIDEO_ZOOM_KEY,
                zoom,
            )
        },
    )
}

suspend fun MediaController.addAudioTrack(uri: Uri): Boolean {
    val args = Bundle().apply {
        putString(
            CustomCommands.AUDIO_TRACK_URI_KEY,
            uri.toString(),
        )
    }
    return sendCustomCommand(
        CustomCommands.ADD_AUDIO_TRACK.sessionCommand,
        args,
    ).await().resultCode == SessionResult.RESULT_SUCCESS
}

suspend fun MediaController.addSubtitleTrack(uri: Uri): Boolean {
    val args = Bundle().apply {
        putString(
            CustomCommands.SUBTITLE_TRACK_URI_KEY,
            uri.toString(),
        )
    }
    args.putString(
        CustomCommands.SUBTITLE_MEDIA_ID_KEY,
        currentMediaItem?.mediaId,
    )
    return sendCustomCommand(
        CustomCommands.ADD_SUBTITLE_TRACK.sessionCommand,
        args,
    ).await().resultCode == SessionResult.RESULT_SUCCESS
}

suspend fun MediaController.setSkipSilenceEnabled(enabled: Boolean) {
    val args = Bundle().apply {
        putBoolean(
            CustomCommands.SKIP_SILENCE_ENABLED_KEY,
            enabled,
        )
    }
    sendCustomCommand(
        CustomCommands.SET_SKIP_SILENCE_ENABLED.sessionCommand,
        args,
    ).await()
}

fun MediaController.setMediaControllerIsScrubbingModeEnabled(enabled: Boolean) {
    val args = Bundle().apply {
        putBoolean(
            CustomCommands.IS_SCRUBBING_MODE_ENABLED_KEY,
            enabled,
        )
    }
    sendCustomCommand(
        CustomCommands.SET_IS_SCRUBBING_MODE_ENABLED.sessionCommand,
        args,
    )
}

suspend fun MediaController.getSkipSilenceEnabled(): Boolean {
    val result = sendCustomCommand(
        CustomCommands.GET_SKIP_SILENCE_ENABLED.sessionCommand,
        Bundle.EMPTY,
    )
    return result.await().extras.getBoolean(
        CustomCommands.SKIP_SILENCE_ENABLED_KEY,
        false,
    )
}

fun MediaController.setSubtitleDelayMilliseconds(
    delayMillis: Long,
    save: Boolean = true,
    mediaId: String? = currentMediaItem?.mediaId,
) {
    val args = Bundle().apply {
        putLong(
            CustomCommands.SUBTITLE_DELAY_KEY,
            delayMillis,
        )
        putBoolean(
            CustomCommands.SAVE_SUBTITLE_DELAY_KEY,
            save,
        )
        putString(
            CustomCommands.SUBTITLE_TIMING_ITEM_ID_KEY,
            mediaId,
        )
    }
    sendCustomCommand(
        CustomCommands.SET_SUBTITLE_DELAY.sessionCommand,
        args,
    )
}

internal suspend fun MediaController.getSubtitleTiming(): Pair<Long, Float>? {
    val result = sendCustomCommand(
        CustomCommands.GET_SUBTITLE_DELAY.sessionCommand,
        currentItemArgs(),
    ).await()
    if (result.resultCode != SessionResult.RESULT_SUCCESS) return null
    return result.extras.getLong(CustomCommands.SUBTITLE_DELAY_KEY) to
        result.extras.getFloat(
            CustomCommands.SUBTITLE_SPEED_KEY,
            1f,
        )
}

internal suspend fun MediaController.getVideoZoom(): Float? {
    val result = sendCustomCommand(
        CustomCommands.GET_VIDEO_ZOOM.sessionCommand,
        currentItemArgs(),
    ).await()
    return result.extras.getFloat(
        CustomCommands.VIDEO_ZOOM_KEY,
        1f,
    )
        .takeIf { result.resultCode == SessionResult.RESULT_SUCCESS }
}

private fun MediaController.currentItemArgs() = Bundle().apply {
    putString(
        CustomCommands.SUBTITLE_TIMING_ITEM_ID_KEY,
        currentMediaItem?.mediaId,
    )
    putInt(
        CustomCommands.MEDIA_ITEM_INDEX_KEY,
        currentMediaItemIndex,
    )
}

internal fun MediaController.setVideoZoom(zoom: Float) {
    val args = currentItemArgs().apply {
        putFloat(
            CustomCommands.VIDEO_ZOOM_KEY,
            zoom,
        )
    }
    sendCustomCommand(
        CustomCommands.SET_VIDEO_ZOOM.sessionCommand,
        args,
    )
}

suspend fun MediaController.getSubtitleDelayMilliseconds(): Long {
    val result = sendCustomCommand(
        CustomCommands.GET_SUBTITLE_DELAY.sessionCommand,
        Bundle.EMPTY,
    )
    return result.await().extras.getLong(
        CustomCommands.SUBTITLE_DELAY_KEY,
        0L,
    )
}

fun MediaController.setSubtitleSpeed(
    speed: Float,
    save: Boolean = true,
    mediaId: String? = currentMediaItem?.mediaId,
) {
    val args = Bundle().apply {
        putFloat(
            CustomCommands.SUBTITLE_SPEED_KEY,
            speed,
        )
        putBoolean(
            CustomCommands.SAVE_SUBTITLE_SPEED_KEY,
            save,
        )
        putString(
            CustomCommands.SUBTITLE_TIMING_ITEM_ID_KEY,
            mediaId,
        )
    }
    sendCustomCommand(
        CustomCommands.SET_SUBTITLE_SPEED.sessionCommand,
        args,
    )
}

suspend fun MediaController.getSubtitleSpeed(): Float {
    val result = sendCustomCommand(
        CustomCommands.GET_SUBTITLE_SPEED.sessionCommand,
        Bundle.EMPTY,
    )
    return result.await().extras.getFloat(
        CustomCommands.SUBTITLE_SPEED_KEY,
        1f,
    )
}

fun MediaController.stopPlayerSession() {
    sendCustomCommand(
        CustomCommands.STOP_PLAYER_SESSION.sessionCommand,
        Bundle.EMPTY,
    )
}

fun MediaController.setLoudnessGain(gain: Int) {
    val args = Bundle().apply {
        putInt(
            CustomCommands.LOUDNESS_GAIN_KEY,
            gain,
        )
    }
    sendCustomCommand(
        CustomCommands.SET_LOUDNESS_GAIN.sessionCommand,
        args,
    )
}

suspend fun MediaController.getLoudnessGain(): Int {
    val result = sendCustomCommand(
        CustomCommands.GET_LOUDNESS_GAIN.sessionCommand,
        Bundle.EMPTY,
    )
    return result.await().extras.getInt(
        CustomCommands.LOUDNESS_GAIN_KEY,
        0,
    )
}

suspend fun MediaController.getIsLoudnessGainSupported(): Boolean {
    val result = sendCustomCommand(
        CustomCommands.IS_LOUDNESS_GAIN_SUPPORTED.sessionCommand,
        Bundle.EMPTY,
    )
    return result.await().extras.getBoolean(
        CustomCommands.IS_LOUDNESS_GAIN_SUPPORTED_KEY,
        false,
    )
}

suspend fun MediaController.setVideoDecoderMode(mode: DecoderMode): Boolean {
    val args = Bundle().apply {
        putString(
            CustomCommands.VIDEO_DECODER_MODE_KEY,
            mode.name,
        )
    }
    val result = sendCustomCommand(
        CustomCommands.SET_VIDEO_DECODER_MODE.sessionCommand,
        args,
    ).await()
    return result.resultCode == SessionResult.RESULT_SUCCESS
}

suspend fun MediaController.setAudioDecoderMode(mode: DecoderMode): Boolean {
    val args = Bundle().apply {
        putString(
            CustomCommands.AUDIO_DECODER_MODE_KEY,
            mode.name,
        )
    }
    val result = sendCustomCommand(
        CustomCommands.SET_AUDIO_DECODER_MODE.sessionCommand,
        args,
    ).await()
    return result.resultCode == SessionResult.RESULT_SUCCESS
}

internal fun MediaController.setHdrEnabled(enabled: Boolean) {
    sendCustomCommand(
        CustomCommands.SET_HDR_ENABLED.sessionCommand,
        Bundle().apply {
            putBoolean(
                CustomCommands.HDR_ENABLED_KEY,
                enabled,
            )
        },
    )
}

internal fun MediaController.setPlaybackDisplay(id: Int) {
    sendCustomCommand(
        CustomCommands.SET_PLAYBACK_DISPLAY.sessionCommand,
        Bundle().apply {
            putInt(
                CustomCommands.PLAYBACK_DISPLAY_ID_KEY,
                id,
            )
        },
    )
}

internal fun MediaController.setDolbyVisionConversion(enabled: Boolean) {
    sendCustomCommand(
        CustomCommands.SET_DOLBY_VISION_CONVERSION.sessionCommand,
        Bundle().apply {
            putBoolean(
                CustomCommands.DOLBY_VISION_CONVERSION_KEY,
                enabled,
            )
        },
    )
}

internal fun Bundle.decoderServiceState(): DecoderServiceState {
    val videoMode = decoderMode(CustomCommands.VIDEO_DECODER_MODE_KEY)
    val audioMode = decoderMode(CustomCommands.AUDIO_DECODER_MODE_KEY)
    val status = getString(CustomCommands.DECODER_RECOVERY_STATUS_KEY)
        ?.let { value -> DecoderRecoveryStatus.entries.find { it.name == value } }
        ?: DecoderRecoveryStatus.NONE
    val trackType = getString(CustomCommands.DECODER_RECOVERY_TRACK_TYPE_KEY)
        ?.let { value -> DecoderTrackType.entries.find { it.name == value } }
    return DecoderServiceState(
        videoMode = videoMode,
        dolbyVisionConversion = if (containsKey(CustomCommands.DOLBY_VISION_CONVERSION_KEY)) {
            getBoolean(CustomCommands.DOLBY_VISION_CONVERSION_KEY)
        } else {
            null
        },
        canToggleHdr = getBoolean(CustomCommands.CAN_TOGGLE_HDR_KEY),
        outputDynamicRange = getString(CustomCommands.OUTPUT_DYNAMIC_RANGE_KEY)
            ?.let { value -> VideoDynamicRange.entries.find { it.name == value } },
        hdrEnabled = getBoolean(
            CustomCommands.HDR_ENABLED_KEY,
            true,
        ),
        hdrSwitchInProgress = getBoolean(CustomCommands.HDR_SWITCH_IN_PROGRESS_KEY),
        videoDynamicRange = getString(CustomCommands.VIDEO_DYNAMIC_RANGE_KEY)
            ?.let { value -> VideoDynamicRange.entries.find { it.name == value } },
        audioMode = audioMode,
        recoveryState = DecoderRecoveryState(
            status = status,
            trackType = trackType,
            unsupportedMode = decoderMode(CustomCommands.UNSUPPORTED_DECODER_MODE_KEY),
        ),
    )
}

suspend fun MediaController.tryDecoderFallback(): Boolean {
    val result = sendCustomCommand(
        CustomCommands.TRY_DECODER_FALLBACK.sessionCommand,
        Bundle.EMPTY,
    ).await()
    return result.resultCode == SessionResult.RESULT_SUCCESS
}

internal fun Bundle.decoderMode(key: String): DecoderMode? {
    val value = getString(key) ?: return null
    return if (value ==
        "SOFTWARE"
    ) {
        DecoderMode.HARDWARE
    } else {
        DecoderMode.entries.find { it.name == value }
    }
}

internal fun MediaController.resolveResumePrompt(id: Long, startOver: Boolean) {
    sendCustomCommand(
        CustomCommands.RESOLVE_RESUME_PROMPT.sessionCommand,
        Bundle().apply {
            putLong(
                CustomCommands.RESUME_PROMPT_ID_KEY,
                id,
            )
            putBoolean(
                CustomCommands.RESUME_START_OVER_KEY,
                startOver,
            )
        },
    )
}

internal fun Bundle.resumePromptId(): Long? =
    getLong(CustomCommands.RESUME_PROMPT_ID_KEY).takeIf { it > 0L }

internal fun Bundle.resumePrompt(): ResumePrompt? {
    val id = resumePromptId() ?: return null
    val expiry = getLong(CustomCommands.RESUME_PROMPT_EXPIRY_KEY)
    return ResumePrompt(
        id = id,
        expiresAtMs = expiry,
    )
}
internal fun MediaController.playbackCommand(command: CustomCommands) = sendCustomCommand(
    command.sessionCommand,
    Bundle.EMPTY,
)

internal fun MediaController.setAudioOutput(deviceId: Int) = sendCustomCommand(
    CustomCommands.SET_AUDIO_OUTPUT.sessionCommand,
    Bundle().apply {
        putInt(
            CustomCommands.AUDIO_OUTPUT_KEY,
            deviceId,
        )
    },
)
