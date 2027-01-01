package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class PlayerPreferences(
    val resume: Resume = Resume.YES,
    val rememberPlayerBrightness: Boolean = false,
    val playerBrightness: Float = 0.5f,
    val minDurationForFastSeek: Long = 120000L,
    val rememberSelections: Boolean = true,
    val playerScreenOrientation: ScreenOrientation = ScreenOrientation.VIDEO_ORIENTATION,
    val playerVideoZoom: VideoContentScale = VideoContentScale.BEST_FIT,
    val defaultPlaybackSpeed: Float = DEFAULT_PLAYBACK_SPEED,
    val autoplay: Boolean = true,
    val enableFastSeeking: Boolean = true,
    val enableTunneledPlayback: Boolean = false,
    val autoPip: Boolean = true,
    val autoBackgroundPlay: Boolean = false,
    val loopMode: LoopMode = LoopMode.OFF,

    // Controls (Gestures)
    @Deprecated(
        message =
            "Use individual enableVolumeSwipeGesture and enableBrightnessSwipeGesture instead",
    )
    val useSwipeControls: Boolean = true,
    val enableVolumeSwipeGesture: Boolean = true,
    val enableBrightnessSwipeGesture: Boolean = true,
    val useSeekControls: Boolean = true,
    val useZoomControls: Boolean = true,
    val enablePanGesture: Boolean = false,
    val doubleTapGesture: DoubleTapGesture = DoubleTapGesture.BOTH,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault
    val useLongPressControls: Boolean = true,
    val longPressControlsSpeed: Float = DEFAULT_LONG_PRESS_SPEED,
    val seekIncrement: Int = DEFAULT_SEEK_INCREMENT,
    val seekSensitivity: Float = DEFAULT_SEEK_SENSITIVITY,
    val volumeGestureSensitivity: Float = DEFAULT_VOLUME_GESTURE_SENSITIVITY,
    val brightnessGestureSensitivity: Float = DEFAULT_BRIGHTNESS_GESTURE_SENSITIVITY,

    // Player Interface
    val controllerAutoHideTimeout: Int = DEFAULT_CONTROLLER_AUTO_HIDE_TIMEOUT,
    val controlButtonsPosition: ControlButtonsPosition = ControlButtonsPosition.LEFT,
    val hidePlayerButtonsBackground: Boolean = false,
    val useMaterialYouControls: Boolean = false,
    @EncodeDefault
    val activePlayerLayoutId: String = PlayerLayoutPresets.YouTube,
    val activePlayerLayoutIds: Map<BottomControlsOrientation, String> = emptyMap(),
    val savedPlayerLayouts: List<SavedPlayerLayout> = emptyList(),
    val builtInLayoutOptions: Map<String, PlayerLayoutOptions> = emptyMap(),
    val seekbarLayout: SeekbarLayout? = null,
    val showSystemBarsWithControls: Boolean = true,
    val avoidControlsDisplayCutout: Boolean = true,
    val avoidOverlayDisplayCutout: Boolean = false,
    val showRemainingTime: Boolean = false,
    val showRemainingTimeAtEnd: Boolean = false,

    // Debug-only presentation overrides; release builds always use video artwork.
    val controlsArtworkStyle: ArtworkStyle = ArtworkStyle.AUDIO,
    val queueArtworkStyle: ArtworkStyle = ArtworkStyle.VIDEO,

    // Audio Preferences
    val preferredAudioLanguage: String = "",
    val pauseOnHeadsetDisconnect: Boolean = true,
    val requireAudioFocus: Boolean = true,
    val showSystemVolumePanel: Boolean = true,
    val enableVolumeBoost: Boolean = false,

    // Subtitle Preferences
    val useSystemCaptionStyle: Boolean = false,
    val preferredSubtitleLanguage: String = "",
    val subtitleTextEncoding: String = "",
    val subtitleTextSize: Int = DEFAULT_SUBTITLE_TEXT_SIZE,
    val subtitleBackground: Boolean = false,
    val subtitleFont: Font = Font.DEFAULT,
    val subtitleTextBold: Boolean = true,
    val applyEmbeddedStyles: Boolean = true,
    // Vertical distance from the default subtitle spot, as a fraction of the player height.
    val subtitleOffsetY: Float = 0f,

    val localVideoDecoder: VideoDecoderPreference = VideoDecoderPreference.HARDWARE,
    val networkVideoDecoder: VideoDecoderPreference = VideoDecoderPreference.HARDWARE,
) {
    val playerLayouts: List<SavedPlayerLayout>
        get() = PlayerLayoutPresets.builtIns.map { preset ->
            val options = builtInLayoutOptions[preset.id]
            if (options == null) {
                preset
            } else {
                preset.copy(controls = preset.controls.copy(options = options))
            }
        } + savedPlayerLayouts.filter {
            PlayerLayoutPresets.find(it.id) == null && it.id.isNotBlank() && it.name.isNotBlank()
        }.distinctBy { it.id }

    val activePlayerLayout: SavedPlayerLayout
        get() = playerLayouts.let { layouts ->
            layouts.firstOrNull { it.id == activePlayerLayoutId } ?: layouts.first()
        }

    val effectiveSeekbarLayout: SeekbarLayout
        get() = seekbarLayout ?: activePlayerLayout.controls.seekbarLayout

    companion object {
        const val DEFAULT_PLAYBACK_SPEED = 1.0f
        const val DEFAULT_LONG_PRESS_SPEED = 2.0f
        const val DEFAULT_SEEK_INCREMENT = 10
        const val DEFAULT_SEEK_SENSITIVITY = 0.50f
        const val DEFAULT_VOLUME_GESTURE_SENSITIVITY = 0.50f
        const val DEFAULT_BRIGHTNESS_GESTURE_SENSITIVITY = 0.50f
        const val DEFAULT_SUBTITLE_TEXT_SIZE = 20
        const val DEFAULT_CONTROLLER_AUTO_HIDE_TIMEOUT = 4
    }
}
