package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem

data class FolderSelectionLikes(
    val selection: Set<SelectionItem>,
    val videoUris: Set<String>,
    val isLiked: Boolean,
)

internal fun resolveFolderSelectionLikes(
    selection: Set<SelectionItem>,
    videos: List<Video>,
    preferences: ApplicationPreferences,
): FolderSelectionLikes {
    val folderPaths = selection.filterIsInstance<SelectionItem.Folder>()
        .mapTo(
            hashSetOf(),
            SelectionItem.Folder::path,
        )
    val explicitUris = selection.filterIsInstance<SelectionItem.Video>()
        .mapTo(
            hashSetOf(),
            SelectionItem.Video::uriString,
        )
    val excludedFolders = preferences.excludeFolders.toHashSet()
    val includeDescendants = preferences.mediaViewMode != MediaViewMode.FOLDERS
    val selectedVideos = videos.filter { video ->
        video.uriString in explicitUris ||
            (
                video.parentPath !in excludedFolders &&
                    if (includeDescendants) {
                        video.parentPath.isInSelectedFolder(folderPaths)
                    } else {
                        video.parentPath in folderPaths
                    }
                )
    }
    return FolderSelectionLikes(
        selection = selection,
        videoUris = selectedVideos.mapTo(
            linkedSetOf(),
            Video::uriString,
        ),
        isLiked = selectedVideos.isNotEmpty() && selectedVideos.all { it.likedAt != null },
    )
}

private fun String.isInSelectedFolder(folderPaths: Set<String>): Boolean {
    var path = this
    while (path.isNotEmpty()) {
        if (path in folderPaths) return true
        path = path.substringBeforeLast(
            '/',
            missingDelimiterValue = "",
        )
    }
    return false
}
