package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.ui.R
import kotlinx.coroutines.launch

@Composable
fun NameAndDateSortSheet(sort: Sort, onSortChange: (Sort) -> Unit, onDismiss: () -> Unit) {
    SortSheet(
        sort = sort,
        sortOptions = listOf(
            Sort.By.TITLE,
            Sort.By.DATE,
        ),
        onSortChange = onSortChange,
        onDismiss = onDismiss,
        titleLabel = R.string.name,
        dateLabel = R.string.created_date,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortSheet(
    sort: Sort,
    sortOptions: List<Sort.By>,
    onSortChange: (Sort) -> Unit,
    onDismiss: () -> Unit,
    titleLabel: Int = R.string.title,
    dateLabel: Int = R.string.date,
) {
    val scope = rememberCoroutineScope()
    var isClosing by remember { mutableStateOf(false) }
    var selectedSort by remember { mutableStateOf(sort) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(
            SheetValue.Hidden,
            SheetValue.Expanded,
        ),
    )
    ModalBottomSheet(
        scrimColor = bottomSheetScrimColor(),
        onDismissRequest = onDismiss,
        modifier = Modifier.statusBarsPadding(),
        sheetState = sheetState,
        contentWindowInsets = {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical)
                .union(bottomSheetHorizontalInsets())
        },
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 24.dp,
                    end = 24.dp,
                    bottom = 16.dp,
                ),
        ) {
            Text(
                text = stringResource(R.string.sort_by),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp).semantics { heading() },
            )
            SortSettings(
                sort = selectedSort,
                sortOptions = sortOptions,
                onOrderChange = {
                    if (!isClosing) {
                        selectedSort = selectedSort.copy(order = it)
                        onSortChange(selectedSort)
                    }
                },
                onSortByChange = {
                    if (!isClosing) {
                        isClosing = true
                        if (selectedSort.by != it) onSortChange(selectedSort.copy(by = it))
                        scope.launch {
                            try {
                                sheetState.hide()
                                if (!sheetState.isVisible) onDismiss()
                            } finally {
                                isClosing = false
                            }
                        }
                    }
                },
                titleLabel = titleLabel,
                dateLabel = dateLabel,
            )
        }
    }
}
