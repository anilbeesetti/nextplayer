package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
import dev.anilbeesetti.nextplayer.core.model.withPictureInPictureFallback

internal class BottomControlsEditHistory(
    private val startingLayout: BottomControlsLayout,
    private val resetLayout: BottomControlsLayout,
    private val orientation: BottomControlsOrientation,
    isPipSupported: Boolean,
    private val startingSeekbarLayout: SeekbarLayout,
    private val defaultSeekbarLayout: SeekbarLayout,
) {
    private val defaultLayout = resetLayout.withPictureInPictureFallback(isPipSupported)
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
    val seekbarLayout get() = batch.seekbarLayout ?: startingSeekbarLayout
    val alternateSeekbarLayout
        get() = when (seekbarLayout) {
            SeekbarLayout.TIME_ON_SIDES -> SeekbarLayout.TIME_ABOVE
            SeekbarLayout.TIME_ABOVE -> SeekbarLayout.TIME_ON_SIDES
        }
    val batch get() = current.batch
    val hasChanges get() = layout != startingLayout || seekbarLayout != startingSeekbarLayout
    val canReset get() = layout != defaultLayout || seekbarLayout != defaultSeekbarLayout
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

    fun resizeCenteredBottom(count: Int) {
        val resize = BottomControlsEdit.ResizeCenteredBottom(
            orientation,
            count,
        )
        record(
            resize.applyTo(layout),
            batch.copy(resizeCenteredBottom = resize),
        )
    }

    fun reset() {
        record(
            defaultLayout,
            startingBatch.copy(
                reset = BottomControlsEdit.Reset(
                    orientation,
                    resetLayout,
                ),
                seekbarLayout = defaultSeekbarLayout.takeUnless { it == startingSeekbarLayout },
            ),
        )
    }

    fun setSeekbarLayout(layout: SeekbarLayout) {
        record(
            this.layout,
            batch.copy(seekbarLayout = layout.takeUnless { it == startingSeekbarLayout }),
        )
    }

    fun undo() {
        if (canUndo) cursor--
    }

    fun redo() {
        if (canRedo) cursor++
    }

    private fun record(layout: BottomControlsLayout, batch: BottomControlsEdit.Batch) {
        if (layout == current.layout && batch.seekbarLayout == current.batch.seekbarLayout) return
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
