package dev.anilbeesetti.nextplayer.core.ui.base

import androidx.lifecycle.SavedStateHandle
import dev.anilbeesetti.nextplayer.core.model.Sort
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Keeps a screen's sort choice in navigation saved state. */
class SavedListSort(private val savedState: SavedStateHandle, initialSort: Sort) {

    val changes = savedState.getStateFlow(
        KEY,
        initialSort.encode(),
    ).map { encoded ->
        Sort(
            by = Sort.By.valueOf(encoded.substringBefore('/')),
            order = Sort.Order.valueOf(encoded.substringAfter('/')),
        )
    }.distinctUntilChanged()

    fun update(sort: Sort) {
        savedState[KEY] = sort.encode()
    }

    private fun Sort.encode(): String = "${by.name}/${order.name}"

    private companion object {
        const val KEY = "listSort"
    }
}
