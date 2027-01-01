package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.domain.MediaHolder
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionBottomSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionFirstTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.MediaListItemSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.RestorableFocusState
import dev.anilbeesetti.nextplayer.core.ui.components.rememberRestorableFocusState
import dev.anilbeesetti.nextplayer.core.ui.components.restorableFocusGroup
import dev.anilbeesetti.nextplayer.core.ui.components.restorableFocusItem
import dev.anilbeesetti.nextplayer.core.ui.extensions.plus
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionManager
import dev.anilbeesetti.nextplayer.feature.videopicker.state.rememberSelectionManager
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedFolder
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedVideo

private const val FOLDER_HEADER = "folder-header"
private const val FOLDER_GAP = "folder-gap"
private const val VIDEO_HEADER = "video-header"

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class,
    ExperimentalPermissionsApi::class,
)
@Composable
fun MediaView(
    mediaHolder: MediaHolder,
    recentlyPlayedVideo: Video?,
    recentlyPlayedFolder: Folder?,
    preferences: ApplicationPreferences,
    showHeaders: Boolean = preferences.mediaViewMode == MediaViewMode.FOLDER_TREE,
    contentPadding: PaddingValues = PaddingValues(),
    selectionManager: SelectionManager = rememberSelectionManager(),
    lazyGridState: LazyGridState = rememberLazyGridState(),
    modifier: Modifier = Modifier,
    focusState: RestorableFocusState = rememberRestorableFocusState(),
    autoFocus: Boolean = true,
    showListItemBackgrounds: Boolean = false,
    onFolderClick: (String) -> Unit,
    onVideoClick: (Uri) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val dragSelection = remember(
        mediaHolder,
        selectionManager,
    ) {
        MediaDragSelection(
            items = {
                mediaHolder.folders.map { it.toSelectedFolder() } +
                    mediaHolder.videos.map { it.toSelectedVideo() }
            },
            selection = selectionManager,
        )
    }

    val context = LocalContext.current
    val isTv = remember { context.isTelevision }
    val folderMinWidth = if (isTv) 160.dp else 90.dp
    val videoMinWidth = if (isTv) 240.dp else 130.dp

    BoxWithConstraints {
        val contentHorizontalPadding = 8.dp
        val gridMode = preferences.mediaLayoutMode == MediaLayoutMode.GRID
        val gridSpacing = 2.dp
        val itemSpacing = if (gridMode) gridSpacing else MediaListItemSpacing
        val headerBottomPadding = ListSectionBottomSpacing + gridSpacing - itemSpacing
        val availableWidth = maxWidth - (contentHorizontalPadding * 2) - itemSpacing
        val folderColumns = if (gridMode) {
            (availableWidth / folderMinWidth).toInt().coerceAtLeast(1)
        } else {
            1
        }
        val videoColumns = if (gridMode) {
            (availableWidth / videoMinWidth).toInt().coerceAtLeast(1)
        } else {
            1
        }
        val showFolderHeader = showHeaders && mediaHolder.folders.isNotEmpty()
        val showVideoHeader = showHeaders && mediaHolder.videos.isNotEmpty()
        val folderGapSize = 8.dp
        val showFolderGap = preferences.mediaViewMode == MediaViewMode.FOLDER_TREE &&
            mediaHolder.folders.isNotEmpty()
        PreserveMediaGridAnchor(
            state = lazyGridState,
            folderColumns = folderColumns,
            videoColumns = videoColumns,
        ) { key ->
            val folderStart = if (showFolderHeader) 1 else 0
            val folderGap = folderStart + mediaRowCount(
                mediaHolder.folders.size,
                folderColumns,
            )
            val videoHeader = folderGap + if (showFolderGap) 1 else 0
            when (key) {
                FOLDER_HEADER -> 0.takeIf { showFolderHeader }

                FOLDER_GAP -> folderGap.takeIf { showFolderGap }

                VIDEO_HEADER -> videoHeader.takeIf { showVideoHeader }

                else -> {
                    val folderIndex = mediaHolder.folders.indexOfFirst { it.path == key }
                    if (folderIndex >= 0) {
                        folderStart + folderIndex / folderColumns
                    } else {
                        val videoIndex = mediaHolder.videos.indexOfFirst { it.uriString == key }
                        val videoStart = videoHeader + if (showVideoHeader) 1 else 0
                        videoIndex.takeIf { it >= 0 }?.let { videoStart + it / videoColumns }
                    }
                }
            }
        }

        LazyVerticalGrid(
            modifier = Modifier
                .padding(horizontal = contentHorizontalPadding)
                .then(modifier)
                .fillMaxSize()
                .then(
                    dragSelection.gestureModifier(lazyGridState) {
                        lazyGridState.layoutInfo.afterContentPadding
                    },
                )
                .restorableFocusGroup(
                    state = focusState,
                    ready =
                        autoFocus &&
                            (mediaHolder.folders.isNotEmpty() || mediaHolder.videos.isNotEmpty()),
                ),
            state = lazyGridState,
            columns = GridCells.Fixed(count = 1),
            contentPadding = contentPadding + PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(space = itemSpacing),
        ) {
            if (showFolderHeader) {
                item(key = FOLDER_HEADER) {
                    ListSectionTitle(
                        bottomPadding = headerBottomPadding,
                        modifier = Modifier.padding(top = ListSectionFirstTopSpacing),
                        text =
                            stringResource(
                                id = R.string.folders,
                            ) + " (${mediaHolder.folders.size})",
                    )
                }
            }
            mediaGridItems(
                items = mediaHolder.folders,
                columns = folderColumns,
                spacing = itemSpacing,
                itemKey = { it.path },
            ) { index, folder, cellModifier ->
                val selectionNumber by remember(selectionManager) {
                    derivedStateOf { selectionManager.selectionNumber(folder.path) }
                }
                FolderItem(
                    folder = folder,
                    isRecentlyPlayedFolder = folder.path == recentlyPlayedFolder?.path,
                    preferences = preferences,
                    showListItemBackground = showListItemBackgrounds,
                    modifier = cellModifier
                        .then(dragSelection.trackCell(folder.path))
                        .restorableFocusItem(
                            state = focusState,
                            folder.path,
                        ),
                    selectionNumber = selectionNumber,
                    isFirstItem = index == 0,
                    isLastItem = index == mediaHolder.folders.lastIndex,
                    onClick = {
                        if (selectionManager.isInSelectionMode) {
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            selectionManager.toggleFolderSelection(folder = folder)
                        } else {
                            onFolderClick(folder.path)
                        }
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        selectionManager.toggleFolderSelection(folder = folder)
                        dragSelection.arm(folder.toSelectedFolder())
                    },
                )
            }

            if (showFolderGap) {
                item(key = FOLDER_GAP) {
                    Spacer(modifier = Modifier.size(folderGapSize))
                }
            }

            if (showVideoHeader) {
                val headerTopPadding = when {
                    showFolderGap -> ListSectionTopSpacing - folderGapSize - itemSpacing * 2
                    mediaHolder.folders.isNotEmpty() -> ListSectionTopSpacing - itemSpacing
                    else -> ListSectionFirstTopSpacing
                }
                item(key = VIDEO_HEADER) {
                    ListSectionTitle(
                        bottomPadding = headerBottomPadding,
                        modifier = Modifier.padding(top = headerTopPadding),
                        text =
                            stringResource(id = R.string.videos) + " (${mediaHolder.videos.size})",
                    )
                }
            }

            mediaGridItems(
                items = mediaHolder.videos,
                columns = videoColumns,
                spacing = itemSpacing,
                itemKey = { it.uriString },
            ) { index, video, cellModifier ->
                val selectionNumber by remember(selectionManager) {
                    derivedStateOf { selectionManager.selectionNumber(video.uriString) }
                }
                VideoItem(
                    video = video,
                    preferences = preferences,
                    showListItemBackground = showListItemBackgrounds,
                    isRecentlyPlayedVideo = video.path == recentlyPlayedVideo?.path,
                    modifier = cellModifier
                        .then(dragSelection.trackCell(video.uriString))
                        .restorableFocusItem(
                            state = focusState,
                            video.uriString,
                        ),
                    isFirstItem = index == 0,
                    isLastItem = index == mediaHolder.videos.lastIndex,
                    selectionNumber = selectionNumber,
                    onClick = {
                        if (selectionManager.isInSelectionMode) {
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            selectionManager.toggleVideoSelection(video = video)
                        } else {
                            onVideoClick(video.uriString.toUri())
                        }
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        selectionManager.toggleVideoSelection(video = video)
                        dragSelection.arm(video.toSelectedVideo())
                    },
                )
            }
        }
    }
}
