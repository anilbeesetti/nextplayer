package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@Composable
fun MediaQuickSettingsSheet(
    layoutMode: MediaLayoutMode,
    sort: Sort,
    sortOptions: List<Sort.By>,
    onDismiss: () -> Unit,
    onConfirm: (MediaLayoutMode, Sort) -> Unit,
    dateLabel: Int = R.string.date,
) {
    var selectedLayout by remember { mutableStateOf(value = layoutMode) }
    var selectedSort by remember { mutableStateOf(value = sort) }

    QuickSettingsSheet(
        onDismiss = onDismiss,
        onConfirm = {
            onConfirm(
                selectedLayout,
                selectedSort,
            )
            onDismiss()
        },
    ) {
        MediaLayoutAndSortSettings(
            layoutMode = selectedLayout,
            sort = selectedSort,
            onLayoutModeChange = { selectedLayout = it },
            onSortChange = { selectedSort = it },
            sortOptions = sortOptions,
            dateLabel = dateLabel,
        )
    }
}

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3Api::class,
)
@Composable
fun QuickSettingsSheet(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(
            SheetValue.Hidden,
            SheetValue.Expanded,
        ),
    )
    val sheetColor = BottomSheetDefaults.ContainerColor
    val footerFadeHeight = 40.dp
    val footerFadePx = with(LocalDensity.current) { footerFadeHeight.toPx() }
    val defaultBringIntoView = LocalBringIntoViewSpec.current
    val verticalBringIntoView = remember(
        defaultBringIntoView,
        footerFadePx,
    ) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float,
            ): Float = defaultBringIntoView.calculateScrollDistance(
                offset = offset,
                size = size,
                containerSize = (containerSize - footerFadePx).coerceAtLeast(size),
            )
        }
    }
    val actionShapes = ButtonDefaults.shapes()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.statusBarsPadding(),
        sheetState = sheetState,
        containerColor = sheetColor,
        contentWindowInsets = { WindowInsets.safeDrawing },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.quick_settings),
                style = MaterialTheme.typography.titleLargeEmphasized,
                modifier = Modifier
                    .padding(
                        start = 24.dp,
                        end = 24.dp,
                        bottom = 12.dp,
                    )
                    .semantics { heading() },
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp))
            CompositionLocalProvider(LocalBringIntoViewSpec provides verticalBringIntoView) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(
                            weight = 1f,
                            fill = false,
                        )
                        .drawWithCache {
                            val fadeHeight = footerFadeHeight.toPx().coerceAtMost(size.height)
                            val fadeTop = size.height - fadeHeight
                            val footerFade = Brush.verticalGradient(
                                colors = listOf(
                                    sheetColor.copy(alpha = 0f),
                                    sheetColor,
                                ),
                                startY = fadeTop,
                                endY = size.height,
                            )
                            onDrawWithContent {
                                drawContent()
                                drawRect(
                                    brush = footerFade,
                                    topLeft = Offset(
                                        x = 0f,
                                        y = fadeTop,
                                    ),
                                    size = Size(
                                        width = size.width,
                                        height = fadeHeight,
                                    ),
                                )
                            }
                        }
                        .verticalScroll(state = rememberScrollState())
                        .padding(
                            start = 24.dp,
                            end = 24.dp,
                            bottom = footerFadeHeight,
                        ),
                ) {
                    CompositionLocalProvider(LocalBringIntoViewSpec provides defaultBringIntoView) {
                        content()
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 24.dp,
                        vertical = 8.dp,
                    ),
                horizontalArrangement = Arrangement.spacedBy(
                    space = 8.dp,
                    alignment = Alignment.End,
                ),
            ) {
                FilledTonalButton(
                    onClick = onDismiss,
                    shapes = actionShapes,
                    modifier = Modifier.tvFocusRing(shape = actionShapes.shape),
                ) {
                    Text(text = stringResource(R.string.cancel))
                }
                Button(
                    onClick = onConfirm,
                    shapes = actionShapes,
                    modifier = Modifier.tvFocusRing(shape = actionShapes.shape),
                ) {
                    Text(text = stringResource(R.string.done))
                }
            }
        }
    }
}

@Composable
fun MediaLayoutAndSortSettings(
    layoutMode: MediaLayoutMode,
    sort: Sort,
    onLayoutModeChange: (MediaLayoutMode) -> Unit,
    onSortChange: (Sort) -> Unit,
    sortOptions: List<Sort.By> =
        listOf(
            Sort.By.TITLE,
            Sort.By.LENGTH,
            Sort.By.DATE,
            Sort.By.SIZE,
            Sort.By.PATH,
        ),
    dateLabel: Int = R.string.date,
) {
    QuickSettingsSectionTitle(text = stringResource(R.string.media_layout))
    ConnectedSingleChoiceButtonGroup(
        options = MediaLayoutMode.entries,
        selectedOption = layoutMode,
        onSelect = onLayoutModeChange,
        label = { mode ->
            stringResource(
                id = if (mode == MediaLayoutMode.LIST) {
                    R.string.list
                } else {
                    R.string.grid
                },
            )
        },
    )
    HorizontalDivider(modifier = Modifier.padding(top = 16.dp))
    QuickSettingsSectionTitle(text = stringResource(R.string.sort))
    ConnectedSingleChoiceButtonGroup(
        options = sortOptions,
        selectedOption = sort.by,
        onSelect = { onSortChange(sort.copy(by = it)) },
        label = { by ->
            val label = when (by) {
                Sort.By.TITLE -> R.string.title
                Sort.By.LENGTH -> R.string.duration
                Sort.By.DATE -> dateLabel
                Sort.By.SIZE -> R.string.size
                Sort.By.PATH -> R.string.location
            }
            stringResource(label)
        },
        icon = { by ->
            when (by) {
                Sort.By.TITLE -> NextIcons.Title
                Sort.By.LENGTH -> NextIcons.Length
                Sort.By.DATE -> NextIcons.Calendar
                Sort.By.SIZE -> NextIcons.Size
                Sort.By.PATH -> NextIcons.Location
            }
        },
        stacked = true,
    )
    Spacer(modifier = Modifier.height(8.dp))
    ConnectedSingleChoiceButtonGroup(
        options = Sort.Order.entries,
        selectedOption = sort.order,
        onSelect = { onSortChange(sort.copy(order = it)) },
        label = { order ->
            val ascending = order == Sort.Order.ASCENDING
            val label = when (sort.by) {
                Sort.By.TITLE, Sort.By.PATH -> if (ascending) R.string.a_z else R.string.z_a
                Sort.By.LENGTH -> if (ascending) R.string.shortest else R.string.longest
                Sort.By.SIZE -> if (ascending) R.string.smallest else R.string.largest
                Sort.By.DATE -> if (ascending) R.string.oldest else R.string.newest
            }
            stringResource(id = label)
        },
        icon = { order ->
            if (order == Sort.Order.ASCENDING) NextIcons.ArrowUpward else NextIcons.ArrowDownward
        },
    )
}

@Composable
fun QuickSettingsSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMediumEmphasized,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(
                top = 16.dp,
                bottom = 8.dp,
            )
            .semantics { heading() },
    )
}
