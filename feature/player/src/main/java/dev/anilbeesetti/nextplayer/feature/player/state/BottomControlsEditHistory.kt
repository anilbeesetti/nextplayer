package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutOptions
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
import dev.anilbeesetti.nextplayer.core.model.SeekbarStyle
import kotlinx.serialization.json.Json

internal class BottomControlsEditHistory(
    private val startingLayout: BottomControlsLayout,
    private val orientation: BottomControlsOrientation,
    isPipSupported: Boolean,
    private val startingSeekbarLayout: SeekbarLayout,
    private val startingOptions: PlayerLayoutOptions,
    private val startingSeekbarStyle: SeekbarStyle? = null,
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
    private val changes = mutableListOf<BottomControlsEdit>()
    private var cursor by mutableStateOf(0)
    private val current get() = drafts[cursor]

    val layout get() = current.layout
    val seekbarLayout get() = batch.seekbarLayout ?: startingSeekbarLayout
    val alternateSeekbarLayout
        get() = when (seekbarLayout) {
            SeekbarLayout.TIME_ON_SIDES -> SeekbarLayout.TIME_ABOVE
            SeekbarLayout.TIME_ABOVE -> SeekbarLayout.TIME_ON_SIDES
        }
    val seekbarStyle get() = batch.seekbarStyle ?: startingSeekbarStyle
    val batch get() = current.batch
    val options get() = batch.options ?: startingOptions
    val hasChanges get() = layout != startingLayout || seekbarLayout != startingSeekbarLayout ||
        seekbarStyle != startingSeekbarStyle || options != startingOptions
    val canUndo get() = cursor > 0
    val canRedo get() = cursor < drafts.lastIndex

    fun assign(edit: BottomControlsEdit.Assign) {
        record(
            edit.applyTo(layout),
            batch.copy(edits = batch.edits + edit),
            edit,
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
            move,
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
            resize,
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
            resize,
        )
    }

    fun setSeekbarLayout(layout: SeekbarLayout) {
        record(
            this.layout,
            batch.copy(seekbarLayout = layout.takeUnless { it == startingSeekbarLayout }),
            BottomControlsEdit.Batch(
                edits = emptyList(),
                seekbarLayout = layout,
            ),
        )
    }

    fun setSeekbarStyle(style: SeekbarStyle) {
        record(
            layout,
            batch.copy(seekbarStyle = style.takeUnless { it == startingSeekbarStyle }),
            BottomControlsEdit.Batch(
                edits = emptyList(),
                seekbarStyle = style,
            ),
        )
    }

    fun setOptions(options: PlayerLayoutOptions) {
        record(
            layout,
            batch.copy(options = options.takeUnless { it == startingOptions }),
            BottomControlsEdit.Batch(
                edits = emptyList(),
                options = options,
            ),
        )
    }

    fun undo() {
        if (canUndo) cursor--
    }

    fun redo() {
        if (canRedo) cursor++
    }

    private fun record(
        layout: BottomControlsLayout,
        batch: BottomControlsEdit.Batch,
        change: BottomControlsEdit,
    ) {
        if (layout == current.layout && batch.seekbarLayout == current.batch.seekbarLayout &&
            batch.seekbarStyle == current.batch.seekbarStyle &&
            batch.options == current.batch.options
        ) {
            return
        }
        drafts.subList(
            cursor + 1,
            drafts.size,
        ).clear()
        changes.subList(
            cursor,
            changes.size,
        ).clear()
        changes.add(change)
        drafts.add(
            Draft(
                layout,
                batch,
            ),
        )
        cursor++
    }

    private fun replay(change: BottomControlsEdit) {
        when (change) {
            is BottomControlsEdit.Assign -> assign(change)

            is BottomControlsEdit.MovePlaybackControls -> move(change.position)

            is BottomControlsEdit.ResizeShortcuts -> resizeShortcuts(change.slotCount)

            is BottomControlsEdit.ResizeCenteredBottom -> resizeCenteredBottom(change.slotCount)

            is BottomControlsEdit.Batch -> {
                change.seekbarLayout?.let(::setSeekbarLayout)
                change.seekbarStyle?.let(::setSeekbarStyle)
                change.options?.let(::setOptions)
            }

            is BottomControlsEdit.Reset -> Unit
        }
    }

    companion object {
        fun saver(create: () -> BottomControlsEditHistory) =
            listSaver<BottomControlsEditHistory, Any>(
                save = { history ->
                    listOf(
                        history.cursor,
                        Json.encodeToString(history.changes),
                    )
                },
                restore = { (cursor, changes) ->
                    create().apply {
                        Json.decodeFromString<List<BottomControlsEdit>>(changes as String)
                            .forEach(::replay)
                        this.cursor = (cursor as Int).coerceIn(
                            0,
                            drafts.lastIndex,
                        )
                    }
                },
            )
    }
}
