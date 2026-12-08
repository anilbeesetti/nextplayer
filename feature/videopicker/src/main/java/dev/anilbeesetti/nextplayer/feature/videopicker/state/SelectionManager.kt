package dev.anilbeesetti.nextplayer.feature.videopicker.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.Video
import java.io.Serializable

@Composable
fun rememberSelectionManager(): SelectionManager =
    rememberSaveable(saver = SelectionManager.Saver) { SelectionManager() }

@Stable
class SelectionManager(
    initialSelectionItems: Set<SelectionItem> = emptySet(),
    initialIsInSelectionMode: Boolean = false,
) {
    var selectionItems: Set<SelectionItem> by mutableStateOf(value = initialSelectionItems)
        private set

    var isInSelectionMode: Boolean by mutableStateOf(value = initialIsInSelectionMode)
        private set

    val isSingleVideoSelected: Boolean by derivedStateOf {
        selectionItems.size == 1 &&
            selectionItems.first() is SelectionItem.Video
    }

    fun toggleFolderSelection(folder: Folder) {
        val selectedFolder = selectionItems.find { it.id == folder.path }
        selectionItems = if (selectedFolder != null) {
            selectionItems - selectedFolder
        } else {
            selectionItems + folder.toSelectedFolder()
        }
        if (selectionItems.isNotEmpty()) {
            enterSelectionMode()
        } else {
            exitSelectionMode()
        }
    }

    fun toggleVideoSelection(video: Video) {
        val selectedVideo = selectionItems.find { it.id == video.uriString }
        selectionItems = if (selectedVideo != null) {
            selectionItems - selectedVideo
        } else {
            selectionItems + video.toSelectedVideo()
        }
        if (selectionItems.isNotEmpty()) {
            enterSelectionMode()
        } else {
            exitSelectionMode()
        }
    }

    fun selectFolder(folder: Folder) {
        enterSelectionMode()
        selectionItems = selectionItems + folder.toSelectedFolder()
    }

    fun selectVideo(video: Video) {
        enterSelectionMode()
        selectionItems = selectionItems + video.toSelectedVideo()
    }

    fun selectAll(videos: List<Video>, folders: List<Folder> = emptyList()) {
        val selected = selectionItems.associateByTo(
            LinkedHashMap(),
            SelectionItem::id,
        )
        folders.forEach { folder ->
            if (folder.path !in selected) selected[folder.path] = folder.toSelectedFolder()
        }
        videos.forEach { video ->
            if (video.uriString !in selected) selected[video.uriString] = video.toSelectedVideo()
        }
        setDragSelection(selected.values.toSet())
    }

    fun retainSelection(predicate: (SelectionItem) -> Boolean) {
        if (selectionItems.isEmpty()) return
        selectionItems = selectionItems.filterTo(
            mutableSetOf(),
            predicate,
        )
        if (selectionItems.isEmpty()) exitSelectionMode()
    }

    internal fun setDragSelection(items: Set<SelectionItem>) {
        selectionItems = items
        isInSelectionMode = items.isNotEmpty()
    }

    fun clearSelection() {
        selectionItems = emptySet()
    }

    fun enterSelectionMode() {
        isInSelectionMode = true
    }

    fun exitSelectionMode() {
        isInSelectionMode = false
        selectionItems = emptySet()
    }

    private val selectionNumbers by derivedStateOf {
        buildMap {
            selectionItems.forEachIndexed { index, item ->
                put(
                    item.id,
                    index + 1,
                )
            }
        }
    }

    fun selectionNumber(id: String): Int? = selectionNumbers[id]

    companion object {
        @Suppress("UNCHECKED_CAST")
        val Saver = Saver<SelectionManager, Map<String, Any>>(
            save = {
                mapOf(
                    "selectionItems" to it.selectionItems,
                    "isInSelectionMode" to it.isInSelectionMode,
                )
            },
            restore = {
                SelectionManager(
                    initialSelectionItems =
                        (it["selectionItems"] as? Set<SelectionItem>) ?: emptySet(),
                    initialIsInSelectionMode = it["isInSelectionMode"] as? Boolean ?: false,
                )
            },
        )
    }
}

sealed interface SelectionItem : Serializable {
    @Stable
    data class Folder(override val name: String, val path: String) : SelectionItem {
        override val id: String = path
    }

    @Stable
    data class Video(override val name: String, val uriString: String, val path: String) :
        SelectionItem {
        override val id: String = uriString
    }

    val id: String
    val name: String
}

fun Folder.toSelectedFolder() = SelectionItem.Folder(
    name = name,
    path = path,
)

fun Video.toSelectedVideo() = SelectionItem.Video(
    name = displayName,
    uriString = uriString,
    path = path,
)
