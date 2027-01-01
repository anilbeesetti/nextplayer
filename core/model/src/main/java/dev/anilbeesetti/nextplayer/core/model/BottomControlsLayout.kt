package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class BottomControlsOrientation {
    PORTRAIT,
    LANDSCAPE,
}

const val MinimumCenteredBottomSlots = 6
const val MaximumCenteredBottomSlots = 15

@Serializable
enum class BottomControlsArea(val slotCount: Int) {
    TITLE(4),
    SHORTCUTS(6),
    BEFORE_PLAYBACK(2),
    AFTER_PLAYBACK(2),
    BOTTOM_CENTER(MaximumCenteredBottomSlots),
    ABOVE_SEEKBAR(4),
}

@Serializable
data class BottomControlSlot(val area: BottomControlsArea, val index: Int)

private val LockSlot = BottomControlSlot(
    BottomControlsArea.BEFORE_PLAYBACK,
    0,
)

private fun BottomControlSlot.isValid(): Boolean =
    index >= 0 && (area == BottomControlsArea.SHORTCUTS || index < area.slotCount)

private fun BottomControlsLayout.actionAt(slot: BottomControlSlot) =
    slots(slot.area).getOrNull(slot.index)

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
    PLAY_PAUSE,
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
    val playbackControlsPosition: PlaybackControlsPosition = PlaybackControlsPosition.BOTTOM,
    val bottomCenter: List<BottomControlAction?> = emptyList(),
    val shortcutSlotCount: Int = MinimumShortcutSlots,
    val aboveSeekbar: List<BottomControlAction?> = emptyList(),
    val centeredBottomSlotCount: Int = MinimumCenteredBottomSlots,
    val adaptiveAboveSeekbarSlots: Set<Int> = emptySet(),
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
            BottomControlsArea.ABOVE_SEEKBAR -> aboveSeekbar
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

    fun isAdaptiveAboveSeekbarSlot(index: Int): Boolean = index in adaptiveAboveSeekbarSlots ||
        when (aboveSeekbar.getOrNull(index)) {
            BottomControlAction.SPEED, BottomControlAction.ROTATION -> true
            else -> false
        }

    fun assign(
        slot: BottomControlSlot,
        action: BottomControlAction?,
        source: BottomControlSlot? = action?.let(::slotOf),
        canSwap: (BottomControlSlot) -> Boolean = { true },
    ): BottomControlsLayout {
        if (!slot.isValid()) return this
        if (source != null && (!source.isValid() || actionAt(source) != action)) {
            return this
        }
        val slotsByArea = BottomControlsArea.entries.associateWith { slots(it).toMutableList() }
        val target = slotsByArea.getValue(slot.area)
        val previous = target.getOrNull(slot.index)
        if (previous == action) return this
        while (target.size <= slot.index) target.add(null)

        if (source != null) {
            slotsByArea.getValue(source.area)[source.index] =
                previous.takeIf { canSwap(source) }
        }
        target[slot.index] = action
        // Replacing or moving a control must preserve the source and destination slot placement.
        val editedAdaptiveSlots = listOfNotNull(
            slot,
            source,
        ).filter {
            it.area == BottomControlsArea.ABOVE_SEEKBAR && isAdaptiveAboveSeekbarSlot(it.index)
        }.map { it.index }
        return copy(
            title = slotsByArea.getValue(BottomControlsArea.TITLE),
            shortcuts = slotsByArea.getValue(BottomControlsArea.SHORTCUTS),
            beforePlayback = slotsByArea.getValue(BottomControlsArea.BEFORE_PLAYBACK),
            afterPlayback = slotsByArea.getValue(BottomControlsArea.AFTER_PLAYBACK),
            bottomCenter = slotsByArea.getValue(BottomControlsArea.BOTTOM_CENTER).dropLastWhile {
                it ==
                    null
            },
            aboveSeekbar = slotsByArea.getValue(BottomControlsArea.ABOVE_SEEKBAR).dropLastWhile {
                it ==
                    null
            },
            adaptiveAboveSeekbarSlots = adaptiveAboveSeekbarSlots + editedAdaptiveSlots,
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

internal fun BottomControlsLayout.updateLegacyDefaults(): BottomControlsLayout =
    if (this == LegacyDefaultLayout) {
        BottomControlsLayout.Default
    } else {
        this
    }

fun BottomControlsLayout.withPictureInPictureFallback(
    isPipSupported: Boolean,
): BottomControlsLayout {
    if (isPipSupported) return this

    if (actionAt(DefaultPipSlot) == BottomControlAction.PIP &&
        actionAt(DefaultBackgroundSlot) == BottomControlAction.BACKGROUND_PLAY
    ) {
        val fallback = assign(
            DefaultPipSlot,
            BottomControlAction.BACKGROUND_PLAY,
            source = DefaultBackgroundSlot,
            canSwap = { false },
        )
        return if (actionAt(DefaultSpeedSlot) == BottomControlAction.SPEED) {
            fallback.assign(
                DefaultBackgroundSlot,
                BottomControlAction.SPEED,
                source = DefaultSpeedSlot,
            )
        } else {
            fallback
        }
    }
    if (actionAt(DefaultBackgroundSlot) == BottomControlAction.PIP &&
        actionAt(LegacyBackgroundSlot) == BottomControlAction.BACKGROUND_PLAY
    ) {
        return assign(
            DefaultBackgroundSlot,
            BottomControlAction.BACKGROUND_PLAY,
            source = LegacyBackgroundSlot,
            canSwap = {
                false
            },
        )
    }
    return this
}

fun PlayerLayoutControls.bottomControls(
    orientation: BottomControlsOrientation,
): BottomControlsLayout = when (orientation) {
    BottomControlsOrientation.PORTRAIT -> portraitBottomControls
    BottomControlsOrientation.LANDSCAPE -> landscapeBottomControls
}.updateLegacyDefaults().assign(
    LockSlot,
    BottomControlAction.LOCK,
)

fun PlayerLayoutControls.updateBottomControls(
    orientation: BottomControlsOrientation,
    transform: (BottomControlsLayout) -> BottomControlsLayout,
): PlayerLayoutControls = when (orientation) {
    BottomControlsOrientation.PORTRAIT ->
        copy(portraitBottomControls = transform(bottomControls(orientation)))

    BottomControlsOrientation.LANDSCAPE ->
        copy(landscapeBottomControls = transform(bottomControls(orientation)))
}

@Serializable
sealed interface BottomControlsEdit {
    fun applyTo(preferences: PlayerLayoutControls): PlayerLayoutControls

    @Serializable
    data class Assign(
        val orientation: BottomControlsOrientation,
        val slot: BottomControlSlot,
        val action: BottomControlAction?,
        val automaticShortcut: BottomControlAction? = null,
        val allowDuplicates: Boolean = false,
        val sourceSlot: BottomControlSlot? = null,
        val automaticShortcutSource: BottomControlSlot? = null,
    ) : BottomControlsEdit {
        private val isAllowed: Boolean
            get() = orientation.canEdit(slot) && action != BottomControlAction.LOCK &&
                (sourceSlot == null || orientation.canEdit(sourceSlot)) &&
                (automaticShortcutSource == null || orientation.canEdit(automaticShortcutSource)) &&
                (
                    automaticShortcut == null ||
                        (
                            slot.area == BottomControlsArea.SHORTCUTS &&
                                automaticShortcut != BottomControlAction.LOCK
                            )
                    )

        fun applyTo(layout: BottomControlsLayout): BottomControlsLayout {
            if (!isAllowed) return layout
            if (sourceSlot != null && layout.actionAt(sourceSlot) != action) {
                return layout
            }
            if (automaticShortcutSource != null &&
                layout.actionAt(automaticShortcutSource) != automaticShortcut
            ) {
                return layout
            }
            if (automaticShortcut != null && automaticShortcut == action) return layout
            val prepared = if (automaticShortcut != null &&
                layout.actionAt(slot) == null
            ) {
                layout.assign(
                    slot,
                    automaticShortcut,
                    source = automaticShortcutSource ?: layout.slotOf(automaticShortcut),
                )
            } else {
                layout
            }
            return prepared.assign(
                slot,
                action,
                // Drafts from earlier versions used the first matching control as the source.
                source = sourceSlot ?: action?.let(prepared::slotOf).takeUnless { allowDuplicates },
                canSwap = orientation::canEdit,
            )
        }

        override fun applyTo(preferences: PlayerLayoutControls): PlayerLayoutControls =
            if (isAllowed) {
                preferences.updateBottomControls(
                    orientation,
                    ::applyTo,
                )
            } else {
                preferences
            }
    }

    @Serializable
    data class MovePlaybackControls(
        val orientation: BottomControlsOrientation,
        val position: PlaybackControlsPosition,
    ) : BottomControlsEdit {
        fun applyTo(layout: BottomControlsLayout): BottomControlsLayout =
            layout.copy(playbackControlsPosition = position)

        override fun applyTo(preferences: PlayerLayoutControls): PlayerLayoutControls =
            preferences.updateBottomControls(
                orientation,
                ::applyTo,
            )
    }

    @Serializable
    data class Batch(
        val edits: List<Assign>,
        val reset: Reset? = null,
        val pictureInPictureFallbackOrientation: BottomControlsOrientation? = null,
        val movePlaybackControls: MovePlaybackControls? = null,
        val resizeShortcuts: ResizeShortcuts? = null,
        val seekbarLayout: SeekbarLayout? = null,
        val resizeCenteredBottom: ResizeCenteredBottom? = null,
        val options: PlayerLayoutOptions? = null,
        val seekbarStyle: SeekbarStyle? = null,
    ) : BottomControlsEdit {
        override fun applyTo(preferences: PlayerLayoutControls): PlayerLayoutControls {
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
            val result = resizeCenteredBottom?.applyTo(resized) ?: resized
            return result.copy(
                seekbarLayout = seekbarLayout ?: result.seekbarLayout,
                options = options ?: result.options,
                seekbarStyle = seekbarStyle ?: result.seekbarStyle,
            )
        }
    }

    @Serializable
    data class ResizeShortcuts(val orientation: BottomControlsOrientation, val slotCount: Int) :
        BottomControlsEdit {
        fun applyTo(layout: BottomControlsLayout): BottomControlsLayout = layout.copy(
            shortcutSlotCount = slotCount.coerceIn(
                MinimumShortcutSlots,
                MaximumShortcutSlots,
            ),
        )

        override fun applyTo(preferences: PlayerLayoutControls): PlayerLayoutControls =
            preferences.updateBottomControls(
                orientation,
                ::applyTo,
            )
    }

    @Serializable
    data class ResizeCenteredBottom(
        val orientation: BottomControlsOrientation,
        val slotCount: Int,
    ) : BottomControlsEdit {
        fun applyTo(layout: BottomControlsLayout): BottomControlsLayout = layout.copy(
            centeredBottomSlotCount = slotCount.coerceIn(
                MinimumCenteredBottomSlots,
                MaximumCenteredBottomSlots,
            ),
        )

        override fun applyTo(preferences: PlayerLayoutControls): PlayerLayoutControls =
            preferences.updateBottomControls(
                orientation,
                ::applyTo,
            )
    }

    @Serializable
    data class Reset(
        val orientation: BottomControlsOrientation,
        val layout: BottomControlsLayout = BottomControlsLayout.Default,
    ) : BottomControlsEdit {
        override fun applyTo(preferences: PlayerLayoutControls): PlayerLayoutControls =
            preferences.updateBottomControls(orientation) { layout }
    }
}
