package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

enum class BottomControlsOrientation {
    PORTRAIT,
    LANDSCAPE,
}

@Serializable
enum class BottomControlsArea(val slotCount: Int) {
    TITLE(4),
    SHORTCUTS(6),
    BEFORE_PLAYBACK(2),
    AFTER_PLAYBACK(2),
    BOTTOM_CENTER(4),
}

data class BottomControlSlot(val area: BottomControlsArea, val index: Int)

private val LockSlot = BottomControlSlot(
    BottomControlsArea.BEFORE_PLAYBACK,
    0,
)

private fun BottomControlSlot.isValid(): Boolean =
    index >= 0 && (area == BottomControlsArea.SHORTCUTS || index < area.slotCount)

fun BottomControlsOrientation.canEdit(slot: BottomControlSlot): Boolean =
    slot.isValid() && slot != LockSlot

const val MinimumShortcutSlots = 5
const val MaximumShortcutSlots = 15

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
enum class PlaybackControlsPosition {
    CENTER,
    START,
    END,
    BOTTOM,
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
    val removedFrom: Map<BottomControlAction, BottomControlsArea> = emptyMap(),
    val playbackControlsPosition: PlaybackControlsPosition = PlaybackControlsPosition.BOTTOM,
    val bottomCenter: List<BottomControlAction?> = emptyList(),
    val shortcutSlotCount: Int = MinimumShortcutSlots,
    val alignCenteredUtilitiesToEnd: Boolean = false,
) {
    companion object {
        val Default = BottomControlsLayout(
            title = listOf(
                BottomControlAction.DECODER,
                BottomControlAction.AUDIO,
                BottomControlAction.SUBTITLE,
                BottomControlAction.QUEUE,
            ),
            shortcuts = listOf(
                BottomControlAction.CHAPTERS,
                BottomControlAction.SPEED,
                BottomControlAction.ROTATION,
                BottomControlAction.REPEAT,
                BottomControlAction.SHUFFLE,
            ),
            beforePlayback = listOf(
                BottomControlAction.LOCK,
                BottomControlAction.BACKGROUND_PLAY,
            ),
            afterPlayback = listOf(
                BottomControlAction.ZOOM,
                BottomControlAction.PIP,
            ),
        )
    }

    fun slots(area: BottomControlsArea): List<BottomControlAction?> {
        val actions = when (area) {
            BottomControlsArea.TITLE -> title
            BottomControlsArea.SHORTCUTS -> shortcuts
            BottomControlsArea.BEFORE_PLAYBACK -> beforePlayback
            BottomControlsArea.AFTER_PLAYBACK -> afterPlayback
            BottomControlsArea.BOTTOM_CENTER -> bottomCenter
        }
        val count = if (area == BottomControlsArea.SHORTCUTS) {
            maxOf(
                area.slotCount,
                actions.size,
            )
        } else {
            area.slotCount
        }
        return List(count) { actions.getOrNull(it) }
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
        if (!slot.isValid()) return this
        val slotsByArea = BottomControlsArea.entries.associateWith { slots(it).toMutableList() }
        val target = slotsByArea.getValue(slot.area)
        val previous = target.getOrNull(slot.index)
        if (previous == action) return this
        while (target.size <= slot.index) target.add(null)

        val existing = action?.let(::slotOf)
        if (existing != null) {
            slotsByArea.getValue(existing.area)[existing.index] =
                previous.takeIf { canSwap(existing) }
        }
        target[slot.index] = action
        return copy(
            title = slotsByArea.getValue(BottomControlsArea.TITLE),
            shortcuts = slotsByArea.getValue(BottomControlsArea.SHORTCUTS),
            beforePlayback = slotsByArea.getValue(BottomControlsArea.BEFORE_PLAYBACK),
            afterPlayback = slotsByArea.getValue(BottomControlsArea.AFTER_PLAYBACK),
            bottomCenter = slotsByArea.getValue(BottomControlsArea.BOTTOM_CENTER).dropLastWhile {
                it ==
                    null
            },
        )
    }
}

// Keep the constructor defaults for old JSON that only stores customized areas.
private val LegacyDefaultLayout = BottomControlsLayout()
private val DefaultPipSlot = BottomControlSlot(
    BottomControlsArea.AFTER_PLAYBACK,
    1,
)
private val DefaultBackgroundSlot = BottomControlSlot(
    BottomControlsArea.BEFORE_PLAYBACK,
    1,
)
private val DefaultSpeedSlot = BottomControlSlot(
    BottomControlsArea.SHORTCUTS,
    1,
)
private val LegacyBackgroundSlot = BottomControlSlot(
    BottomControlsArea.SHORTCUTS,
    3,
)

private fun BottomControlsLayout.updateLegacyDefaults(): BottomControlsLayout =
    if (this == LegacyDefaultLayout) {
        BottomControlsLayout.Default
    } else {
        this
    }

fun BottomControlsLayout.withPictureInPictureFallback(
    isPipSupported: Boolean,
): BottomControlsLayout {
    if (isPipSupported) return this

    val pipSlot = slotOf(BottomControlAction.PIP)
    val backgroundSlot = slotOf(BottomControlAction.BACKGROUND_PLAY)
    if (pipSlot == DefaultPipSlot && backgroundSlot == DefaultBackgroundSlot) {
        val fallback = assign(
            DefaultPipSlot,
            BottomControlAction.BACKGROUND_PLAY,
            canSwap = { false },
        )
        return if (slotOf(BottomControlAction.SPEED) == DefaultSpeedSlot) {
            fallback.assign(
                DefaultBackgroundSlot,
                BottomControlAction.SPEED,
            )
        } else {
            fallback
        }
    }
    if (pipSlot == DefaultBackgroundSlot && backgroundSlot == LegacyBackgroundSlot) {
        return assign(
            DefaultBackgroundSlot,
            BottomControlAction.BACKGROUND_PLAY,
            canSwap = {
                false
            },
        )
    }
    return this
}

