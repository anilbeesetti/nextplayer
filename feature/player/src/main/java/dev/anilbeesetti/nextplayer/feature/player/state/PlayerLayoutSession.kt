package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutOptions
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutPresets
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SavedPlayerLayout
import dev.anilbeesetti.nextplayer.core.model.defaultLayoutOptions
import java.util.UUID

internal class PlayerLayoutSession(preferences: PlayerPreferences) {
    private val originals = preferences.playerLayouts
    private val defaultOptions = preferences.defaultLayoutOptions
    val activeId = preferences.activePlayerLayout.id
    private val layouts = mutableStateListOf<SavedPlayerLayout>().apply { addAll(originals) }
    val pages: List<SavedPlayerLayout> get() = layouts.toList()
    var editing by mutableStateOf<SavedPlayerLayout?>(null)
        private set
    private var savedId: String? = null

    fun effectiveLayout(
        layout: SavedPlayerLayout,
        preferences: PlayerPreferences,
    ): SavedPlayerLayout =
        if (layout.id == activeId && layout == originals.firstOrNull { it.id == activeId }) {
            layout.copy(
                controls = layout.controls.copy(seekbarLayout = preferences.effectiveSeekbarLayout),
            )
        } else {
            layout
        }

    fun edit(layout: SavedPlayerLayout) {
        editing = layout.copy(
            controls = layout.controls.copy(options = layout.controls.options ?: defaultOptions),
        )
    }

    fun create(name: String, source: SavedPlayerLayout?) {
        if (name.isBlank()) return
        edit(
            SavedPlayerLayout(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                controls = source?.controls ?: PlayerLayoutPresets.emptyControls,
                basePresetId = source?.id,
            ),
        )
    }

    fun closeEditor() {
        editing = null
    }

    fun save(edit: BottomControlsEdit): SavedPlayerLayout? {
        val original = editing ?: return null
        val layout = original.copy(controls = edit.applyTo(original.controls))
        store(layout)
        savedId = layout.id
        closeEditor()
        return layout
    }

    fun saveOptions(layout: SavedPlayerLayout, options: PlayerLayoutOptions): SavedPlayerLayout? {
        if (PlayerLayoutPresets.find(layout.id) != null ||
            options == (layout.controls.options ?: defaultOptions)
        ) {
            return null
        }
        val updated = layout.copy(controls = layout.controls.copy(options = options))
        store(updated)
        return updated
    }

    private fun store(layout: SavedPlayerLayout) {
        val index = layouts.indexOfFirst { it.id == layout.id }
        if (index < 0) layouts.add(layout) else layouts[index] = layout
    }

    fun takeSavedPage(): Int? = savedId?.let { id ->
        savedId = null
        layouts.indexOfFirst { it.id == id }.takeIf { it >= 0 }
    }

    fun canSaveUneditedLayout(): Boolean = editing?.id?.let { id ->
        layouts.none { it.id == id }
    } == true
}
