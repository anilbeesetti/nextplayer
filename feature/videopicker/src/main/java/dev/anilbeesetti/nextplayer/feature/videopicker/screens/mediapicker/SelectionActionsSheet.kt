package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.core.net.toUri
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionActionsSheet
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionPreviewItem
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem

@Composable
internal fun SelectionActionsSheet(
    selection: Set<SelectionItem>,
    showThumbnails: Boolean,
    onDismiss: () -> Unit,
    showRenameAction: Boolean,
    showInfoAction: Boolean,
    showHideAction: Boolean,
    isLiked: Boolean,
    likeEnabled: Boolean,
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
                destructive = true,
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
        likeEnabled = likeEnabled,
        onLikeChange = onLikeChange,
        onShareAction = onShareAction,
        onRenameAction = onRenameAction.takeIf { showRenameAction },
    )
}

@Composable
fun SelectionActionsSheet(
    selection: Set<SelectionItem>,
    showThumbnails: Boolean,
    onDismiss: () -> Unit,
    actions: List<SelectionBarAction>,
    onPlayAction: (() -> Unit)? = null,
    isLiked: Boolean = false,
    likeEnabled: Boolean = true,
    onLikeChange: ((Boolean) -> Unit)? = null,
    onShareAction: (() -> Unit)? = null,
    onRenameAction: (() -> Unit)? = null,
) {
    val includesFolders = selection.any { it is SelectionItem.Folder }
    SelectionActionsSheet(
        title = pluralStringResource(
            if (includesFolders) {
                R.plurals.selection_item_count
            } else {
                R.plurals.selection_video_count
            },
            selection.size,
            selection.size,
        ),
        previewItems = selection.take(3).map { item ->
            when (item) {
                is SelectionItem.Folder -> SelectionPreviewItem(icon = NextIcons.Folder)

                is SelectionItem.Video -> SelectionPreviewItem(
                    icon = NextIcons.Video,
                    thumbnail = item.uriString.takeIf { showThumbnails }?.toUri(),
                )
            }
        },
        onDismiss = onDismiss,
        actions = actions,
        onPlayAction = onPlayAction,
        playLabel = if (selection.size > 1 || includesFolders) R.string.play_all else R.string.play,
        isLiked = isLiked,
        likeEnabled = likeEnabled,
        onLikeChange = onLikeChange,
        onShareAction = onShareAction,
        onRenameAction = onRenameAction,
    )
}
