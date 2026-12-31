package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderSelectionLikesTest {
    private val movies = SelectionItem.Folder(
        "Movies",
        "/Movies",
    )
    private val directVideo = video(
        "/Movies",
        liked = true,
    )
    private val nestedVideo = video(
        "/Movies/Series",
        liked = false,
    )
    private val unrelatedVideo = video(
        "/Movies2",
        liked = false,
    )

    @Test
    fun foldersModeOnlyCountsVideosDirectlyInTheFolder() {
        val likes = resolveFolderSelectionLikes(
            selection = setOf(movies),
            videos = listOf(
                directVideo,
                nestedVideo,
                unrelatedVideo,
            ),
            preferences = ApplicationPreferences(mediaViewMode = MediaViewMode.FOLDERS),
        )

        assertEquals(
            setOf(directVideo.uriString),
            likes.videoUris,
        )
        assertTrue(likes.isLiked)
    }

    @Test
    fun treeModeCountsDescendantsWithMatchingPathSegments() {
        val preferences = ApplicationPreferences(mediaViewMode = MediaViewMode.FOLDER_TREE)
        val selection = setOf(
            movies,
            SelectionItem.Folder(
                "Series",
                "/Movies/Series",
            ),
            nestedVideo.toSelectedVideo(),
        )
        val partialLikes = resolveFolderSelectionLikes(
            selection = selection,
            videos = listOf(
                directVideo,
                nestedVideo,
                unrelatedVideo,
            ),
            preferences = preferences,
        )
        val allLiked = resolveFolderSelectionLikes(
            selection = selection,
            videos = listOf(
                directVideo,
                nestedVideo.copy(likedAt = 1L),
                unrelatedVideo,
            ),
            preferences = preferences,
        )

        assertEquals(
            setOf(
                directVideo.uriString,
                nestedVideo.uriString,
            ),
            partialLikes.videoUris,
        )
        assertFalse(partialLikes.isLiked)
        assertEquals(
            partialLikes.videoUris,
            allLiked.videoUris,
        )
        assertTrue(allLiked.isLiked)
    }

    @Test
    fun treeModeCountsFoldersWithOnlyDescendantVideos() {
        val likes = resolveFolderSelectionLikes(
            selection = setOf(movies),
            videos = listOf(nestedVideo.copy(likedAt = 1L)),
            preferences = ApplicationPreferences(mediaViewMode = MediaViewMode.FOLDER_TREE),
        )

        assertEquals(
            setOf(nestedVideo.uriString),
            likes.videoUris,
        )
        assertTrue(likes.isLiked)
    }

    @Test
    fun excludedVideosDoNotMakeAFolderAppearLikedWhenItHasNoVideos() {
        val likes = resolveFolderSelectionLikes(
            selection = setOf(movies),
            videos = listOf(nestedVideo.copy(likedAt = 1L)),
            preferences = ApplicationPreferences(
                mediaViewMode = MediaViewMode.FOLDER_TREE,
                excludeFolders = listOf(nestedVideo.parentPath),
            ),
        )

        assertTrue(likes.videoUris.isEmpty())
        assertFalse(likes.isLiked)
    }

    private fun video(parentPath: String, liked: Boolean) = Video.sample.copy(
        uriString = "content://videos$parentPath",
        path = "$parentPath/video.mp4",
        parentPath = parentPath,
        likedAt = 1L.takeIf { liked },
    )
}
