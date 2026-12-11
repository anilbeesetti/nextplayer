package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition

internal class BottomControlsEditHistory(
    startingLayout: BottomControlsLayout,
    private val defaultLayout: BottomControlsLayout,
    private val orientation: BottomControlsOrientation,
    isPipSupported: Boolean,
) {
    private data class Draft(val layout: BottomControlsLayout, val batch: BottomControlsEdit.Batch)

    private val startingBatch = BottomControlsEdit.Batch(
        edits = emptyList(),
        pictureInPictureFallbackOrientation = orientation.takeUnless { isPipSupported },
    )
    private val drafts = mutableStateListOf(
        Draft(
            startingLayout,
            startingBatch,
        ),
    )
    private var cursor by mutableStateOf(0)
    private val current get() = drafts[cursor]

    val layout get() = current.layout
    val batch get() = current.batch
    val canUndo get() = cursor > 0
    val canRedo get() = cursor < drafts.lastIndex

    fun assign(edit: BottomControlsEdit.Assign) {
        record(
            edit.applyTo(layout),
            batch.copy(edits = batch.edits + edit),
        )
    }

    fun move(position: PlaybackControlsPosition) {
        val move = BottomControlsEdit.MovePlaybackControls(
            orientation,
            position,
        )
        record(
            move.applyTo(layout),
            batch.copy(movePlaybackControls = move),
        )
    }

    fun resizeShortcuts(count: Int) {
        val resize = BottomControlsEdit.ResizeShortcuts(
            orientation,
            count,
        )
        record(
            resize.applyTo(layout),
            batch.copy(resizeShortcuts = resize),
        )
    }

    fun reset() {
        record(
            defaultLayout,
            startingBatch.copy(reset = BottomControlsEdit.Reset(orientation)),
        )
    }

    fun undo() {
        if (canUndo) cursor--
    }

    fun redo() {
        if (canRedo) cursor++
    }

    private fun record(layout: BottomControlsLayout, batch: BottomControlsEdit.Batch) {
        if (layout == current.layout) return
        drafts.subList(
            cursor + 1,
            drafts.size,
        ).clear()
        drafts.add(
            Draft(
                layout,
                batch,
            ),
        )
        cursor++
    }
}
