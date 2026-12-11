package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

enum class BottomControlsOrientation {
    PORTRAIT,
    LANDSCAPE,
}

enum class BottomControlsArea(val slotCount: Int) {
    TITLE(4),
    SHORTCUTS(6),
    BEFORE_PLAYBACK(2),
    AFTER_PLAYBACK(2),
}

data class BottomControlSlot(val area: BottomControlsArea, val index: Int)

fun BottomControlsOrientation.canEdit(slot: BottomControlSlot): Boolean =
    slot.index in 0 until slot.area.slotCount && when (this) {
        BottomControlsOrientation.PORTRAIT ->
            slot.area != BottomControlsArea.TITLE || slot.index < 3

        BottomControlsOrientation.LANDSCAPE -> when (slot.area) {
            BottomControlsArea.SHORTCUTS -> false
            BottomControlsArea.BEFORE_PLAYBACK -> slot.index > 0
            else -> true
        }
    }

@Serializable
enum class BottomControlAction {
    DECODER,
    AUDIO,
    SUBTITLE,
    CHAPTERS,
    SPEED,
    ROTATION,
    BACKGROUND_PLAY,
    REPEAT,
    SHUFFLE,
    LOCK,
    PIP,
    ZOOM,
    QUEUE,
}

@Serializable
data class BottomControlsLayout(
    val title: List<BottomControlAction?> = listOf(
        BottomControlAction.DECODER,
        BottomControlAction.AUDIO,
        BottomControlAction.SUBTITLE,
    ),
    val shortcuts: List<BottomControlAction?> = listOf(
        BottomControlAction.CHAPTERS,
        BottomControlAction.SPEED,
        BottomControlAction.ROTATION,
        BottomControlAction.BACKGROUND_PLAY,
        BottomControlAction.REPEAT,
        BottomControlAction.SHUFFLE,
    ),
    val beforePlayback: List<BottomControlAction?> = listOf(
        BottomControlAction.LOCK,
        BottomControlAction.PIP,
    ),
    val afterPlayback: List<BottomControlAction?> = listOf(
        BottomControlAction.ZOOM,
        BottomControlAction.QUEUE,
    ),
) {
    fun slots(area: BottomControlsArea): List<BottomControlAction?> {
        val actions = when (area) {
            BottomControlsArea.TITLE -> title
            BottomControlsArea.SHORTCUTS -> shortcuts
            BottomControlsArea.BEFORE_PLAYBACK -> beforePlayback
            BottomControlsArea.AFTER_PLAYBACK -> afterPlayback
        }
        return List(area.slotCount) { actions.getOrNull(it) }
    }

    fun slotOf(action: BottomControlAction): BottomControlSlot? {
        for (area in BottomControlsArea.entries) {
            val index = slots(area).indexOf(action)
            if (index >= 0) {
                return BottomControlSlot(
                    area,
                    index,
                )
            }
        }
        return null
    }

    fun assign(
        slot: BottomControlSlot,
        action: BottomControlAction?,
        canSwap: (BottomControlSlot) -> Boolean = { true },
    ): BottomControlsLayout {
        if (slot.index !in 0 until slot.area.slotCount) return this
        val slotsByArea = BottomControlsArea.entries.associateWith { slots(it).toMutableList() }
        val target = slotsByArea.getValue(slot.area)
        val previous = target[slot.index]
        if (previous == action) return this

        val existing = action?.let(::slotOf)
        if (existing != null) {
            slotsByArea.getValue(existing.area)[existing.index] =
                previous.takeIf { canSwap(existing) }
        }
        target[slot.index] = action
        return BottomControlsLayout(
            title = slotsByArea.getValue(BottomControlsArea.TITLE),
            shortcuts = slotsByArea.getValue(BottomControlsArea.SHORTCUTS),
            beforePlayback = slotsByArea.getValue(BottomControlsArea.BEFORE_PLAYBACK),
            afterPlayback = slotsByArea.getValue(BottomControlsArea.AFTER_PLAYBACK),
        )
    }
}

private val LockSlot = BottomControlSlot(
    BottomControlsArea.BEFORE_PLAYBACK,
    0,
)

fun PlayerPreferences.bottomControls(orientation: BottomControlsOrientation): BottomControlsLayout =
    when (orientation) {
        BottomControlsOrientation.PORTRAIT -> portraitBottomControls

        BottomControlsOrientation.LANDSCAPE -> landscapeBottomControls.assign(
            slot = LockSlot,
            action = BottomControlAction.LOCK,
        )
    }

fun PlayerPreferences.updateBottomControls(
    orientation: BottomControlsOrientation,
    transform: (BottomControlsLayout) -> BottomControlsLayout,
): PlayerPreferences = when (orientation) {
    BottomControlsOrientation.PORTRAIT ->
        copy(portraitBottomControls = transform(portraitBottomControls))

    BottomControlsOrientation.LANDSCAPE ->
        copy(landscapeBottomControls = transform(bottomControls(orientation)))
}

sealed interface BottomControlsEdit {
    fun applyTo(preferences: PlayerPreferences): PlayerPreferences

    data class Assign(
        val orientation: BottomControlsOrientation,
        val slot: BottomControlSlot,
        val action: BottomControlAction?,
    ) : BottomControlsEdit {
        private val isAllowed: Boolean
            get() = orientation.canEdit(slot) &&
                (
                    orientation != BottomControlsOrientation.LANDSCAPE ||
                        action != BottomControlAction.LOCK
                    )

        fun applyTo(layout: BottomControlsLayout): BottomControlsLayout = if (isAllowed) {
            layout.assign(
                slot,
                action,
                orientation::canEdit,
            )
        } else {
            layout
        }

        override fun applyTo(preferences: PlayerPreferences): PlayerPreferences = if (isAllowed) {
            preferences.updateBottomControls(
                orientation,
                ::applyTo,
            )
        } else {
            preferences
        }
    }

    data class Batch(val edits: List<Assign>, val reset: Reset? = null) : BottomControlsEdit {
        override fun applyTo(preferences: PlayerPreferences): PlayerPreferences =
            edits.fold(reset?.applyTo(preferences) ?: preferences) { current, edit ->
                edit.applyTo(current)
            }
    }

    data class Reset(val orientation: BottomControlsOrientation) : BottomControlsEdit {
        override fun applyTo(preferences: PlayerPreferences): PlayerPreferences =
            preferences.updateBottomControls(orientation) { BottomControlsLayout() }
    }
}
