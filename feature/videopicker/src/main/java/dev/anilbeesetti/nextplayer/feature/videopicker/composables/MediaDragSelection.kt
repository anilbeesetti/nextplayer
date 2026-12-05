package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.domain.MediaHolder
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionManager
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedFolder
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedVideo
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class MediaDragSelection(
    private val media: MediaHolder,
    private val selection: SelectionManager,
) {
    private val cells = mutableMapOf<String, LayoutCoordinates>()
    private var grid: LayoutCoordinates? = null
    private var pointerDown = false
    private var anchor: SelectionItem? = null

    fun arm(item: SelectionItem) {
        if (pointerDown) anchor = item
    }

    @Composable
    fun trackCell(id: String): Modifier {
        DisposableEffect(
            this,
            id,
        ) {
            onDispose { cells.remove(id) }
        }
        return Modifier.onGloballyPositioned { cells[id] = it }
    }

    fun gestureModifier(state: LazyGridState): Modifier = Modifier
        .onGloballyPositioned { grid = it }
        .pointerInput(
            this,
            state,
        ) {
            val edge = 48.dp.toPx()
            val maxSpeed = 800.dp.toPx()
            coroutineScope {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    )
                    if (down.type != PointerType.Touch) return@awaitEachGesture
                    pointerDown = true
                    var scrollJob: Job? = null
                    try {
                        var range: MediaSelectionRange? = null
                        var lastTarget: String? = null
                        var lastSelection = selection.selectionItems
                        var position = Offset.Zero
                        var speed = 0f

                        fun selectAtPointer(activeRange: MediaSelectionRange): Boolean {
                            if (selection.selectionItems != lastSelection) return false
                            val target = cells.entries.firstOrNull { (_, cell) ->
                                cell.isAttached && position in cell.boundsInWindow()
                            }?.key
                            if (target != null && target != lastTarget) {
                                activeRange.selectionThrough(
                                    target,
                                )?.let(selection::setDragSelection)
                                lastSelection = selection.selectionItems
                                lastTarget = target
                            }
                            return true
                        }

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pointer = event.changes.singleOrNull()?.takeIf { it.id == down.id }
                                ?: break
                            if (range != null) pointer.consume()
                            if (!pointer.pressed) break
                            val start = anchor ?: continue
                            val distance = (pointer.position - down.position).getDistance()
                            if (range == null && distance < viewConfiguration.touchSlop) continue
                            pointer.consume()
                            val activeRange = range ?: MediaSelectionRange(
                                items = media.folders.map { it.toSelectedFolder() } +
                                    media.videos.map { it.toSelectedVideo() },
                                anchor = start,
                                initialSelection = selection.selectionItems,
                            ).also {
                                range = it
                                lastSelection = selection.selectionItems
                            }
                            val coordinates = grid?.takeIf { it.isAttached } ?: break
                            position = coordinates.localToWindow(pointer.position)
                            val bounds = coordinates.boundsInWindow()
                            val bottom = bounds.bottom - state.layoutInfo.afterContentPadding
                            speed =
                                if (selectAtPointer(activeRange) &&
                                    position.x in bounds.left..bounds.right
                                ) {
                                    val fromTop = position.y - bounds.top
                                    val fromBottom = bottom - position.y
                                    val topPressure = (1f - fromTop / edge).coerceIn(
                                        0f,
                                        1f,
                                    )
                                    val bottomPressure = (1f - fromBottom / edge).coerceIn(
                                        0f,
                                        1f,
                                    )
                                    (bottomPressure - topPressure) * maxSpeed
                                } else {
                                    0f
                                }
                            if (speed == 0f) {
                                scrollJob?.cancel()
                                scrollJob = null
                            } else if (scrollJob?.isActive != true) {
                                scrollJob = launch {
                                    var lastFrame = withFrameNanos { it }
                                    while (isActive && selectAtPointer(activeRange)) {
                                        val frame = withFrameNanos { it }
                                        val elapsed = (frame - lastFrame).coerceAtMost(32_000_000L)
                                        lastFrame = frame
                                        if (state.scrollBy(speed * elapsed / 1_000_000_000f) ==
                                            0f
                                        ) {
                                            break
                                        }
                                    }
                                }
                            }
                        }
                    } finally {
                        scrollJob?.cancel()
                        pointerDown = false
                        anchor = null
                    }
                }
            }
        }
}

private class MediaSelectionRange(
    private val items: List<SelectionItem>,
    anchor: SelectionItem,
    private val initialSelection: Set<SelectionItem>,
) {
    private val indices = items.mapIndexed { index, item -> item.id to index }.toMap()
    private val start = indices[anchor.id]
    private val selecting = anchor in initialSelection

    fun selectionThrough(targetId: String): Set<SelectionItem>? {
        val start = start ?: return null
        val end = indices[targetId] ?: return null
        val range = if (end >= start) start..end else start downTo end
        val result = initialSelection.toMutableSet()
        for (index in range) {
            val item = items[index]
            if (selecting) result.add(item) else result.remove(item)
        }
        return result
    }
}
