package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

@Serializable
data class PlayerLayoutOptions(
    val useMaterialYouControls: Boolean = false,
    val avoidControlsDisplayCutout: Boolean = true,
    val showSystemBarsWithControls: Boolean = true,
)

@Serializable
data class PlayerLayoutControls(
    val portraitBottomControls: BottomControlsLayout = BottomControlsLayout.Default,
    val landscapeBottomControls: BottomControlsLayout = BottomControlsLayout.Default,
    val seekbarLayout: SeekbarLayout = SeekbarLayout.TIME_ON_SIDES,
    val options: PlayerLayoutOptions? = null,
    val seekbarStyle: SeekbarStyle? = null,
) {
    val effectiveSeekbarLayout: SeekbarLayout get() = seekbarLayout
}

val PlayerPreferences.defaultLayoutOptions: PlayerLayoutOptions
    get() = PlayerLayoutOptions(
        useMaterialYouControls = useMaterialYouControls,
        avoidControlsDisplayCutout = avoidControlsDisplayCutout,
        showSystemBarsWithControls = showSystemBarsWithControls,
    )

fun PlayerPreferences.layoutOptions(layout: PlayerLayoutControls): PlayerLayoutOptions =
    layout.options ?: defaultLayoutOptions

@Serializable
data class SavedPlayerLayout(
    val id: String,
    val name: String,
    val controls: PlayerLayoutControls,
    val basePresetId: String? = null,
)

object PlayerLayoutPresets {
    const val YouTube = "youtube"
    const val Mx = "mx"
    const val Legacy = "legacy-custom"
    const val LegacyCentered = "legacy-centered"

    private val empty = BottomControlsLayout.Default.copy(
        title = emptyList(),
        shortcuts = emptyList(),
        beforePlayback = listOf(BottomControlAction.LOCK),
        afterPlayback = emptyList(),
    )
    val emptyControls = PlayerLayoutControls(
        portraitBottomControls = empty,
        landscapeBottomControls = empty,
    )

    private val centered = empty.copy(
        title = listOf(
            BottomControlAction.DECODER,
            BottomControlAction.QUEUE,
            BottomControlAction.AUDIO,
            BottomControlAction.SUBTITLE,
        ),
        beforePlayback = listOf(
            BottomControlAction.LOCK,
            BottomControlAction.ZOOM,
        ),
        afterPlayback = listOf(
            BottomControlAction.PIP,
            BottomControlAction.BACKGROUND_PLAY,
        ),
        bottomCenter = listOf(
            BottomControlAction.REPEAT,
            BottomControlAction.SHUFFLE,
        ),
        aboveSeekbar = listOf(
            BottomControlAction.SPEED,
            BottomControlAction.ROTATION,
        ),
        playbackControlsPosition = PlaybackControlsPosition.CENTER,
    )

    val builtIns = listOf(
        SavedPlayerLayout(
            id = YouTube,
            name = "YouTube style",
            controls = PlayerLayoutControls(
                centered,
                centered,
                SeekbarLayout.TIME_ABOVE,
            ),
        ),
        SavedPlayerLayout(
            id = Mx,
            name = "MX style",
            controls = PlayerLayoutControls(),
        ),
    )

    fun find(id: String?): SavedPlayerLayout? = builtIns.firstOrNull { it.id == id }
}

fun PlayerPreferences.selectPlayerLayout(id: String): PlayerPreferences {
    if (id == activePlayerLayout.id || playerLayouts.none { it.id == id }) return this
    return copy(
        activePlayerLayoutId = id,
        seekbarLayout = null,
    )
}

fun PlayerPreferences.applyPlayerLayout(layout: SavedPlayerLayout): PlayerPreferences {
    val preferences = if (playerLayouts.none { it.id == layout.id }) {
        savePlayerLayout(layout)
    } else {
        this
    }
    return preferences.selectPlayerLayout(layout.id)
}

fun PlayerPreferences.deletePlayerLayout(id: String): PlayerPreferences {
    if (PlayerLayoutPresets.find(id) != null || savedPlayerLayouts.none { it.id == id }) return this
    val deletingActiveLayout = id == activePlayerLayoutId
    return copy(
        savedPlayerLayouts = savedPlayerLayouts.filterNot { it.id == id },
        activePlayerLayoutId = if (deletingActiveLayout) {
            PlayerLayoutPresets.YouTube
        } else {
            activePlayerLayoutId
        },
        seekbarLayout = seekbarLayout.takeUnless { deletingActiveLayout },
    )
}

fun PlayerPreferences.savePlayerLayout(layout: SavedPlayerLayout): PlayerPreferences {
    if (PlayerLayoutPresets.find(layout.id) != null) {
        val options = layout.controls.options ?: return this
        return copy(builtInLayoutOptions = builtInLayoutOptions + (layout.id to options))
    }
    val name = layout.name.trim()
    if (layout.id.isBlank() || name.isBlank()) {
        return this
    }
    val updated = layout.copy(name = name)
    val layouts = if (savedPlayerLayouts.any { it.id == updated.id }) {
        savedPlayerLayouts.map { if (it.id == updated.id) updated else it }
    } else {
        savedPlayerLayouts + updated
    }
    return copy(
        savedPlayerLayouts = layouts,
        seekbarLayout = seekbarLayout.takeUnless { activePlayerLayout.id == updated.id },
    )
}
