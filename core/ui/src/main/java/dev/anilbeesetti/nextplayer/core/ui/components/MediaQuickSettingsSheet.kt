package dev.anilbeesetti.nextplayer.core.ui.components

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsBottomHeight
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import kotlinx.coroutines.launch

@Composable
fun MediaQuickSettingsSheet(
    layoutMode: MediaLayoutMode,
    sort: Sort,
    sortOptions: List<Sort.By>,
    onDismiss: () -> Unit,
    onChange: (MediaLayoutMode, Sort) -> Unit,
    dateLabel: Int = R.string.date,
) {
    var selectedLayout by remember { mutableStateOf(value = layoutMode) }
    var selectedSort by remember { mutableStateOf(value = sort) }

    QuickSettingsSheet(onDismiss = onDismiss) { closeSheet ->
        QuickSettingsSortSection(
            sort = selectedSort,
            onOrderChange = {
                selectedSort = selectedSort.copy(order = it)
                onChange(
                    selectedLayout,
                    selectedSort,
                )
            },
            onSortByChange = {
                selectedSort = selectedSort.copy(by = it)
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
    content: @Composable (closeSheet: () -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isClosing by remember { mutableStateOf(false) }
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
        sheetGesturesEnabled = !isClosing,
        containerColor = containerColor,
        contentWindowInsets = {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
                .union(bottomSheetHorizontalInsets())
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 24.dp,
                    end = 24.dp,
                    bottom = 16.dp,
                ),
        ) {
            content {
                if (!isClosing) {
                    isClosing = true
                    scope.launch {
                        try {
                            sheetState.hide()
                            if (!sheetState.isVisible) onDismiss()
                        } finally {
                            isClosing = false
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.safeDrawing))
        }
    }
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
    QuickSettingsSectionTitle(
        text = stringResource(R.string.sort_by),
        topPadding = 8.dp,
    )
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
        colors = quickSettingsViewColors(),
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

@Composable
fun quickSettingsViewColors() = ToggleButtonDefaults.colors(
    containerColor = MaterialTheme.colorScheme.surfaceVariant,
    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    checkedContainerColor = MaterialTheme.colorScheme.primary,
    checkedContentColor = MaterialTheme.colorScheme.onPrimary,
)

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
    val colors = MaterialTheme.colorScheme
    val orderShapes = ButtonDefaults.shapes(
        shape = MaterialTheme.shapes.large,
        pressedShape = ButtonDefaults.mediumPressedShape,
    )
    val orderColors = ButtonDefaults.filledTonalButtonColors(
        containerColor = if (ascending) colors.primaryContainer else colors.tertiaryContainer,
        contentColor = if (ascending) colors.onPrimaryContainer else colors.onTertiaryContainer,
    )
    val arrowRotation by animateFloatAsState(
        targetValue = if (ascending) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "Sort order arrow",
    )
    FilledTonalButton(
        onClick = {
            onOrderChange(if (ascending) Sort.Order.DESCENDING else Sort.Order.ASCENDING)
        },
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusRing(shape = orderShapes.shape),
        shapes = orderShapes,
        colors = orderColors,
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
                        orderColors.contentColor.copy(alpha = 0.16f),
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
                    style = MaterialTheme.typography.labelLarge,
                    color = orderColors.contentColor.copy(alpha = 0.82f),
                )
                Text(
                    text = stringResource(
                        if (ascending) R.string.ascending else R.string.descending,
                    ),
                    style = MaterialTheme.typography.titleMediumEmphasized,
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
            Sort.By.TITLE -> titleLabel to NextIcons.Title
            Sort.By.LENGTH -> R.string.duration to NextIcons.Length
            Sort.By.DATE -> dateLabel to NextIcons.Calendar
            Sort.By.SIZE -> R.string.size to NextIcons.Size
            Sort.By.PATH -> R.string.location to NextIcons.Location
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> QuickSettingsChoiceList(
    options: List<T>,
    selectedOption: T,
    onSelect: (T) -> Unit,
    optionDetails: (T) -> Pair<Int, ImageVector>,
) {
    val colors = MaterialTheme.colorScheme
    val optionColors = ListItemDefaults.segmentedColors(
        containerColor = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
        selectedContainerColor = colors.secondaryContainer,
        selectedContentColor = colors.onSecondaryContainer,
        selectedLeadingContentColor = colors.onSecondaryContainer,
    )
    Column(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, option ->
            val selected = selectedOption == option
            val (label, icon) = optionDetails(option)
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
                leadingContent = {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                    )
                },
                trailingContent = {
                    RadioButton(
                        selected = selected,
                        onClick = null,
                    )
                },
                onClick = { onSelect(option) },
                content = { Text(text = stringResource(label)) },
            )
        }
    }
}

@Composable
fun QuickSettingsSectionTitle(text: String, topPadding: Dp = 24.dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .padding(
                top = topPadding,
                bottom = 8.dp,
            )
            .semantics { heading() },
    )
}
