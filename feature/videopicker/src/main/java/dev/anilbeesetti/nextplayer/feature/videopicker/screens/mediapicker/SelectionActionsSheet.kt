package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import android.content.ContentResolver
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextModalBottomSheet
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.bottomSheetHorizontalInsets
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.SelectionBarAction
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem
import kotlinx.coroutines.launch

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
internal fun SelectionActionsSheet(
    selection: Set<SelectionItem>,
    showThumbnails: Boolean,
    onDismiss: () -> Unit,
    showRenameAction: Boolean,
    showInfoAction: Boolean,
    showHideAction: Boolean,
    isLiked: Boolean,
    onLikeChange: ((Boolean) -> Unit)?,
    onPlayAction: () -> Unit,
    onAddToPlaylistAction: () -> Unit,
    onRenameAction: () -> Unit,
    onShareAction: () -> Unit,
    onCopyAction: () -> Unit,
    onMoveAction: () -> Unit,
    onInfoAction: () -> Unit,
    onHideAction: () -> Unit,
    onDeleteAction: () -> Unit,
) {
    val actions = buildList {
        add(
            SelectionBarAction(
                label = R.string.add_to_playlist,
                icon = NextIcons.PlaylistAdd,
                onClick = onAddToPlaylistAction,
            ),
        )
        if (showInfoAction) {
            add(
                SelectionBarAction(
                    label = R.string.info,
                    icon = NextIcons.Info,
                    onClick = onInfoAction,
                ),
            )
        }
        add(
            SelectionBarAction(
                label = R.string.copy,
                icon = NextIcons.Copy,
                onClick = onCopyAction,
            ),
        )
        add(
            SelectionBarAction(
                label = R.string.move,
                icon = NextIcons.Move,
                onClick = onMoveAction,
            ),
        )
        if (showHideAction) {
            add(
                SelectionBarAction(
                    label = R.string.hide,
                    icon = NextIcons.HideSource,
                    onClick = onHideAction,
                ),
            )
        }
        add(
            SelectionBarAction(
                label = R.string.delete,
                icon = NextIcons.Delete,
                onClick = onDeleteAction,
            ),
        )
    }
    SelectionActionsSheet(
        selection = selection,
        showThumbnails = showThumbnails,
        onDismiss = onDismiss,
        actions = actions,
        onPlayAction = onPlayAction,
        isLiked = isLiked,
        onLikeChange = onLikeChange,
        onShareAction = onShareAction,
        onRenameAction = onRenameAction.takeIf { showRenameAction },
    )
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
internal fun SelectionActionsSheet(
    selection: Set<SelectionItem>,
    showThumbnails: Boolean,
    onDismiss: () -> Unit,
    actions: List<SelectionBarAction>,
    onPlayAction: () -> Unit,
    isLiked: Boolean = false,
    onLikeChange: ((Boolean) -> Unit)? = null,
    onShareAction: (() -> Unit)? = null,
    onRenameAction: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var applyingAction by remember { mutableStateOf(false) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(
            SheetValue.Hidden,
            SheetValue.Expanded,
        ),
    )
    fun runAction(action: () -> Unit) {
        if (applyingAction) return
        applyingAction = true
        scope.launch {
            try {
                sheetState.hide()
                onDismiss()
                action()
            } finally {
                applyingAction = false
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    val quickActionHeight = 64.dp
    val playShapes = ButtonDefaults.shapesFor(quickActionHeight).copy(shape = CircleShape)
    val actionIconShapes = IconButtonDefaults.shapes(
        shape = CircleShape,
        pressedShape = IconButtonDefaults.largePressedShape,
    )
    val renameShapes = IconButtonDefaults.shapes()
    val (deleteActions, otherActions) = actions.partition { it.label == R.string.delete }
    val includesFolders = selection.any { it is SelectionItem.Folder }
    val playsMultiple = selection.size > 1 || selection.firstOrNull() is SelectionItem.Folder
    NextModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.statusBarsPadding(),
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        contentWindowInsets = {
            BottomSheetDefaults.modalWindowInsets.union(bottomSheetHorizontalInsets())
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SelectedMediaPreview(
                    items = selection.take(3),
                    showThumbnails = showThumbnails,
                )
                Text(
                    text = pluralStringResource(
                        if (includesFolders) {
                            R.plurals.selection_item_count
                        } else {
                            R.plurals.selection_video_count
                        },
                        selection.size,
                        selection.size,
                    ),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
                if (onRenameAction != null) {
                    FilledTonalIconButton(
                        onClick = { runAction(onRenameAction) },
                        enabled = !applyingAction,
                        modifier = Modifier.tvFocusRing(shape = renameShapes.shape),
                        shapes = renameShapes,
                    ) {
                        Icon(
                            imageVector = NextIcons.Edit,
                            contentDescription = stringResource(R.string.rename),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = { runAction(onPlayAction) },
                    enabled = !applyingAction,
                    modifier = Modifier
                        .weight(2f)
                        .heightIn(min = quickActionHeight)
                        .tvFocusRing(shape = playShapes.shape),
                    shapes = playShapes,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = NextIcons.Play,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (playsMultiple) R.string.play_all else R.string.play,
                        ),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }
                if (onLikeChange != null) {
                    LikeButton(
                        isLiked = isLiked,
                        onClick = {
                            if (includesFolders) {
                                runAction { onLikeChange(true) }
                            } else {
                                onLikeChange(!isLiked)
                            }
                        },
                        enabled = !applyingAction,
                        modifier = Modifier.weight(1f).height(quickActionHeight),
                    )
                }
                if (onShareAction != null) {
                    FilledTonalIconButton(
                        onClick = { runAction(onShareAction) },
                        enabled = !applyingAction,
                        modifier = Modifier
                            .weight(1f)
                            .height(quickActionHeight)
                            .tvFocusRing(shape = actionIconShapes.shape),
                        shapes = actionIconShapes,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = colors.secondaryContainer,
                            contentColor = colors.onSecondaryContainer,
                        ),
                    ) {
                        Icon(
                            imageVector = NextIcons.Share,
                            contentDescription = stringResource(R.string.share),
                        )
                    }
                }
            }
            if (otherActions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    otherActions.forEachIndexed { index, action ->
                        SelectionActionRow(
                            action = action,
                            isFirstItem = index == 0,
                            isLastItem = index == otherActions.lastIndex,
                            enabled = !applyingAction,
                            onClick = { runAction(action.onClick) },
                        )
                    }
                }
            }
            deleteActions.forEach { action ->
                SelectionActionRow(
                    action = action,
                    isFirstItem = true,
                    isLastItem = true,
                    enabled = !applyingAction,
                    destructive = true,
                    onClick = { runAction(action.onClick) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SelectionActionRow(
    action: SelectionBarAction,
    isFirstItem: Boolean,
    isLastItem: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    NextSegmentedListItem(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        enabled = enabled,
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        colors = ListItemDefaults.segmentedColors(
            containerColor = colors.surfaceContainer,
            contentColor = if (destructive) colors.error else colors.onSurface,
            leadingContentColor = if (destructive) colors.error else colors.onSurfaceVariant,
        ),
        leadingContent = {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
            )
        },
        content = { Text(text = stringResource(action.label)) },
        onClick = onClick,
    )
}

@Composable
private fun LikeButton(
    isLiked: Boolean,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val transition = updateTransition(
        targetState = isLiked,
        label = "Like button",
    )
    val radius by transition.animateDp(
        transitionSpec = { tween(300) },
        label = "Corner radius",
    ) { if (it) 26.dp else 36.dp }
    val containerColor by transition.animateColor(
        transitionSpec = { tween(300) },
        label = "Container color",
    ) { if (it) colors.primary else colors.surfaceVariant }
    val contentColor by transition.animateColor(
        transitionSpec = { tween(300) },
        label = "Icon color",
    ) { if (it) colors.onPrimary else colors.onSurfaceVariant }
    val shape = RoundedCornerShape(radius)
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.tvFocusRing(shape = shape),
        shape = shape,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Icon(
            imageVector = if (isLiked) NextIcons.Favorite else NextIcons.FavoriteOutline,
            contentDescription = stringResource(
                if (isLiked) R.string.unlike_video else R.string.like_video,
            ),
            modifier = Modifier.size(32.dp),
        )
    }
}

@Composable
private fun SelectedMediaPreview(items: List<SelectionItem>, showThumbnails: Boolean) {
    val tileSize = 52.dp
    val step = 24.dp
    val shape = CircleShape
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.size(
            width = tileSize + step * items.lastIndex,
            height = tileSize,
        ),
    ) {
        for (index in items.indices.reversed()) {
            val item = items[index]
            Box(
                modifier = Modifier
                    .offset(x = step * index)
                    .size(tileSize)
                    .clip(shape)
                    .background(colors.surfaceContainerHighest)
                    .border(
                        width = 2.dp,
                        color = colors.surfaceContainerLow,
                        shape = shape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when (item) {
                        is SelectionItem.Folder -> NextIcons.Folder
                        is SelectionItem.Video -> NextIcons.Video
                    },
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                )
                if (showThumbnails && item is SelectionItem.Video) {
                    val uri = item.uriString.toUri().normalizeScheme()
                    if (uri.scheme == ContentResolver.SCHEME_CONTENT ||
                        uri.scheme == ContentResolver.SCHEME_FILE
                    ) {
                        AsyncImage(
                            model = uri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().padding(
                                2.dp,
                            ).clip(shape),
                        )
                    }
                }
            }
        }
    }
}
