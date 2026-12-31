package dev.anilbeesetti.nextplayer.settings.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.NextModalBottomSheet
import dev.anilbeesetti.nextplayer.core.ui.components.NextSearchTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.bottomSheetHorizontalInsets
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
internal fun <T> PreferenceOptionsSheet(
    title: String,
    options: List<Pair<String, T>>,
    selectedValue: T,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
    searchLabel: String? = null,
    showCheckmark: Boolean = false,
) {
    val searchState = if (searchLabel != null) rememberTextFieldState() else null
    val query = searchState?.text?.toString().orEmpty()
    val matchingOptions = remember(
        options,
        query,
    ) {
        val search = query.trim()
        if (search.isEmpty()) {
            options
        } else {
            options.filter { (label, _) ->
                label.contains(
                    other = search,
                    ignoreCase = true,
                )
            }
        }
    }
    val listState = rememberLazyListState()
    if (searchState != null) {
        LaunchedEffect(searchState) {
            snapshotFlow { searchState.text.toString() }
                .drop(1)
                .collect { listState.requestScrollToItem(0) }
        }
    }

    val scope = rememberCoroutineScope()
    var isClosing by remember { mutableStateOf(false) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(
            SheetValue.Hidden,
            SheetValue.Expanded,
        ),
    )
    val colors = MaterialTheme.colorScheme
    val optionColors = if (showCheckmark) {
        ListItemDefaults.segmentedColors(
            containerColor = colors.surfaceContainerHigh,
            selectedContainerColor = colors.primaryContainer,
            selectedContentColor = colors.onPrimaryContainer,
        )
    } else {
        ListItemDefaults.segmentedColors()
    }
    NextModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.statusBarsPadding(),
        sheetState = sheetState,
        contentWindowInsets = {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
                .union(bottomSheetHorizontalInsets())
                .union(WindowInsets.ime)
        },
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = 12.dp)
                .semantics { heading() },
        )
        if (searchLabel != null && searchState != null) {
            NextSearchTextField(
                state = searchState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
                label = searchLabel,
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(
                    1f,
                    fill = searchLabel != null,
                )
                .selectableGroup()
                .tvListFocus(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                bottom = 16.dp +
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            if (matchingOptions.isEmpty()) {
                item {
                    NextEmptyState(
                        modifier = Modifier.fillParentMaxHeight(),
                        icon = NextIcons.Search,
                        title = stringResource(R.string.no_results_found),
                        description = stringResource(R.string.no_results_hint),
                    )
                }
            }
            itemsIndexed(matchingOptions) { index, (label, value) ->
                val selected = value == selectedValue
                NextSegmentedListItem(
                    selected = selected,
                    isFirstItem = index == 0,
                    isLastItem = index == matchingOptions.lastIndex,
                    colors = optionColors,
                    trailingContent = when {
                        !showCheckmark -> {
                            {
                                RadioButton(
                                    selected = selected,
                                    onClick = null,
                                )
                            }
                        }

                        selected -> {
                            {
                                Icon(
                                    imageVector = NextIcons.Check,
                                    contentDescription = null,
                                    tint = colors.onPrimaryContainer,
                                )
                            }
                        }

                        else -> null
                    },
                    onClick = {
                        if (!isClosing) {
                            isClosing = true
                            onSelect(value)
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
                    content = {
                        if (showCheckmark) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        } else {
                            Text(text = label)
                        }
                    },
                )
            }
        }
    }
}
