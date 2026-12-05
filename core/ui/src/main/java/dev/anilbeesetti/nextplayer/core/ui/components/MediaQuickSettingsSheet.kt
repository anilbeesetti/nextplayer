package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainWidth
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

@OptIn(ExperimentalMaterial3Api::class)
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
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.statusBarsPadding(),
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets.safeDrawing },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.quick_settings),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .semantics { heading() },
            )
            HorizontalDivider()
            Column(
                modifier = Modifier
                    .weight(
                        weight = 1f,
                        fill = false,
                    )
                    .verticalScroll(state = rememberScrollState()),
                content = content,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(
                    space = 8.dp,
                    alignment = Alignment.End,
                ),
            ) {
                CancelButton(onClick = onDismiss)
                DoneButton(onClick = onConfirm)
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
    SectionTitle(text = stringResource(R.string.media_layout))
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
    SectionTitle(text = stringResource(R.string.sort))
    val scrollState = rememberScrollState()
    val sortSize = ToggleButtonSize.Medium
    val iconSpacing = ButtonDefaults.iconSpacingFor(sortSize.height)
    Layout(
        modifier = Modifier
            .fillMaxWidth()
            .fadingScrollEdges(
                scrollState = scrollState,
                edgeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            )
            .horizontalScroll(scrollState)
            .selectableGroup(),
        content = {
            sortOptions.forEachIndexed { index, by ->
                val label = when (by) {
                    Sort.By.TITLE -> R.string.title
                    Sort.By.LENGTH -> R.string.duration
                    Sort.By.DATE -> dateLabel
                    Sort.By.SIZE -> R.string.size
                    Sort.By.PATH -> R.string.location
                }
                val icon = when (by) {
                    Sort.By.TITLE -> NextIcons.Title
                    Sort.By.LENGTH -> NextIcons.Length
                    Sort.By.DATE -> NextIcons.Calendar
                    Sort.By.SIZE -> NextIcons.Size
                    Sort.By.PATH -> NextIcons.Location
                }
                val sortShapes = when {
                    sortOptions.size == 1 -> ToggleButtonDefaults.shapesFor(sortSize)

                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()

                    index == sortOptions.lastIndex ->
                        ButtonGroupDefaults.connectedTrailingButtonShapes()

                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                }
                val isSelected = sort.by == by
                val focusShape = if (isSelected) sortShapes.checkedShape else sortShapes.shape
                ToggleButton(
                    checked = isSelected,
                    onCheckedChange = { if (it) onSortChange(sort.copy(by = by)) },
                    modifier = Modifier
                        .tvFocusRing(shape = focusShape)
                        .semantics {
                            role = Role.RadioButton
                            selected = isSelected
                        },
                    buttonSize = sortSize,
                    shapes = sortShapes,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(iconSpacing),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                        )
                        Text(
                            text = stringResource(label),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val spacing = ButtonGroupDefaults.ConnectedSpaceBetween.roundToPx()
        val buttonWidth = measurables.maxOfOrNull {
            it.maxIntrinsicWidth(constraints.maxHeight)
        } ?: 0
        val buttons = measurables.map {
            it.measure(
                Constraints(
                    minWidth = buttonWidth,
                    maxWidth = buttonWidth,
                    maxHeight = constraints.maxHeight,
                ),
            )
        }
        val width = buttonWidth * buttons.size + spacing * (buttons.size - 1).coerceAtLeast(0)
        val height = buttons.maxOfOrNull { it.height } ?: 0
        layout(
            width = constraints.constrainWidth(width),
            height = height,
        ) {
            buttons.forEachIndexed { index, button ->
                button.placeRelative(
                    x = index * (buttonWidth + spacing),
                    y = (height - button.height) / 2,
                )
            }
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
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(
            top = 16.dp,
            bottom = 8.dp,
        ),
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
