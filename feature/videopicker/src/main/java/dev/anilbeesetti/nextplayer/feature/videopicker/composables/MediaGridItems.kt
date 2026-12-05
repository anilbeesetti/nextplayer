package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

internal fun <T> LazyGridScope.mediaGridItems(
    items: List<T>,
    columns: Int,
    spacing: Dp,
    itemKey: (T) -> String,
    content: @Composable (index: Int, item: T, modifier: Modifier) -> Unit,
) {
    if (columns == 1) {
        itemsIndexed(
            items = items,
            key = { _, item -> itemKey(item) },
        ) { index, item ->
            content(
                index,
                item,
                Modifier,
            )
        }
        return
    }

    items(
        count = mediaRowCount(
            items.size,
            columns,
        ),
        key = { row -> itemKey(items[row * columns]) },
    ) { row ->
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            repeat(columns) { column ->
                val index = row * columns + column
                val cell = Modifier.weight(1f)
                if (index < items.size) {
                    val item = items[index]
                    key(itemKey(item)) {
                        content(
                            index,
                            item,
                            cell.fillMaxHeight(),
                        )
                    }
                } else {
                    Spacer(cell)
                }
            }
        }
    }
}

internal fun mediaRowCount(itemCount: Int, columns: Int): Int = (itemCount + columns - 1) / columns

@Composable
internal fun PreserveMediaGridAnchor(
    state: LazyGridState,
    folderColumns: Int,
    videoColumns: Int,
    rowIndex: (String) -> Int?,
) {
    val anchor = remember(
        state,
        folderColumns,
        videoColumns,
    ) {
        val firstVisible = state.layoutInfo.visibleItemsInfo.firstOrNull {
            it.index == state.firstVisibleItemIndex
        }
        (firstVisible?.key as? String)?.let { it to state.firstVisibleItemScrollOffset }
    }

    LaunchedEffect(
        state,
        folderColumns,
        videoColumns,
    ) {
        if (anchor != null) {
            rowIndex(anchor.first)?.let {
                state.requestScrollToItem(
                    it,
                    anchor.second,
                )
            }
        }
    }
}
