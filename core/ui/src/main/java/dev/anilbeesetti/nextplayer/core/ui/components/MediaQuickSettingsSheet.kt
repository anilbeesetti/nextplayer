package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    onChange: (MediaLayoutMode, Sort) -> Unit,
    dateLabel: Int = R.string.date,
    onSortChange: (Sort) -> Unit,
) {
    var selectedLayout by remember { mutableStateOf(value = layoutMode) }
    var selectedSort by remember { mutableStateOf(value = sort) }

    QuickSettingsSheet(onDismiss = onDismiss) { closeSheet ->
        QuickSettingsSortSection(
            sort = selectedSort,
            onOrderChange = {
                val newSort = selectedSort.copy(order = it)
                if (newSort != selectedSort) onSortChange(newSort)
                selectedSort = newSort
                onChange(
                    selectedLayout,
                    selectedSort,
                )
            },
            onSortByChange = {
                val newSort = selectedSort.copy(by = it)
                if (newSort != selectedSort) onSortChange(newSort)
                selectedSort = newSort
                onChange(
                    selectedLayout,
                    selectedSort,
                )
                closeSheet()
            },
            sortOptions = sortOptions,
            dateLabel = dateLabel,
        )
        QuickSettingsLayoutSection(
            layoutMode = selectedLayout,
            onLayoutModeChange = {
                selectedLayout = it
                onChange(
                    selectedLayout,
                    selectedSort,
                )
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSettingsSheet(
    onDismiss: () -> Unit,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    horizontalPadding: Dp = 24.dp,
    reserveSystemBarSpace: Boolean = false,
    content: @Composable (closeSheet: () -> Unit) -> Unit,
) {
    val dismissal = rememberSettingsSheetDismissal()
    NextModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = if (reserveSystemBarSpace) {
            Modifier.composed {
                Modifier.windowInsetsPadding(
                    WindowInsets.statusBarsIgnoringVisibility.only(WindowInsetsSides.Top),
                )
            }
        } else {
            Modifier.statusBarsPadding()
        },
        sheetState = dismissal.sheetState,
        sheetGesturesEnabled = !dismissal.isClosing,
        containerColor = containerColor,
        contentWindowInsets = {
            val insets = quickSettingsInsets(reserveSystemBarSpace)
            insets.only(WindowInsetsSides.Top).union(bottomSheetHorizontalInsets(insets))
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPadding)
                .padding(bottom = 16.dp),
        ) {
            content { dismissal.close(onDismiss) }
            Spacer(
                modifier = Modifier.windowInsetsBottomHeight(
                    quickSettingsInsets(reserveSystemBarSpace),
                ),
            )
        }
    }
}

@Composable
private fun quickSettingsInsets(reserveSystemBarSpace: Boolean): WindowInsets =
    if (reserveSystemBarSpace) {
        WindowInsets.safeDrawing.union(WindowInsets.systemBarsIgnoringVisibility)
    } else {
        WindowInsets.safeDrawing
    }

@Composable
fun QuickSettingsSortSection(
    sort: Sort,
    onOrderChange: (Sort.Order) -> Unit,
    onSortByChange: (Sort.By) -> Unit,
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
    SortSheetHeading()
    SortSettings(
        sort = sort,
        sortOptions = sortOptions,
        onOrderChange = onOrderChange,
        onSortByChange = onSortByChange,
        dateLabel = dateLabel,
    )
}

@Composable
fun QuickSettingsLayoutSection(
    layoutMode: MediaLayoutMode,
    onLayoutModeChange: (MediaLayoutMode) -> Unit,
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
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SortSettings(
    sort: Sort,
    sortOptions: List<Sort.By>,
    onOrderChange: (Sort.Order) -> Unit,
    onSortByChange: (Sort.By) -> Unit,
    titleLabel: Int = R.string.title,
    dateLabel: Int = R.string.date,
) {
    val ascending = sort.order == Sort.Order.ASCENDING
    val hasDirection = sort.by != Sort.By.DEFAULT
    val colors = MaterialTheme.colorScheme
    val orderShapes = ButtonDefaults.shapes(
        shape = MaterialTheme.shapes.large,
        pressedShape = ButtonDefaults.mediumPressedShape,
    )
    val orderContainerColor by animateColorAsState(
        targetValue = if (ascending) colors.primaryContainer else colors.tertiaryContainer,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "Sort order background",
    )
    val directionContentColor by animateColorAsState(
        targetValue = if (ascending) colors.onPrimaryContainer else colors.onTertiaryContainer,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "Sort order content",
    )
    val orderContentColor = if (hasDirection) {
        directionContentColor
    } else {
        colors.onSurfaceVariant
    }
    val arrowRotation by animateFloatAsState(
        targetValue = if (hasDirection && ascending) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "Sort order arrow",
    )
    FilledTonalButton(
        onClick = {
            onOrderChange(if (ascending) Sort.Order.DESCENDING else Sort.Order.ASCENDING)
        },
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusRing(shape = orderShapes.shape)
            .graphicsLayer { alpha = if (hasDirection) 1f else 0.72f },
        enabled = hasDirection,
        shapes = orderShapes,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = orderContainerColor,
            contentColor = orderContentColor,
            disabledContainerColor = colors.surfaceContainerHigh,
            disabledContentColor = orderContentColor,
        ),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        orderContentColor.copy(alpha = if (hasDirection) 0.16f else 0.10f),
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = NextIcons.ArrowDownward,
                    contentDescription = null,
                    modifier = Modifier.graphicsLayer { rotationZ = arrowRotation },
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.sort_order),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 16.sp,
                        letterSpacing = 0.1.sp,
                    ),
                    color = orderContentColor.copy(alpha = 0.82f),
                )
                Text(
                    text = stringResource(
                        when {
                            !hasDirection -> R.string.original_order
                            ascending -> R.string.ascending
                            else -> R.string.descending
                        },
                    ),
                    style = MaterialTheme.typography.titleMediumEmphasized.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
    }
    Spacer(modifier = Modifier.height(14.dp))
    QuickSettingsChoiceList(
        options = sortOptions,
        selectedOption = sort.by,
        onSelect = onSortByChange,
    ) { by ->
        when (by) {
            Sort.By.DEFAULT -> R.string.default_order
            Sort.By.TITLE -> titleLabel
            Sort.By.LENGTH -> R.string.duration
            Sort.By.DATE -> dateLabel
            Sort.By.SIZE -> R.string.size
            Sort.By.PATH -> R.string.location
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> QuickSettingsChoiceList(
    options: List<T>,
    selectedOption: T,
    onSelect: (T) -> Unit,
    optionLabel: (T) -> Int,
) {
    val colors = MaterialTheme.colorScheme
    val optionColors = ListItemDefaults.segmentedColors(
        containerColor = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        selectedContainerColor = colors.secondaryContainer,
        selectedContentColor = colors.onSecondaryContainer,
    )
    Column(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, option ->
            val selected = selectedOption == option
            NextSegmentedListItem(
                modifier = Modifier.semantics { role = Role.RadioButton },
                selected = selected,
                isFirstItem = index == 0,
                isLastItem = index == options.lastIndex,
                colors = optionColors,
                contentPadding = PaddingValues(
                    horizontal = 20.dp,
                    vertical = 12.dp,
                ),
                trailingContent = {
                    RadioButton(
                        selected = selected,
                        onClick = null,
                    )
                },
                onClick = { onSelect(option) },
                content = { Text(text = stringResource(optionLabel(option))) },
            )
        }
    }
}

@Composable
internal fun SortSheetHeading() {
    QuickSettingsSectionTitle(
        text = stringResource(R.string.sort_by),
        topPadding = 0.dp,
    )
}

@Composable
fun QuickSettingsSectionTitle(text: String, topPadding: Dp = 24.dp, bottomPadding: Dp = 8.dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .padding(
                top = topPadding,
                bottom = bottomPadding,
            )
            .semantics { heading() },
    )
}
