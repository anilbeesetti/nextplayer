package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.anilbeesetti.nextplayer.core.model.Sort

@Composable
fun rememberScrollToTopOnSort(appliedSort: Sort?, state: LazyListState): (Sort) -> Unit =
    rememberScrollToTopOnSort(
        appliedSort = appliedSort,
        isAtRestAtTop = {
            state.firstVisibleItemIndex == 0 &&
                state.firstVisibleItemScrollOffset == 0 &&
                !state.isScrollInProgress
        },
        requestScrollToTop = { state.requestScrollToItem(0) },
        animateScrollToTop = {
            if (state.layoutInfo.totalItemsCount > 0) state.animateScrollToItem(0)
        },
    )

@Composable
fun rememberScrollToTopOnSort(appliedSort: Sort?, state: LazyGridState): (Sort) -> Unit =
    rememberScrollToTopOnSort(
        appliedSort = appliedSort,
        isAtRestAtTop = {
            state.firstVisibleItemIndex == 0 &&
                state.firstVisibleItemScrollOffset == 0 &&
                !state.isScrollInProgress
        },
        requestScrollToTop = { state.requestScrollToItem(0) },
        animateScrollToTop = {
            if (state.layoutInfo.totalItemsCount > 0) state.animateScrollToItem(0)
        },
    )

@Composable
private fun rememberScrollToTopOnSort(
    appliedSort: Sort?,
    isAtRestAtTop: () -> Boolean,
    requestScrollToTop: () -> Unit,
    animateScrollToTop: suspend () -> Unit,
): (Sort) -> Unit {
    var requestedSort by remember { mutableStateOf<Sort?>(null) }
    SideEffect {
        if (appliedSort != null && appliedSort == requestedSort && isAtRestAtTop()) {
            // Override the old first item's key before the reordered content is measured.
            requestScrollToTop()
            requestedSort = null
        }
    }
    LaunchedEffect(
        appliedSort,
        requestedSort,
    ) {
        if (appliedSort == null || appliedSort != requestedSort) return@LaunchedEffect
        try {
            animateScrollToTop()
        } finally {
            if (requestedSort == appliedSort) requestedSort = null
        }
    }
    return { requestedSort = it }
}
