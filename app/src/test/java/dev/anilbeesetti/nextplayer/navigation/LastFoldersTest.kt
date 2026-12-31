package dev.anilbeesetti.nextplayer.navigation

import dev.anilbeesetti.nextplayer.feature.videopicker.navigation.MediaPickerRoute
import dev.anilbeesetti.nextplayer.feature.videopicker.navigation.SearchRoute
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    application = android.app.Application::class,
)
class LastFoldersTest {
    private val context = RuntimeEnvironment.getApplication()

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun openFoldersComeBackInOrder() {
        assertEquals(
            listOf(MediaPickerRoute()),
            LastFolders(context).backStack().toList(),
        )

        val movies = temporaryFolder.newFolder("Movies")
        val series = temporaryFolder.newFolder(
            "Movies",
            "My Series",
        )
        val stack = listOf(
            MediaPickerRoute(),
            MediaPickerRoute(movies.path),
            SearchRoute,
            MediaPickerRoute(series.path),
        )
        LastFolders(context).save(stack)

        assertEquals(
            listOf(
                stack[0],
                stack[1],
                stack[3],
            ),
            LastFolders(context).backStack().toList(),
        )

        series.delete()
        assertEquals(
            listOf(
                stack[0],
                stack[1],
            ),
            LastFolders(context).backStack().toList(),
        )

        LastFolders(context).save(listOf(MediaPickerRoute()))
        assertEquals(
            listOf(MediaPickerRoute()),
            LastFolders(context).backStack().toList(),
        )
    }
}
