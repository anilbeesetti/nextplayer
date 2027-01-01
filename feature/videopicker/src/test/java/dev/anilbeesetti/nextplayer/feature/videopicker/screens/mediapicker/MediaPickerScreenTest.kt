package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import android.Manifest
import android.app.Application
import android.graphics.Rect
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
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
import dev.anilbeesetti.nextplayer.core.model.MediaInfo
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.SubtitleStreamInfo
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.MediaInfoSheet
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedFolder
import org.junit.Assert.assertEquals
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
    fun folderSheetWaitsForItsLikedStateAndUnlikeUsesTheResolvedVideos() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        val folder = Folder(
            name = "Movies",
            path = "/Movies",
            dateModified = 0L,
        )
        val selection = setOf(folder.toSelectedFolder())
        val resolvedUris = setOf("content://media/external/video/media/1")
        val actions = mutableListOf<MediaPickerAction>()
        var folderLikes by mutableStateOf<FolderSelectionLikes?>(null)
        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = MediaPickerUiState(
                        folderName = null,
                        folderSelectionLikes = folderLikes,
                        mediaDataState = DataState.Success(
                            MediaHolder(
                                folders = listOf(folder),
                                videos = emptyList(),
                            ),
                        ),
                    ),
                    onAction = actions::add,
                )
            }
        }

        val folderRow = composeRule.onNodeWithText("Movies")
        val more = composeRule.onNodeWithContentDescription("More")
        val sheetTitle = composeRule.onNodeWithText("1 item selected")
        val loadedLikes = FolderSelectionLikes(
            selection = selection,
            videoUris = resolvedUris,
            isLiked = true,
        )
        folderRow.performTouchInput { longClick() }
        composeRule.runOnIdle {
            assertTrue(MediaPickerAction.ObserveFolderSelectionLikes(selection) in actions)
        }
        more.performClick()
        sheetTitle.assertDoesNotExist()

        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.runOnIdle {
            assertTrue(MediaPickerAction.ObserveFolderSelectionLikes(emptySet()) in actions)
            folderLikes = loadedLikes
        }
        sheetTitle.assertDoesNotExist()

        composeRule.runOnIdle { folderLikes = null }
        folderRow.performTouchInput { longClick() }
        more.performClick()
        sheetTitle.assertDoesNotExist()
        composeRule.runOnIdle { folderLikes = loadedLikes }
        composeRule.onNodeWithContentDescription("Like").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Unlike").assertIsOn().performClick()
        composeRule.onNodeWithText("Shuffle").assertIsDisplayed()

        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    MediaPickerAction.SetVideosLiked(
                        uris = resolvedUris,
                        liked = false,
                    ),
                ),
                actions.filterIsInstance<MediaPickerAction.SetVideosLiked>(),
            )
            assertTrue(MediaPickerAction.ObserveFolderSelectionLikes(emptySet()) in actions)
        }
    }

    @Test
    fun sortScrollWaitsForTheUpdatedMedia() = changeSortFrom(startIndex = 15)

    @Test
    fun sortingFromTheTopKeepsTheNewFirstVideoAtTheTop() = changeSortFrom(startIndex = 0)

    private fun changeSortFrom(startIndex: Int) {
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        val videos = (0L..29L).map { index ->
            val number = index.toString().padStart(
                length = 2,
                padChar = '0',
            )
            Video.sample.copy(
                id = index,
                uriString = "content://media/external/video/media/$index",
                nameWithExtension = "Video $number.mp4",
            )
        }
        val initialPreferences = ApplicationPreferences(
            mediaLayoutMode = MediaLayoutMode.LIST,
            sortBy = Sort.By.DATE,
            sortOrder = Sort.Order.DESCENDING,
        )
        var state by mutableStateOf(
            MediaPickerUiState(
                folderName = null,
                preferences = initialPreferences,
                mediaDataState = DataState.Success(
                    MediaHolder(
                        videos = videos,
                        folders = emptyList(),
                        sort = Sort(
                            initialPreferences.sortBy,
                            initialPreferences.sortOrder,
                        ),
                    ),
                ),
            ),
        )
        composeRule.setContent {
            NextPlayerTheme {
                MediaPickerScreenContent(
                    state = state,
                    onAction = { action ->
                        if (action is MediaPickerAction.UpdateMenu) {
                            state = state.copy(preferences = action.transform(state.preferences))
                        }
                    },
                )
            }
        }

        val list = composeRule.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(startIndex)
        composeRule.onNodeWithContentDescription("Quick Settings").performClick()
        composeRule.onNodeWithText("Title").performClick()
        composeRule.onNodeWithText(videos[startIndex].displayName).assertIsDisplayed()

        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.runOnIdle {
                state = state.copy(
                    mediaDataState = DataState.Success(
                        MediaHolder(
                            videos = videos.reversed(),
                            folders = emptyList(),
                            sort = Sort(
                                state.preferences.sortBy,
                                state.preferences.sortOrder,
                            ),
                        ),
                    ),
                )
            }
            if (startIndex == 0) {
                repeat(12) {
                    composeRule.mainClock.advanceTimeByFrame()
                    val offset = list.fetchSemanticsNode()
                        .config[SemanticsProperties.VerticalScrollAxisRange].value()
                    assertEquals(
                        0f,
                        offset,
                        0f,
                    )
                }
            }
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        composeRule.onNodeWithText("Video 29").assertIsDisplayed()
    }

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
        val state = mutableStateOf(
            AddToPlaylistState(
                isVisible = true,
                hasVideos = true,
                playlistVideos = listOf(Video.sample),
                initialVideoUris = listOf(Video.sample.uriString),
            ),
        )
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistTargetSheet(
                    playlists = emptyList(),
                    state = state.value,
                    onDismissRequest = {},
                    onTogglePlaylist = {},
                    onDone = {},
                    onSearch = {},
                    onOpenEditor = { state.value = state.value.copy(isEditing = true) },
                    onCloseEditor = { state.value = state.value.copy(isEditing = false) },
                    onCreatePlaylist = { _, _, _ -> },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Create new playlist").performClick()
        composeRule.onNodeWithText("Playlist name").assertIsDisplayed()
        composeRule.onNodeWithText("Auto-generated collage").assertIsDisplayed()
    }

    @Test
    fun pullingDownAtTopOfInfoContentDismissesTheSheet() {
        var visible by mutableStateOf(true)
        val mediaInfo = MediaInfo(
            video = Video.sample,
            subtitleStreams = List(12) { index ->
                SubtitleStreamInfo(
                    index = index,
                    title = null,
                    codecName = "srt",
                    language = null,
                    disposition = 0,
                )
            },
        )
        composeRule.setContent {
            NextPlayerTheme {
                if (visible) {
                    MediaInfoSheet(
                        mediaInfo,
                        onDismiss = { visible = false },
                    )
                }
            }
        }

        val scroller = composeRule.onNode(hasScrollAction())
        scroller.performTouchInput { swipeUp() }
        val general = composeRule.onNodeWithText("General")
        general.performScrollTo().assertIsDisplayed()
        scroller.performTouchInput { swipeDown() }

        composeRule.onNodeWithText("Info").assertDoesNotExist()
    }

    @Test
    fun playlistPickerScrollsBehindDoneAndHandsOffDownwardDragToTheSheet() {
        var visible by mutableStateOf(true)
        val playlists = List(24) { index ->
            PlaylistSummary(
                id = index.toLong(),
                name = "Playlist $index",
                type = PlaylistType.LOCAL,
                itemCount = 0,
                lastRefreshedAt = null,
            )
        }
        composeRule.setContent {
            NextPlayerTheme {
                if (visible) {
                    PlaylistTargetSheet(
                        playlists = playlists,
                        state = AddToPlaylistState(
                            isVisible = true,
                            hasVideos = true,
                        ),
                        onDismissRequest = { visible = false },
                        onTogglePlaylist = {},
                        onDone = {},
                        onSearch = {},
                        onOpenEditor = {},
                        onCloseEditor = {},
                        onCreatePlaylist = { _, _, _ -> },
                    )
                }
            }
        }

        val list = composeRule.onNode(hasScrollToIndexAction())
        composeRule.onNodeWithText("Playlist 0").assertIsDisplayed()
        val done = composeRule.onNodeWithText("Done").assertIsDisplayed()
        val listBounds = list.fetchSemanticsNode().boundsInRoot
        val buttonBounds = done.fetchSemanticsNode().boundsInRoot
        assertTrue(buttonBounds.left > listBounds.center.x)
        assertTrue(buttonBounds.bottom < listBounds.bottom)

        val navigationBarHeight = with(composeRule.density) { 36.dp.roundToPx() }
        composeRule.runOnIdle {
            val content = ShadowDialog.getLatestDialog().findViewById<View>(android.R.id.content)
            ViewCompat.dispatchApplyWindowInsets(
                content,
                WindowInsetsCompat.Builder()
                    .setInsets(
                        WindowInsetsCompat.Type.navigationBars(),
                        Insets.of(
                            0,
                            0,
                            0,
                            navigationBarHeight,
                        ),
                    )
                    .build(),
            )
        }
        assertEquals(
            listBounds.bottom,
            list.fetchSemanticsNode().boundsInRoot.bottom,
            1f,
        )
        val insetButtonBounds = done.fetchSemanticsNode().boundsInRoot
        assertEquals(
            buttonBounds.bottom - navigationBarHeight,
            insetButtonBounds.bottom,
            1f,
        )

        list.performScrollToIndex(playlists.lastIndex)
        val lastPlaylist = composeRule.onNodeWithText("Playlist 23").assertIsDisplayed()
        assertTrue(lastPlaylist.fetchSemanticsNode().boundsInRoot.bottom < insetButtonBounds.top)

        list.performTouchInput { swipeDown() }
        done.assertIsDisplayed()

        list.performScrollToIndex(1)
        list.performTouchInput { swipeDown() }
        done.assertDoesNotExist()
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
                    onTogglePlaylist = {},
                    onDone = {},
                    onSearch = {},
                    onOpenEditor = {},
                    onCloseEditor = {},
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
        composeRule.setContent {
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
        composeRule.onNodeWithContentDescription(label = "Play").assertDoesNotExist()
        composeRule.runOnIdle { recentlyPlayedVideo = video }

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
    fun doneConfirmsCheckedPlaylistsAcrossSearchAndExitsSelectionMode() {
        val actions = mutableListOf<MediaPickerAction>()
        val application = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(application).grantPermissions(Manifest.permission.READ_MEDIA_VIDEO)
        var showPlaylistDialog by mutableStateOf(value = false)
        var isSavingPlaylist by mutableStateOf(value = false)
        var isEditingPlaylist by mutableStateOf(value = false)
        var checkedPlaylistIds by mutableStateOf(emptySet<Long>())
        var query by mutableStateOf("")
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
                            PlaylistSummary(
                                id = 7,
                                name = "Movies",
                                type = PlaylistType.LOCAL,
                                itemCount = 2,
                                lastRefreshedAt = null,
                            ),
                            PlaylistSummary(
                                id = 8,
                                name = "Favorites",
                                type = PlaylistType.LOCAL,
                                itemCount = 0,
                                lastRefreshedAt = null,
                            ),
                        ).filter {
                            it.name.contains(
                                other = query.trim(),
                                ignoreCase = true,
                            )
                        },
                        addToPlaylistState = AddToPlaylistState(
                            isVisible = showPlaylistDialog,
                            isSaving = isSavingPlaylist,
                            isEditing = isEditingPlaylist,
                            hasVideos = true,
                            checkedPlaylistIds = checkedPlaylistIds,
                        ),
                    ),
                    onAction = { action ->
                        when (action) {
                            is MediaPickerAction.SearchPlaylistTargets -> query = action.query

                            MediaPickerAction.OpenPlaylistEditor -> isEditingPlaylist = true

                            MediaPickerAction.ClosePlaylistEditor -> isEditingPlaylist = false

                            is MediaPickerAction.TogglePlaylistTarget -> {
                                val id = action.playlistId
                                checkedPlaylistIds =
                                    if (id in
                                        checkedPlaylistIds
                                    ) {
                                        checkedPlaylistIds - id
                                    } else {
                                        checkedPlaylistIds +
                                            id
                                    }
                            }

                            else -> actions += action
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithText(text = "Video").performTouchInput { longClick() }
        composeRule.onNodeWithText(text = "1/1").assertIsDisplayed()
        composeRule.runOnIdle { showPlaylistDialog = true }

        composeRule.onNodeWithText(text = "Add to").assertIsDisplayed()
        val done = composeRule.onNodeWithText(text = "Done")
        done.assertIsNotEnabled()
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
        val movies = composeRule.onNodeWithText(text = "Movies")
        movies.assertIsOff().performClick().assertIsOn()
        movies.performClick().assertIsOff()
        done.assertIsNotEnabled()
        movies.performClick().assertIsOn()

        search.performTextReplacement("favorites")
        composeRule.onNodeWithText(text = "Movies").assertDoesNotExist()
        composeRule.onNodeWithText(text = "Favorites").performClick().assertIsOn()
        assertTrue(MediaPickerAction.AddSelectionToPlaylists !in actions)
        done.performClick()
        assertTrue(MediaPickerAction.AddSelectionToPlaylists in actions)
        composeRule.runOnIdle {
            assertEquals(
                setOf(
                    7L,
                    8L,
                ),
                checkedPlaylistIds,
            )
        }
        composeRule.runOnIdle { showPlaylistDialog = false }
        composeRule.onNodeWithText(text = "1/1").assertDoesNotExist()
    }
}