fun PlayerPreferences.bottomControls(orientation: BottomControlsOrientation): BottomControlsLayout =
    when (orientation) {
        BottomControlsOrientation.PORTRAIT -> portraitBottomControls
        BottomControlsOrientation.LANDSCAPE -> landscapeBottomControls
    }.updateLegacyDefaults().assign(
        LockSlot,
        BottomControlAction.LOCK,
    )

fun PlayerPreferences.updateBottomControls(
    orientation: BottomControlsOrientation,
    transform: (BottomControlsLayout) -> BottomControlsLayout,
): PlayerPreferences = when (orientation) {
    BottomControlsOrientation.PORTRAIT ->
        copy(portraitBottomControls = transform(bottomControls(orientation)))

    BottomControlsOrientation.LANDSCAPE ->
        copy(landscapeBottomControls = transform(bottomControls(orientation)))
}

sealed interface BottomControlsEdit {
    fun applyTo(preferences: PlayerPreferences): PlayerPreferences

    data class Assign(
        val orientation: BottomControlsOrientation,
        val slot: BottomControlSlot,
        val action: BottomControlAction?,
        val automaticShortcut: BottomControlAction? = null,
    ) : BottomControlsEdit {
        private val isAllowed: Boolean
            get() = orientation.canEdit(slot) && action != BottomControlAction.LOCK &&
                (
                    automaticShortcut == null ||
                        (
                            slot.area == BottomControlsArea.SHORTCUTS &&
                                automaticShortcut != BottomControlAction.LOCK
                            )
                    )

        fun applyTo(layout: BottomControlsLayout): BottomControlsLayout {
            if (!isAllowed) return layout
            if (automaticShortcut != null && automaticShortcut == action) return layout
            val prepared = if (automaticShortcut != null &&
                layout.slots(slot.area).getOrNull(slot.index) == null
            ) {
                layout.assign(
                    slot,
                    automaticShortcut,
                )
            } else {
                layout
            }
            val previous = prepared.slots(slot.area).getOrNull(slot.index)
            val updated = prepared.assign(
                slot,
                action,
                orientation::canEdit,
            )
            val removedFrom = if (action !=
                null
            ) {
                layout.removedFrom - action
            } else {
                layout.removedFrom
            }
            return updated.copy(
                removedFrom = if (previous != null && updated.slotOf(previous) == null) {
                    removedFrom + (previous to slot.area)
                } else {
                    removedFrom
                },
            )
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

    data class MovePlaybackControls(
        val orientation: BottomControlsOrientation,
        val position: PlaybackControlsPosition,
    ) : BottomControlsEdit {
        fun applyTo(layout: BottomControlsLayout): BottomControlsLayout =
            layout.copy(playbackControlsPosition = position)

        override fun applyTo(preferences: PlayerPreferences): PlayerPreferences =
            preferences.updateBottomControls(
                orientation,
                ::applyTo,
            )
    }

    data class AlignCenteredUtilities(
        val orientation: BottomControlsOrientation,
        val alignToEnd: Boolean,
    ) : BottomControlsEdit {
        fun applyTo(layout: BottomControlsLayout): BottomControlsLayout =
            layout.copy(alignCenteredUtilitiesToEnd = alignToEnd)

        override fun applyTo(preferences: PlayerPreferences): PlayerPreferences =
            preferences.updateBottomControls(
                orientation,
                ::applyTo,
            )
    }

    data class Batch(
        val edits: List<Assign>,
        val reset: Reset? = null,
        val pictureInPictureFallbackOrientation: BottomControlsOrientation? = null,
        val movePlaybackControls: MovePlaybackControls? = null,
        val resizeShortcuts: ResizeShortcuts? = null,
        val alignCenteredUtilities: AlignCenteredUtilities? = null,
    ) : BottomControlsEdit {
        override fun applyTo(preferences: PlayerPreferences): PlayerPreferences {
            val startingPreferences = reset?.applyTo(preferences) ?: preferences
            val preparedPreferences = if (pictureInPictureFallbackOrientation != null &&
                edits.isNotEmpty()
            ) {
                startingPreferences.updateBottomControls(pictureInPictureFallbackOrientation) {
                    it.withPictureInPictureFallback(isPipSupported = false)
                }
            } else {
                startingPreferences
            }
            val updated = edits.fold(preparedPreferences) { current, edit -> edit.applyTo(current) }
            val moved = movePlaybackControls?.applyTo(updated) ?: updated
            val resized = resizeShortcuts?.applyTo(moved) ?: moved
            return alignCenteredUtilities?.applyTo(resized) ?: resized
        }
    }

    data class ResizeShortcuts(val orientation: BottomControlsOrientation, val slotCount: Int) :
        BottomControlsEdit {
        fun applyTo(layout: BottomControlsLayout): BottomControlsLayout = layout.copy(
            shortcutSlotCount = slotCount.coerceIn(
                MinimumShortcutSlots,
                MaximumShortcutSlots,
            ),
        )

        override fun applyTo(preferences: PlayerPreferences): PlayerPreferences =
            preferences.updateBottomControls(
                orientation,
                ::applyTo,
            )
    }

    data class Reset(val orientation: BottomControlsOrientation) : BottomControlsEdit {
        override fun applyTo(preferences: PlayerPreferences): PlayerPreferences =
            preferences.updateBottomControls(orientation) { BottomControlsLayout.Default }
    }
}
