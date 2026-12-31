package dev.anilbeesetti.nextplayer.navigation

import android.content.Context
import androidx.core.content.edit
import androidx.navigation3.runtime.NavKey
import dev.anilbeesetti.nextplayer.feature.videopicker.navigation.MediaPickerRoute
import java.io.File

/**
 * Remembers which folders are open in the media tab, so that the next start shows the same one.
 * The saved instance state does not survive closing the app.
 */
internal class LastFolders(context: Context) {
    // Read while composing the first frame, so this cannot use the asynchronous data store.
    private val preferences = context.getSharedPreferences(
        "last_folders",
        Context.MODE_PRIVATE,
    )

    /** The media tab's back stack: the root followed by the folders that were open. */
    fun backStack(): Array<NavKey> {
        val folders = preferences.getString(
            KEY,
            null,
        ).orEmpty()
            .split(SEPARATOR)
            // A folder may have been deleted or renamed since.
            .filter { File(it).isDirectory }
        return (listOf(MediaPickerRoute()) + folders.map { MediaPickerRoute(it) }).toTypedArray()
    }

    fun save(backStack: List<NavKey>) {
        val folders = backStack.mapNotNull { (it as? MediaPickerRoute)?.folderId }
        preferences.edit {
            putString(
                KEY,
                folders.joinToString(SEPARATOR),
            )
        }
    }

    private companion object {
        const val KEY = "open_folders"
        const val SEPARATOR = "\n"
    }
}
