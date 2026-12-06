package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.graphics.Rect
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.net.toUri
import androidx.core.view.DisplayCutoutCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.domain.MediaHolder
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.LocalTopLevelFabSetter
import dev.anilbeesetti.nextplayer.core.ui.components.TopLevelFabState
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class MediaPickerScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Config(qualifiers = "land")
    fun landscapeCutoutIsAppliedOnlyOnceOnEitherSideOfTheMediaGrid() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        val videos = (1L..3L).map { index ->
            Video.sample.copy(
                id = index,
                uriString = "content://media/external/video/media/$index",
                nameWithExtension = "Cutout sample $index.mp4",
            )
        }

        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = MediaPickerUiState(
                        folderName = "Movies",
                        preferences = ApplicationPreferences(
                            mediaLayoutMode = MediaLayoutMode.GRID,
                        ),
                        mediaDataState = DataState.Success(
                            MediaHolder(
                                videos = videos,
                                folders = emptyList(),
                            ),
                        ),
                    ),
                )
            }
        }

        val first = composeRule.onNodeWithText(videos.first().displayName)
        val cards = composeRule.onAllNodesWithText(
            "Cutout sample",
            substring = true,
        )
        val start = first.fetchSemanticsNode().boundsInRoot.left
        val end = cards.fetchSemanticsNodes().maxOf { it.boundsInRoot.right }
        val cutoutWidth = 40
        for ((left, right) in listOf(
            cutoutWidth to 0,
            0 to cutoutWidth,
        )) {
            composeRule.runOnIdle {
                val content = composeRule.activity.findViewById<View>(android.R.id.content)
                val cutout = DisplayCutoutCompat(
                    Rect(
                        left,
                        0,
                        right,
                        0,
                    ),
                    emptyList(),
                )
                ViewCompat.dispatchApplyWindowInsets(
                    content,
                    WindowInsetsCompat.Builder()
                        .setDisplayCutout(cutout)
                        .setInsets(
                            WindowInsetsCompat.Type.displayCutout(),
                            Insets.of(
                                left,
                                0,
                                right,
                                0,
                            ),
                        )
                        .build(),
                )
            }

            assertEquals(
                start + left,
                first.fetchSemanticsNode().boundsInRoot.left,
                1f,
            )
            assertEquals(
                end - right,
                cards.fetchSemanticsNodes().maxOf { it.boundsInRoot.right },
                1f,
            )
        }
    }

    @Test
    fun creatingPlaylistFromSelectionShowsAutoCollageLabel() {
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistTargetSheet(
                    playlists = emptyList(),
                    state = AddToPlaylistState(
                        isVisible = true,
                        hasVideos = true,
                        playlistVideos = listOf(Video.sample),
                        initialVideoUris = listOf(Video.sample.uriString),
                    ),
                    onDismissRequest = {},
                    onPlaylistSelected = {},
                    onCreatePlaylist = { _, _, _ -> },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Create new playlist").performClick()
        composeRule.onNodeWithText("Playlist name").assertIsDisplayed()
        composeRule.onNodeWithText("Auto-generated collage").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w840dp-h400dp-land")
    fun centeredPlaylistSheetPadsOnlyCutoutsThatReachItsContent() {
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistTargetSheet(
                    playlists = emptyList(),
                    state = AddToPlaylistState(
                        isVisible = true,
                        hasVideos = true,
                    ),
                    onDismissRequest = {},
                    onPlaylistSelected = {},
                    onCreatePlaylist = { _, _, _ -> },
                )
            }
        }

        val search = composeRule.onNode(hasText("Search playlists") and hasSetTextAction())
        val original = search.fetchSemanticsNode().boundsInRoot
        val containedCutout = with(composeRule.density) { 40.dp.roundToPx() }
        val overlappingCutout = with(composeRule.density) { 140.dp.roundToPx() }
        val overlap = with(composeRule.density) { 40.dp.roundToPx() }
        for ((left, right, expectedLeft, expectedRight) in listOf(
            listOf(
                containedCutout,
                0,
                0,
                0,
            ),
            listOf(
                0,
                containedCutout,
                0,
                0,
            ),
            listOf(
                overlappingCutout,
                0,
                overlap,
                0,
            ),
            listOf(
                0,
                overlappingCutout,
                0,
                overlap,
            ),
        )) {
            composeRule.runOnIdle {
                val content = ShadowDialog.getLatestDialog().findViewById<View>(
                    android.R.id.content,
                )
                val cutout = DisplayCutoutCompat(
                    Rect(
                        left,
                        0,
                        right,
                        0,
                    ),
                    emptyList(),
                )
                ViewCompat.dispatchApplyWindowInsets(
                    content,
                    WindowInsetsCompat.Builder()
                        .setDisplayCutout(cutout)
                        .setInsets(
                            WindowInsetsCompat.Type.displayCutout(),
                            Insets.of(
                                left,
                                0,
                                right,
                                0,
                            ),
                        )
                        .build(),
                )
            }
            val bounds = search.fetchSemanticsNode().boundsInRoot
            assertEquals(
                original.left + expectedLeft,
                bounds.left,
                1f,
            )
            assertEquals(
                original.right - expectedRight,
                bounds.right,
                1f,
            )
        }
    }

    @Test
    fun rootResumeButtonUsesAutomaticPlaylistInEveryViewMode() {
        assertResumeButtonUsesAutomaticPlaylist(folderName = null)
    }

    @Test
    fun folderResumeButtonUsesAutomaticPlaylistInEveryViewMode() {
        assertResumeButtonUsesAutomaticPlaylist(folderName = "Movies")
    }

    private fun assertResumeButtonUsesAutomaticPlaylist(folderName: String?) {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        val actions = mutableListOf<MediaPickerAction>()
        val video = Video.sample.copy(uriString = "content://media/external/video/media/2")
        var viewMode by mutableStateOf(MediaViewMode.FOLDERS)
        var recentlyPlayedVideo by mutableStateOf<Video?>(null)
        var rootFab: TopLevelFabState? = null
        val setFab: (String, TopLevelFabState?) -> Unit = { _, fab -> rootFab = fab }
        composeRule.setContent {
            CompositionLocalProvider(value = LocalTopLevelFabSetter provides setFab) {
                NextPlayerTheme {
                    MediaPickerScreenContent(
                        state = MediaPickerUiState(
                            folderName = folderName,
                            recentlyPlayedVideo = recentlyPlayedVideo,
                            preferences = ApplicationPreferences(mediaViewMode = viewMode),
                            mediaDataState = DataState.Success(
                                value = MediaHolder(
                                    videos = if (folderName == null &&
                                        viewMode != MediaViewMode.VIDEOS
                                    ) {
                                        emptyList()
                                    } else {
                                        listOf(
                                            Video.sample.copy(
                                                uriString =
                                                    "content://media/external/video/media/1",
                                            ),
                                            video,
                                        )
                                    },
                                    folders = listOf(
                                        element = Folder(
                                            name = "Movies",
                                            path = "/Movies",
                                            dateModified = 0,
                                        ),
                                    ),
                                ),
                            ),
                        ),
                        onAction = actions::add,
                    )
                }
            }
        }

        if (folderName == null) {
            composeRule.runOnIdle { assertNotNull(rootFab) }
        } else {
            composeRule.onNodeWithContentDescription(label = "Play").assertExists()
        }
        composeRule.runOnIdle { recentlyPlayedVideo = video }
        if (folderName == null) {
            composeRule.runOnIdle { assertNull(rootFab) }
        } else {
            composeRule.onNodeWithContentDescription(label = "Play").assertDoesNotExist()
        }

        for (mode in MediaViewMode.entries) {
            composeRule.runOnIdle {
                viewMode = mode
                actions.clear()
            }
            composeRule.onNodeWithText(text = "Resume").performClick()
            // A single-video launch lets the player build the sorted queue; an explicit
            // one-item PlaySelectedItems queue disables that behavior.
            composeRule.runOnIdle {
                assertEquals(
                    "Resume in $mode",
                    listOf(MediaPickerAction.OnPlayVideo(video.uriString.toUri())),
                    actions,
                )
            }
        }
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television")
    fun tvFolderFabUpReturnsToTheVideoInsteadOfSettings() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        shadowOf(application.packageManager).setSystemFeature(
            PackageManager.FEATURE_LEANBACK,
            true,
        )
        val video = Video.sample.copy(
            nameWithExtension = "Clip.mp4",
            uriString = "content://video/1",
        )
        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = MediaPickerUiState(
                        folderName = "Movies",
                        mediaDataState = DataState.Success(
                            value = MediaHolder(
                                videos = listOf(element = video),
                                folders = emptyList(),
                            ),
                        ),
                    ),
                )
            }
        }

        composeRule.onNodeWithText(text = "Clip").requestFocus()
        composeRule.onNodeWithContentDescription(label = "Play").requestFocus()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithText(text = "Clip").assertIsFocused()
    }

    @Test
    fun loadingWithoutStoragePermissionShowsPermissionMessage() {
        val permissionMessage = ApplicationProvider.getApplicationContext<android.content.Context>()
            .getString(R.string.permission_not_granted)

        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = MediaPickerUiState(folderName = null),
                )
            }
        }

        composeRule.onNodeWithText(text = permissionMessage).assertIsDisplayed()
    }

    @Test
    fun grantingStoragePermissionFromSettingsStartsMediaCollection() {
        val actions = mutableListOf<MediaPickerAction>()
        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = MediaPickerUiState(folderName = null),
                    onAction = actions::add,
                )
            }
        }
        composeRule.waitForIdle()

        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        composeRule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()

        assertTrue(MediaPickerAction.OnPermissionAccepted in actions)
    }

    @Test
    fun choosingPlaylistDispatchesActionAndExitsSelectionMode() {
        val actions = mutableListOf<MediaPickerAction>()
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        var showPlaylistDialog by mutableStateOf(value = false)
        var isSavingPlaylist by mutableStateOf(value = false)
        val video = Video.sample.copy(
            nameWithExtension = "Video.mp4",
            uriString = "content://video/1",
        )
        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = MediaPickerUiState(
                        folderName = null,
                        mediaDataState = DataState.Success(
                            value = MediaHolder(
                                folders = emptyList(),
                                videos = listOf(element = video),
                            ),
                        ),
                        playlists = listOf(
                            element = PlaylistSummary(
                                id = 7,
                                name = "Movies",
                                type = PlaylistType.LOCAL,
                                itemCount = 2,
                                lastRefreshedAt = null,
                            ),
                        ),
                        addToPlaylistState = AddToPlaylistState(
                            isVisible = showPlaylistDialog,
                            isSaving = isSavingPlaylist,
                            hasVideos = true,
                        ),
                    ),
                    onAction = actions::add,
                )
            }
        }

        composeRule.onNodeWithText(text = "Video").performTouchInput { longClick() }
        composeRule.onNodeWithText(text = "1/1").assertIsDisplayed()
        composeRule.runOnIdle { showPlaylistDialog = true }

        composeRule.onNodeWithText(text = "Add to").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(label = "Create new playlist").assertIsDisplayed()
        composeRule.runOnIdle { isSavingPlaylist = true }
        composeRule.onNodeWithText(text = "Movies").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(label = "Drag handle").performTouchInput {
            click()
        }
        composeRule.onNodeWithText(text = "Add to").assertIsDisplayed()
        composeRule.runOnIdle { isSavingPlaylist = false }

        val search = composeRule.onNode(hasText("Search playlists") and hasSetTextAction())
        search.performTextReplacement("missing")
        composeRule.onNodeWithText(text = "No results found").assertIsDisplayed()
        composeRule.onNodeWithText(text = "Movies").assertDoesNotExist()
        composeRule.onNodeWithContentDescription(label = "Create new playlist").performClick()
        composeRule.onNodeWithText(text = "Playlist name").assertIsDisplayed()
        composeRule.onNodeWithText(text = "Add to").assertExists()
        composeRule.onNodeWithContentDescription(label = "Cancel").performClick()
        composeRule.onNodeWithText(text = "No results found").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(label = "Clear search").performClick()
        search.performTextReplacement(" movies ")
        composeRule.onNodeWithText(text = "Movies").performClick()

        assertTrue(MediaPickerAction.AddSelectionToPlaylist(playlistId = 7) in actions)
        composeRule.runOnIdle { showPlaylistDialog = false }
        composeRule.onNodeWithText(text = "1/1").assertDoesNotExist()
    }
}
