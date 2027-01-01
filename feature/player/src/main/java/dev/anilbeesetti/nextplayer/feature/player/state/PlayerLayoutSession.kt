package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutOptions
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutPresets
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SavedPlayerLayout
import dev.anilbeesetti.nextplayer.core.model.defaultLayoutOptions
import dev.anilbeesetti.nextplayer.core.model.resolvePlayerLayout
import java.util.UUID
import kotlinx.serialization.json.Json

internal class PlayerLayoutSession(
    preferences: PlayerPreferences,
    private val layoutOrientation: BottomControlsOrientation? = null,
) {
    private val originals = preferences.playerLayouts
    private val defaultOptions = preferences.defaultLayoutOptions
    var activeId by mutableStateOf(preferences.resolvePlayerLayout(layoutOrientation).id)
        private set
    private val layouts = mutableStateListOf<SavedPlayerLayout>().apply { addAll(originals) }
    val pages: List<SavedPlayerLayout> get() = layouts.toList()
    var editing by mutableStateOf<SavedPlayerLayout?>(null)
        private set
    private var requestedPageId: String? = null

    companion object {
        fun saver(
            preferences: PlayerPreferences,
            layoutOrientation: BottomControlsOrientation? = null,
        ): Saver<PlayerLayoutSession, String> = Saver(
            save = { session -> session.editing?.let { Json.encodeToString(it) } },
            restore = { saved ->
                PlayerLayoutSession(
                    preferences,
                    layoutOrientation,
                ).apply { edit(Json.decodeFromString(saved)) }
            },
        )
    }

    fun effectiveLayout(
        layout: SavedPlayerLayout,
        preferences: PlayerPreferences,
    ): SavedPlayerLayout {
        if (layout != originals.firstOrNull { it.id == layout.id }) {
            return layout
        }
        if (layout.id == activeId) {
            val activeLayout = preferences.resolvePlayerLayout(layoutOrientation)
            if (activeLayout.id == layout.id) return activeLayout
        }
        return preferences.playerLayouts.firstOrNull { it.id == layout.id } ?: layout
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

    fun nextCopyName(format: (Int) -> String): String = generateSequence(1) { it + 1 }
        .map(format)
        .first { name ->
            layouts.none {
                it.name.equals(
                    name,
                    ignoreCase = true,
                )
            }
        }

    fun editedLayout(edit: BottomControlsEdit, copyName: String? = null): SavedPlayerLayout? {
        val original = editing ?: return null
        val controls = edit.applyTo(original.controls)
        return if (PlayerLayoutPresets.find(original.id) != null) {
            val name = copyName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            original.copy(
                id = UUID.randomUUID().toString(),
                name = name,
                controls = controls,
                basePresetId = original.id,
            )
        } else {
            original.copy(controls = controls)
        }
    }

    fun save(
        edit: BottomControlsEdit,
        copyName: String? = null,
        activate: Boolean = false,
    ): SavedPlayerLayout? {
        val layout = editedLayout(
            edit,
            copyName,
        ) ?: return null
        store(layout)
        finishEditing(
            layout,
            activate,
        )
        return layout
    }

    fun selectEditingLayout(): SavedPlayerLayout? {
        val layout = layouts.firstOrNull { it.id == editing?.id } ?: return null
        finishEditing(
            layout,
            activate = true,
        )
        return layout
    }

    private fun finishEditing(layout: SavedPlayerLayout, activate: Boolean) {
        if (activate) activeId = layout.id
        requestedPageId = layout.id
        closeEditor()
    }

    fun saveOptions(layout: SavedPlayerLayout, options: PlayerLayoutOptions): SavedPlayerLayout? {
        if (options == (layout.controls.options ?: defaultOptions)) return null
        val updated = layout.copy(controls = layout.controls.copy(options = options))
        store(updated)
        return updated
    }

    fun canDelete(id: String): Boolean =
        PlayerLayoutPresets.find(id) == null && layouts.any { it.id == id }

    fun delete(id: String): Boolean {
        if (!canDelete(id)) return false
        val index = layouts.indexOfFirst { it.id == id }
        layouts.removeAt(index)
        requestedPageId = if (id == activeId) {
            activeId = PlayerLayoutPresets.YouTube
            activeId
        } else {
            layouts[index.coerceAtMost(layouts.lastIndex)].id
        }
        if (editing?.id == id) closeEditor()
        return true
    }

    private fun store(layout: SavedPlayerLayout) {
        val index = layouts.indexOfFirst { it.id == layout.id }
        if (index < 0) layouts.add(layout) else layouts[index] = layout
    }

    fun takeRequestedPage(): Int? = requestedPageId?.let { id ->
        requestedPageId = null
        layouts.indexOfFirst { it.id == id }.takeIf { it >= 0 }
    }

    fun canSaveUneditedLayout(): Boolean = editing?.id?.let { id ->
        layouts.none { it.id == id }
    } == true
}
