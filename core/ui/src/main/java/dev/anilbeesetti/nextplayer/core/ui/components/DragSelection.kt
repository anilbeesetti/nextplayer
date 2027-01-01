package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

open class DragSelection<T : Any, K : Any>(
    items: () -> List<T>,
    private val keyOf: (T) -> K,
    private val selected: () -> Set<T>,
    private val onSelectionChange: (Set<T>) -> Unit,
) {
    private val orderedItems by lazy(
        LazyThreadSafetyMode.NONE,
        items,
    )
    private val cells = mutableMapOf<K, LayoutCoordinates>()
    private var grid: LayoutCoordinates? = null
    private var pointerDown = false
    private var anchor: T? = null

    fun arm(item: T) {
        if (pointerDown) anchor = item
    }

    @Composable
    fun trackCell(id: K): Modifier {
        DisposableEffect(
            this,
            id,
        ) {
            onDispose { cells.remove(id) }
        }
        return Modifier.onGloballyPositioned { cells[id] = it }
    }

    fun gestureModifier(state: ScrollableState, afterContentPadding: () -> Int): Modifier = Modifier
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
                        var range: MediaSelectionRange<T, K>? = null
                        var lastTarget: K? = null
                        var lastSelection = selected()
                        var position = Offset.Zero
                        var speed = 0f

                        fun selectAtPointer(activeRange: MediaSelectionRange<T, K>): Boolean {
                            if (selected() != lastSelection) return false
                            val target = cells.entries.firstOrNull { (_, cell) ->
                                cell.isAttached && position in cell.boundsInWindow()
                            }?.key
                            if (target != null && target != lastTarget) {
                                activeRange.selectionThrough(
                                    target,
                                )?.let(onSelectionChange)
                                lastSelection = selected()
                                lastTarget = target
                            }
                            return true
                        }

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pointer =
                                event.changes.singleOrNull()?.takeIf { it.id == down.id }
                                    ?: break
                            if (range != null) pointer.consume()
                            if (!pointer.pressed) break
                            val start = anchor ?: continue
                            val distance = (pointer.position - down.position).getDistance()
                            if (range == null &&
                                distance < viewConfiguration.touchSlop
                            ) {
                                continue
                            }
                            pointer.consume()
                            val activeRange = range ?: MediaSelectionRange(
                                items = orderedItems,
                                anchor = start,
                                initialSelection = selected(),
                                keyOf = keyOf,
                            ).also {
                                range = it
                                lastSelection = selected()
                            }
                            val coordinates = grid?.takeIf { it.isAttached } ?: break
                            position = coordinates.localToWindow(pointer.position)
                            val bounds = coordinates.boundsInWindow()
                            val bottom = bounds.bottom - afterContentPadding()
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
                                        val elapsed = (frame - lastFrame).coerceAtMost(
                                            32_000_000L,
                                        )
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

private class MediaSelectionRange<T : Any, K : Any>(
    private val items: List<T>,
    anchor: T,
    private val initialSelection: Set<T>,
    keyOf: (T) -> K,
) {
    private val indices = items.mapIndexed { index, item -> keyOf(item) to index }.toMap()
    private val start = indices[keyOf(anchor)]
    private val selecting = anchor in initialSelection

    fun selectionThrough(targetId: K): Set<T>? {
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
