package dev.anilbeesetti.nextplayer.core.media.sync

import android.net.Uri
import android.webkit.MimeTypeMap
import dev.anilbeesetti.nextplayer.core.media.services.MediaVideo
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class FinishedVideoFilesTest {

    private val watched = mutableMapOf<String, (String) -> Unit>()
    private val watch = { folder: String, onFileFinished: (String) -> Unit ->
        watched[folder] = onFileFinished
        AutoCloseable { watched.remove(folder) }
    }

    @Before
    fun setUp() {
        shadowOf(MimeTypeMap.getSingleton()).addExtensionMimeTypeMapping(
            "mp4",
            "video/mp4",
        )
    }

    @Test
    fun emitsOnlyFinishedVideoFiles() = runTest {
        val finished = mutableListOf<String>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            finishedVideoFiles(
                MutableStateFlow(setOf("/videos")),
                watch,
            ).collect { finished += it }
        }

        listOf(
            "upload.MP4",
            "notes.txt",
            ".pending-upload.mp4",
            "noextension",
        ).forEach {
            watched.getValue("/videos")(it)
        }

        assertEquals(
            listOf(
                File(
                    "/videos",
                    "upload.MP4",
                ).path,
            ),
            finished,
        )
        job.cancelAndJoin()
    }

    @Test
    fun outdatedVideosAreThoseWhoseSizeDiffersOnDisk() = runTest {
        val current = video(indexedSize = 3)
        val grown = video(indexedSize = 1)

        assertEquals(
            listOf(grown.path),
            outdatedVideoPaths(
                listOf(
                    current,
                    grown,
                ),
            ),
        )
    }

    private fun video(indexedSize: Long): MediaVideo {
        val file = File.createTempFile(
            "upload",
            ".mp4",
        ).apply {
            deleteOnExit()
            writeText("abc")
        }
        return MediaVideo(
            id = indexedSize,
            uri = Uri.fromFile(file),
            size = indexedSize,
            width = 0,
            height = 0,
            path = file.path,
            title = file.name,
            parentPath = file.parent.orEmpty(),
            duration = 0,
            displayName = file.name,
            dateModified = 0,
            dateAdded = 0,
        )
    }

    @Test
    fun watchesExactlyTheCurrentFolders() = runTest {
        val folders = MutableStateFlow(
            setOf(
                "/a",
                "/b",
            ),
        )
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            finishedVideoFiles(
                folders,
                watch,
            ).collect {}
        }

        folders.value = setOf(
            "/b",
            "/c",
        )
        assertEquals(
            setOf(
                "/b",
                "/c",
            ),
            watched.keys,
        )

        job.cancelAndJoin()
        assertEquals(
            emptySet<String>(),
            watched.keys,
        )
    }
}
