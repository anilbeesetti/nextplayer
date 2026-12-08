package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.anilbeesetti.nextplayer.core.model.Sort

@Composable
fun rememberScrollToTopOnSort(
    appliedSort: Sort?,
    animateScrollToTop: suspend () -> Unit,
): (Sort) -> Unit {
    var requestedSort by remember { mutableStateOf<Sort?>(null) }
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
