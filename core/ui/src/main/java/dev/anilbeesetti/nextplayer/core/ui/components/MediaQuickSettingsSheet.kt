package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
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
    var footerHeightPx by remember { mutableIntStateOf(0) }
    val footerHeight = with(LocalDensity.current) { footerHeightPx.toDp() }
    val platformScrollSpec = LocalBringIntoViewSpec.current
    val sheetScrollSpec = remember(
        platformScrollSpec,
        footerHeightPx,
    ) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float,
            ): Float = platformScrollSpec.calculateScrollDistance(
                offset = offset,
                size = size,
                containerSize = (containerSize - footerHeightPx).coerceAtLeast(size),
            )
        }
    }
    val actionShapes = ButtonDefaults.shapes()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.statusBarsPadding(),
        sheetState = sheetState,
        containerColor = sheetColor,
        contentWindowInsets = {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.quick_settings),
                style = MaterialTheme.typography.headlineMediumEmphasized,
                modifier = Modifier
                    .padding(
                        start = 24.dp,
                        end = 24.dp,
                        bottom = 12.dp,
                    )
                    .semantics { heading() },
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(
                        weight = 1f,
                        fill = false,
                    ),
            ) {
                CompositionLocalProvider(LocalBringIntoViewSpec provides sheetScrollSpec) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(state = rememberScrollState())
                            .padding(
                                start = 24.dp,
                                end = 24.dp,
                                bottom = footerHeight,
                            ),
                    ) {
                        CompositionLocalProvider(
                            LocalBringIntoViewSpec provides platformScrollSpec,
                        ) {
                            content()
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { footerHeightPx = it.height }
                        .background(
                            brush = Brush.verticalGradient(
                                0f to sheetColor.copy(alpha = 0f),
                                0.22f to sheetColor.copy(alpha = 0.90f),
                                1f to sheetColor,
                            ),
                        )
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
                        )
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
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val sortScrollState = rememberScrollState()
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .fadingScrollEdges(
                scrollState = sortScrollState,
                edgeColor = BottomSheetDefaults.ContainerColor,
            )
            .horizontalScroll(sortScrollState)
            .selectableGroup(),
    ) {
        sortOptions.forEach { by ->
            val (label, icon) = when (by) {
                Sort.By.TITLE -> R.string.title to NextIcons.Title
                Sort.By.LENGTH -> R.string.duration to NextIcons.Length
                Sort.By.DATE -> dateLabel to NextIcons.Calendar
                Sort.By.SIZE -> R.string.size to NextIcons.Size
                Sort.By.PATH -> R.string.location to NextIcons.Location
            }
            TextIconToggleButton(
                text = stringResource(label),
                icon = icon,
                isSelected = sort.by == by,
                onClick = { onSortChange(sort.copy(by = by)) },
            )
        }
    }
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
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(
                top = 16.dp,
                bottom = 8.dp,
            )
            .semantics { heading() },
    )
}

private fun Modifier.fadingScrollEdges(scrollState: ScrollState, edgeColor: Color): Modifier =
    drawWithCache {
        val fadeWidth = minOf(
            20.dp.toPx(),
            size.width / 2,
        )
        val fadeSize = Size(
            width = fadeWidth,
            height = size.height,
        )
        val rightEdge = size.width - fadeWidth
        val leftFade = Brush.horizontalGradient(
            colors = listOf(
                edgeColor,
                edgeColor.copy(alpha = 0f),
            ),
            endX = fadeWidth,
        )
        val rightFade = Brush.horizontalGradient(
            colors = listOf(
                edgeColor.copy(alpha = 0f),
                edgeColor,
            ),
            startX = rightEdge,
            endX = size.width,
        )
        val isLtr = layoutDirection == LayoutDirection.Ltr
        onDrawWithContent {
            drawContent()
            val backward = scrollState.canScrollBackward
            val forward = scrollState.canScrollForward
            val canScrollLeft = if (isLtr) backward else forward
            val canScrollRight = if (isLtr) forward else backward
            if (canScrollLeft) {
                drawRect(
                    brush = leftFade,
                    size = fadeSize,
                )
            }
            if (canScrollRight) {
                drawRect(
                    brush = rightFade,
                    topLeft = Offset(
                        x = rightEdge,
                        y = 0f,
                    ),
                    size = fadeSize,
                )
            }
        }
    }
