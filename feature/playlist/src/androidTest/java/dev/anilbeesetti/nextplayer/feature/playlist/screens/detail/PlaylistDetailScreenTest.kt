package dev.anilbeesetti.nextplayer.feature.playlist.screens.detail

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.model.Playlist
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistIcon
import dev.anilbeesetti.nextplayer.core.model.PlaylistIconShape
import dev.anilbeesetti.nextplayer.core.model.PlaylistItem
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.base.ActionState
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.CapturePlaylistShortcutArtwork
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class PlaylistDetailScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun longPressShowsFloatingSelectionWithPlaylistActions() {
        val video = item(
            "content://one",
            "One.mp4",
            "/Movies",
            0,
        )
        val other = item(
            "content://two",
            "Two.mp4",
            "/Movies",
            1,
        )
        val playlist = playlist(
            video,
            other,
        )
        val selected = mutableStateOf(emptySet<Long>())
        val actions = mutableListOf<PlaylistDetailUiAction>()
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistDetailScreenContent(
                    state = PlaylistDetailUiState(
                        playlistDataState = DataState.Success(playlist),
                        selectedItemIds = selected.value,
                    ).withPresentation(),
                    readSelectedIds = { selected.value },
                    onAction = {
                        actions.add(it)
                        if (it is PlaylistDetailUiAction.ToggleSelection) {
                            selected.value =
                                setOf(it.id)
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithText("One").performTouchInput { longClick() }
        composeRule.onNodeWithText("1/2").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(
            label = "Selection position 1",
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeRule.onNodeWithText("All").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.onNodeWithText("1 video selected").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Like").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Share").assertIsDisplayed()
        composeRule.onNodeWithText("Add to playlist").assertIsDisplayed()
        composeRule.onNodeWithText("Remove from playlist").performClick()
        composeRule.onNodeWithText("Remove").performClick()
        assertEquals(
            listOf(
                PlaylistDetailUiAction.ToggleSelection(video.id),
                PlaylistDetailUiAction.RemoveSelected,
            ),
            actions,
        )
    }

    @Test
    fun streamSelectionShowsPlayAllWithoutLocalActions() {
        val streams = List(2) { index ->
            item(
                uri = "https://example.com/video/$index",
                name = "Stream $index",
                parentPath = "",
                position = index,
            ).copy(video = null)
        }
        val actions = mutableListOf<PlaylistDetailUiAction>()
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistDetailScreenForTest(
                    state = PlaylistDetailUiState(
                        playlistDataState = DataState.Success(
                            playlist(*streams.toTypedArray()).copy(type = PlaylistType.M3U_URL),
                        ),
                        selectedItemIds = streams.mapTo(
                            mutableSetOf(),
                            PlaylistItem::id,
                        ),
                    ),
                    onAction = { actions.add(it) },
                )
            }
        }

        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.onNodeWithText("2 videos selected").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Like").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Share").assertDoesNotExist()
        composeRule.onNodeWithText("Add to playlist").assertDoesNotExist()
        composeRule.onNodeWithText("Remove from playlist").assertDoesNotExist()
        composeRule.onNodeWithText("Play all").performClick()
        composeRule.runOnIdle {
            assertEquals(
                PlaylistDetailUiAction.PlaySelected,
                actions.single(),
            )
        }
    }

    @Test
    fun lastPlaylistVideoScrollsAboveTheMiniPlayer() {
        val videos = Array(20) { index ->
            item(
                uri = "content://videos/$index",
                name = "Video $index.mp4",
                parentPath = "/Movies",
                position = index,
            )
        }
        val playbackInset = 112.dp
        composeRule.setContent {
            NextPlayerTheme {
                CompositionLocalProvider(LocalNavigationBottomPadding provides playbackInset) {
                    PlaylistDetailScreenForTest(
                        state = PlaylistDetailUiState(
                            playlistDataState = DataState.Success(playlist(*videos)),
                        ),
                    )
                }
            }
        }

        val list = composeRule.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(videos.lastIndex)
        val lastVideo = composeRule.onNodeWithText("Video ${videos.lastIndex}")
        lastVideo.assertIsDisplayed()
        val gap = list.fetchSemanticsNode().boundsInRoot.bottom -
            lastVideo.fetchSemanticsNode().boundsInRoot.bottom
        val insetPixels = with(composeRule.density) { playbackInset.roundToPx() }
        assertTrue(
            "Expected at least ${insetPixels}px below the last video, got ${gap}px",
            gap >= insetPixels,
        )
    }

    @Test
    fun playlistListMovesIntoPlaceWhenLoadingFinishes() {
        assumeTrue(!InstrumentationRegistry.getInstrumentation().targetContext.isTelevision)
        val state = mutableStateOf(PlaylistDetailUiState())
        val loadedPlaylist = playlist(
            item(
                uri = "content://one",
                name = "One.mp4",
                parentPath = "/Movies",
                position = 0,
            ),
        )
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistDetailScreenForTest(state = state.value)
            }
        }

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle {
            state.value = PlaylistDetailUiState(
                playlistDataState = DataState.Success(value = loadedPlaylist),
            )
        }
        composeRule.mainClock.advanceTimeBy(128)
        val video = composeRule.onNodeWithText("One")
        val enteringTop = video.fetchSemanticsNode().boundsInRoot.top

        composeRule.mainClock.autoAdvance = true
        video.assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Play").assertIsDisplayed()
        assertTrue(video.fetchSemanticsNode().boundsInRoot.top > enteringTop)
    }

    @Test
    fun playlistActionsStayPinnedAfterTheTitleCollapses() {
        val videos = Array(30) { index ->
            item(
                uri = "content://videos/$index",
                name = "Video $index.mp4",
                parentPath = "/Movies",
                position = index,
            )
        }
        setContent(playlist = playlist(*videos))
        val play = composeRule.onNodeWithContentDescription("Play")
        val initialTop = play.fetchSemanticsNode().boundsInRoot.top

        composeRule.onRoot().performTouchInput { swipeUp() }
        play.assertIsDisplayed()
        composeRule.onNodeWithText("Movies").assertIsDisplayed()
        val collapsedTop = play.fetchSemanticsNode().boundsInRoot.top
        assertTrue(collapsedTop < initialTop)

        composeRule.onRoot().performTouchInput { swipeUp() }
        play.assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reorder playlist").assertIsDisplayed()
        assertEquals(
            collapsedTop,
            play.fetchSemanticsNode().boundsInRoot.top,
            1f,
        )

        composeRule.onRoot().performTouchInput {
            swipeDown(
                startY = centerY,
                endY = centerY + 120.dp.toPx(),
                durationMillis = 400,
            )
        }
        assertEquals(
            collapsedTop,
            play.fetchSemanticsNode().boundsInRoot.top,
            1f,
        )

        repeat(6) {
            composeRule.onRoot().performTouchInput { swipeDown(startY = centerY) }
        }
        composeRule.onNodeWithText("Video 0").assertIsDisplayed()
        assertEquals(
            initialTop,
            play.fetchSemanticsNode().boundsInRoot.top,
            1f,
        )
    }

    @Test
    fun playlistListTracksTheHeaderDuringAScrollGesture() {
        setContent(
            playlist = playlist(
                item(
                    uri = "content://one",
                    name = "One.mp4",
                    parentPath = "/Movies",
                    position = 0,
                ),
            ),
        )
        val play = composeRule.onNodeWithContentDescription("Play")
        val list = composeRule.onNode(hasScrollAction())
        val initialButtonBottom = play.fetchSemanticsNode().boundsInRoot.bottom
        val initialGap = list.fetchSemanticsNode().boundsInRoot.top - initialButtonBottom

        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.onRoot().performTouchInput {
                val start = center.copy(y = bottom - 48.dp.toPx())
                down(start)
                moveTo(start.copy(y = start.y - 96.dp.toPx()))
            }
            val collapsingButtonBottom = play.fetchSemanticsNode().boundsInRoot.bottom
            assertTrue(collapsingButtonBottom < initialButtonBottom)
            assertEquals(
                initialGap,
                list.fetchSemanticsNode().boundsInRoot.top - collapsingButtonBottom,
                1f,
            )

            composeRule.onRoot().performTouchInput {
                moveTo(center.copy(y = bottom - 96.dp.toPx()))
            }
            val expandingButtonBottom = play.fetchSemanticsNode().boundsInRoot.bottom
            assertTrue(expandingButtonBottom > collapsingButtonBottom)
            assertEquals(
                initialGap,
                list.fetchSemanticsNode().boundsInRoot.top - expandingButtonBottom,
                1f,
            )
        } finally {
            composeRule.onRoot().performTouchInput { up() }
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun changingSortWaitsForNewOrderAndAnimatesListToTop() {
        val videos = Array(30) { index ->
            item(
                uri = "content://videos/$index",
                name = "Video $index.mp4",
                parentPath = "/Movies",
                position = index,
            )
        }
        val playlist = playlist(*videos)
        val state = mutableStateOf(
            value = PlaylistDetailUiState(playlistDataState = DataState.Success(playlist)),
        )
        var requestedSort: Sort? = null
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistDetailScreenForTest(
                    state = state.value,
                    onAction = {
                        if (it is PlaylistDetailUiAction.ChangeSort) requestedSort = it.sort
                    },
                )
            }
        }

        val list = composeRule.onNode(hasScrollToIndexAction())
        fun scrollOffset() = list.fetchSemanticsNode()
            .config[SemanticsProperties.VerticalScrollAxisRange].value()

        list.performScrollToIndex(20)
        val originalOffset = scrollOffset()
        assertTrue(originalOffset > 0f)

        composeRule.onNodeWithContentDescription("Sort by").performClick()
        composeRule.onNodeWithText("Title").performClick()
        assertEquals(
            originalOffset,
            scrollOffset(),
            1f,
        )

        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.runOnIdle {
                val sort = requireNotNull(requestedSort)
                state.value = state.value.copy(
                    sort = sort,
                    sortedItems = playlist.sortedItems(sort),
                )
            }
            composeRule.mainClock.advanceTimeBy(96)
            val animatedOffset = scrollOffset()
            assertTrue(animatedOffset < originalOffset)
            assertTrue(animatedOffset > 0f)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        composeRule.onNodeWithText("Video 0").assertIsDisplayed()
    }

    @Test
    fun playButtonEmitsOrderedQueueStartingFromFirstVideo() {
        val actions = mutableListOf<PlaylistDetailUiAction>()
        val playlist = playlist(
            item(
                uri = "content://two",
                name = "Renamed Two.mp4",
                parentPath = "/Moved",
                position = 0,
            ),
            item(
                uri = "content://one",
                name = "One.mp4",
                parentPath = "/Movies",
                position = 1,
            ),
        )

        setContent(
            playlist = playlist,
            onAction = actions::add,
        )

        composeRule.onNodeWithText(text = "Renamed Two").assertIsDisplayed()
        composeRule.onNodeWithText(text = "/Moved").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription(
            label = "Play all",
        ).assertCountEquals(expectedSize = 0)
        composeRule.onNodeWithContentDescription(label = "Play").performClick()

        assertEquals(
            PlaylistDetailUiAction.OnPlay(
                Uri.parse("content://two"),
                itemId = 1,
            ),
            actions.single(),
        )
    }

    @Test
    fun playButtonStartsFromTheLastPlayedVideo() {
        val actions = mutableListOf<PlaylistDetailUiAction>()
        val playlist = playlist(
            item(
                uri = "content://one",
                name = "One.mp4",
                parentPath = "/Movies",
                position = 0,
            ),
            item(
                uri = "content://two",
                name = "Two.mp4",
                parentPath = "/Movies",
                position = 1,
                lastPlayedAt = 200,
            ),
        )

        setContent(
            playlist = playlist,
            onAction = actions::add,
        )
        composeRule.onNodeWithContentDescription(label = "Play").performClick()

        assertEquals(
            PlaylistDetailUiAction.OnPlay(
                Uri.parse("content://two"),
                itemId = 2,
            ),
            actions.single(),
        )
    }

    @Test
    fun existingPlaylistRemainsVisibleWhileUpdating() {
        setContent(
            playlist = playlist(
                item(
                    uri = "content://one",
                    name = "One.mp4",
                    parentPath = "/Movies",
                    position = 0,
                ),
            ),
            updateActionState = ActionState.Running,
        )

        composeRule.onNodeWithText(text = "One").assertIsDisplayed()
        composeRule.onNodeWithText(text = "/Movies").assertIsDisplayed()
    }

    @Test
    fun playlistActionsAreOnlyOnTheToolbar() {
        setContent(
            playlist = playlist(
                item(
                    uri = "content://one",
                    name = "One.mp4",
                    parentPath = "/Movies",
                    position = 0,
                ),
            ),
        )

        composeRule.onNodeWithText("One").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Playlist actions").assertCountEquals(1)
    }

    @Test
    fun playlistActionSheetOpensDeleteConfirmation() {
        assumeTrue(!InstrumentationRegistry.getInstrumentation().targetContext.isTelevision)
        val state = mutableStateOf(
            PlaylistDetailUiState(playlistDataState = DataState.Success(value = playlist())),
        )
        val actions = mutableListOf<PlaylistDetailUiAction>()
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistDetailScreenForTest(
                    state = state.value,
                    onAction = { action ->
                        if (action is PlaylistDetailUiAction.ShowManagementDialog) {
                            state.value = state.value.copy(managementDialog = action.dialog)
                        }
                        actions.add(action)
                    },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Playlist actions").performClick()
        composeRule.onNodeWithText("Edit playlist").assertIsDisplayed()
        composeRule.onNodeWithText("Add to home screen").assertDoesNotExist()
        composeRule.onNodeWithText("Delete playlist").performClick()
        composeRule.onNodeWithText("Delete “Movies” and its saved order?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        assertEquals(
            PlaylistDetailUiAction.DeletePlaylist,
            actions.last(),
        )
    }

    @Test
    fun editPlaylistUsesTheSavedNameAndArtwork() {
        assumeTrue(!InstrumentationRegistry.getInstrumentation().targetContext.isTelevision)
        val artwork = PlaylistArtwork.Icon(icon = PlaylistIcon.STAR)
        val playlist = playlist().copy(artwork = artwork)
        val state = mutableStateOf(
            PlaylistDetailUiState(playlistDataState = DataState.Success(value = playlist)),
        )
        val actions = mutableListOf<PlaylistDetailUiAction>()
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistDetailScreenForTest(
                    state = state.value,
                    onAction = { action ->
                        if (action is PlaylistDetailUiAction.ShowManagementDialog) {
                            state.value = state.value.copy(managementDialog = action.dialog)
                        }
                        actions.add(action)
                    },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Playlist actions").performClick()
        composeRule.onNodeWithText("Edit playlist").performClick()
        composeRule.onNodeWithText("Edit playlist").assertIsDisplayed()
        composeRule.onNodeWithText("Save").performClick()
        assertEquals(
            PlaylistDetailUiAction.EditPlaylist(
                name = playlist.name,
                artwork = artwork,
            ),
            actions.last(),
        )
    }

    @Test
    fun shortcutActionUsesTheCurrentPlaylist() {
        assumeTrue(!InstrumentationRegistry.getInstrumentation().targetContext.isTelevision)
        var shortcutId: Long? = null
        var shortcutArtwork: Bitmap? = null
        val playlist = playlist().copy(
            artwork = PlaylistArtwork.Icon(
                icon = PlaylistIcon.STAR,
                shape = PlaylistIconShape.STAR,
            ),
        )
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistDetailScreenForTest(
                    state = PlaylistDetailUiState(
                        playlistDataState = DataState.Success(value = playlist),
                    ),
                    onAddToHomeScreen = { summary, artwork ->
                        shortcutId = summary.id
                        shortcutArtwork = artwork
                    },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Playlist actions").performClick()
        composeRule.onNodeWithText("Add to home screen").performClick()
        composeRule.onNodeWithText("Add to home screen").assertDoesNotExist()
        composeRule.waitUntil { shortcutId != null }
        assertEquals(
            7L,
            shortcutId,
        )
        val artwork = checkNotNull(shortcutArtwork)
        assertEquals(
            0x99FFFFFF.toInt(),
            artwork.getPixel(
                artwork.width / 2,
                artwork.height / 10,
            ),
        )
        assertEquals(
            0,
            android.graphics.Color.alpha(
                artwork.getPixel(
                    0,
                    0,
                ),
            ),
        )
        assertEquals(
            255,
            android.graphics.Color.alpha(
                artwork.getPixel(
                    artwork.width / 2,
                    artwork.height / 2,
                ),
            ),
        )
    }

    @Test
    fun shortcutArtworkPreservesTransparencyWithoutShowingTheThumbnailPlaceholder() {
        val image = Bitmap.createBitmap(
            8,
            8,
            Bitmap.Config.ARGB_8888,
        ).apply {
            eraseColor(Color.MAGENTA)
            setPixels(
                IntArray(16),
                0,
                4,
                2,
                2,
                4,
                4,
            )
        }
        val png = ByteArrayOutputStream().also {
            image.compress(
                Bitmap.CompressFormat.PNG,
                100,
                it,
            )
        }.toByteArray()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val thumbnail = File.createTempFile(
            "playlist-cover",
            ".png",
            context.cacheDir,
        )
        try {
            thumbnail.writeBytes(png)
            val playlist = PlaylistSummary(
                id = 7,
                name = "Movies",
                type = PlaylistType.LOCAL,
                itemCount = 1,
                lastRefreshedAt = null,
            )
            var savedCover: Bitmap? = null
            var collage: Bitmap? = null
            var collageBackground = Color.TRANSPARENT
            composeRule.setContent {
                NextPlayerTheme {
                    val background = MaterialTheme.colorScheme.secondaryContainer.toArgb()
                    SideEffect { collageBackground = background }
                    Box {
                        CapturePlaylistShortcutArtwork(
                            playlist = playlist.copy(
                                artwork = PlaylistArtwork.Image(
                                    Base64.encodeToString(
                                        png,
                                        Base64.NO_WRAP,
                                    ),
                                ),
                            ),
                            onCaptured = { savedCover = it },
                        )
                        CapturePlaylistShortcutArtwork(
                            playlist = playlist.copy(
                                collageVideoUris = listOf(Uri.fromFile(thumbnail).toString()),
                            ),
                            onCaptured = { collage = it },
                        )
                    }
                }
            }

            composeRule.waitUntil(timeoutMillis = 5_000) { savedCover != null && collage != null }
            for ((artwork, background) in listOf(
                checkNotNull(savedCover) to 0x99FFFFFF.toInt(),
                checkNotNull(collage) to collageBackground,
            )) {
                assertEquals(
                    Color.MAGENTA,
                    artwork.getPixel(
                        artwork.width / 8,
                        artwork.height / 2,
                    ),
                )
                assertEquals(
                    background,
                    artwork.getPixel(
                        artwork.width / 2,
                        artwork.height / 2,
                    ),
                )
            }
        } finally {
            thumbnail.delete()
        }
    }

    @Test
    fun searchHidesThePlaylistOverviewAndRestoresItOnClose() {
        assumeTrue(!InstrumentationRegistry.getInstrumentation().targetContext.isTelevision)
        val playlist = playlist(
            item(
                uri = "content://one",
                name = "One.mp4",
                parentPath = "/Movies",
                position = 0,
            ),
        )
        val state = mutableStateOf(
            PlaylistDetailUiState(playlistDataState = DataState.Success(value = playlist)),
        )
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistDetailScreenForTest(
                    state = state.value,
                    onAction = {
                        when (it) {
                            PlaylistDetailUiAction.OnSearchClick ->
                                state.value = state.value.copy(isSearching = true)

                            PlaylistDetailUiAction.OnCloseSearchClick ->
                                state.value = state.value.copy(isSearching = false)

                            else -> Unit
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Play").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Search").performClick()

        composeRule.onAllNodesWithText("Movies").assertCountEquals(0)
        composeRule.onNodeWithText("One").assertIsDisplayed()
        composeRule.onNodeWithText("Search playlist").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Play").assertCountEquals(0)

        // The test leaves the results unchanged to simulate a filter that is still running.
        val searchInput = composeRule.onNode(hasSetTextAction())
        searchInput.performTextInput("O")
        searchInput.performTextInput("ne")
        searchInput.assertTextEquals("One")

        composeRule.onNodeWithContentDescription("Close search").performClick()
        composeRule.onNodeWithText("Movies").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Play").assertIsDisplayed()
    }

    @Test
    fun addVideosOpensASheetAndClosesAfterSaving() {
        assumeTrue(!InstrumentationRegistry.getInstrumentation().targetContext.isTelevision)
        val state = mutableStateOf(
            PlaylistDetailUiState(playlistDataState = DataState.Success(value = playlist())),
        )
        val video = Video.sample.copy(
            nameWithExtension = "Two.mp4",
            uriString = "content://two",
        )
        val savedUris = mutableListOf<String>()
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistDetailScreenForTest(
                    state = state.value,
                    videosToAdd = listOf(video),
                    onAction = { action ->
                        when (action) {
                            PlaylistDetailUiAction.ShowAddVideos ->
                                state.value = state.value.copy(isAddingVideos = true)

                            PlaylistDetailUiAction.HideAddVideos ->
                                state.value = state.value.copy(isAddingVideos = false)

                            is PlaylistDetailUiAction.AddVideos -> {
                                savedUris.addAll(action.uris)
                                state.value =
                                    state.value.copy(updateActionState = ActionState.Success)
                            }

                            else -> Unit
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Add").performClick()
        composeRule.onNodeWithText("Add videos").assertIsDisplayed()
        composeRule.onNodeWithText("Two").performClick()
        composeRule.onNodeWithText(
            "Add",
            useUnmergedTree = false,
        ).performClick()
        composeRule.onNodeWithText("Add videos").assertDoesNotExist()
        composeRule.onNodeWithText("Movies").assertIsDisplayed()
        assertEquals(
            listOf(video.uriString),
            savedUris,
        )
    }

    @Test
    fun playlistPullToRefreshOnlyWorksOutsideSearch() {
        assumeTrue(!InstrumentationRegistry.getInstrumentation().targetContext.isTelevision)
        val actions = mutableListOf<PlaylistDetailUiAction>()
        val playlist = playlist(
            item(
                uri = "content://one",
                name = "One.mp4",
                parentPath = "/Movies",
                position = 0,
            ),
        ).copy(type = PlaylistType.M3U_URL)
        val state = mutableStateOf(
            PlaylistDetailUiState(
                playlistDataState = DataState.Success(value = playlist),
                isSearching = true,
            ),
        )
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistDetailScreenForTest(
                    state = state.value,
                    onAction = actions::add,
                )
            }
        }

        val video = composeRule.onNodeWithText("One")
        video.performTouchInput {
            swipe(
                start = center,
                end = center.copy(y = center.y + 240.dp.toPx()),
            )
        }
        composeRule.runOnIdle {
            assertTrue(actions.isEmpty())
            state.value = state.value.copy(isSearching = false)
        }

        video.performTouchInput {
            swipe(
                start = center,
                end = center.copy(y = center.y + 240.dp.toPx()),
            )
        }
        composeRule.runOnIdle {
            assertEquals(
                listOf(PlaylistDetailUiAction.Refresh),
                actions,
            )
        }
    }

    @Test
    fun inPlaceSearchFiltersMetadataAndEmitsPlaybackAction() {
        val actions = mutableListOf<PlaylistDetailUiAction>()
        val playlist = playlist(
            item(
                uri = "content://one",
                name = "One.mp4",
                parentPath = "/Movies",
                position = 0,
            ),
            item(
                uri = "content://two",
                name = "Two.mp4",
                parentPath = "/Downloads",
                position = 1,
            ),
        )
        setContent(
            playlist = playlist,
            isSearching = true,
            searchQuery = "downloads",
            onAction = actions::add,
        )

        composeRule.onAllNodesWithContentDescription(
            label = "Play",
        ).assertCountEquals(expectedSize = 0)
        composeRule.onAllNodesWithText(text = "One").assertCountEquals(expectedSize = 0)
        composeRule.onNodeWithText(text = "Two").assertIsDisplayed()
        composeRule.onNodeWithText(text = "Two").performClick()

        assertEquals(
            PlaylistDetailUiAction.OnPlay(
                Uri.parse("content://two"),
                itemId = 2,
            ),
            actions.single(),
        )
    }

    @Test
    fun closeSearchEmitsCloseAction() {
        val actions = mutableListOf<PlaylistDetailUiAction>()
        setContent(
            playlist = playlist(
                item(
                    uri = "content://one",
                    name = "One.mp4",
                    parentPath = "/Movies",
                    position = 0,
                ),
            ),
            isSearching = true,
            onAction = actions::add,
        )

        composeRule.onNodeWithContentDescription(label = "Close search").performClick()

        assertEquals(
            listOf(element = PlaylistDetailUiAction.OnCloseSearchClick),
            actions,
        )
    }

    @Test
    fun touchReorderModeUsesWholeRowsWithoutPlayingVideos() {
        val actions = mutableListOf<PlaylistDetailUiAction>()
        val playlist = playlist(
            item(
                uri = "content://one",
                name = "One.mp4",
                parentPath = "/Movies",
                position = 0,
            ),
            item(
                uri = "content://two",
                name = "Two.mp4",
                parentPath = "/Movies",
                position = 1,
            ),
        )

        setContent(
            playlist = playlist,
            isTv = false,
            isReordering = true,
            onAction = actions::add,
        )

        composeRule.onAllNodesWithContentDescription(
            label = "Play",
        ).assertCountEquals(expectedSize = 0)
        composeRule.onNodeWithContentDescription(label = "Finish reordering").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription(
            label = "Reorder playlist item",
        ).assertCountEquals(expectedSize = 2)
        composeRule.onAllNodesWithContentDescription(
            label = "Playlist actions",
        ).assertCountEquals(expectedSize = 0)
        composeRule.onNodeWithText(text = "One").performClick()
        assertEquals(
            emptyList<PlaylistDetailUiAction>(),
            actions,
        )

        composeRule.onNodeWithContentDescription(label = "Finish reordering").performClick()
        assertEquals(
            listOf(element = PlaylistDetailUiAction.OnFinishReorderingClick),
            actions,
        )
    }

    @Test
    fun editModesKeepTheVideoListAndRestoreTheOverviewOnDone() {
        assumeTrue(!InstrumentationRegistry.getInstrumentation().targetContext.isTelevision)
        val playlist = playlist(
            item(
                uri = "content://one",
                name = "One.mp4",
                parentPath = "/Movies",
                position = 0,
            ),
            item(
                uri = "content://two",
                name = "Two.mp4",
                parentPath = "/Movies",
                position = 1,
            ),
        )
        val state = mutableStateOf(
            PlaylistDetailUiState(playlistDataState = DataState.Success(value = playlist)),
        )
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistDetailScreenForTest(
                    state = state.value,
                    onAction = { action ->
                        when (action) {
                            PlaylistDetailUiAction.EnterRemoveMode ->
                                state.value = state.value.copy(isRemoving = true)

                            is PlaylistDetailUiAction.StageVideoRemoval ->
                                state.value = state.value.copy(
                                    pendingRemovalUris =
                                        state.value.pendingRemovalUris + action.videoUri,
                                )

                            PlaylistDetailUiAction.DiscardVideoRemovals ->
                                state.value = state.value.copy(
                                    isRemoving = false,
                                    pendingRemovalUris = emptySet(),
                                )

                            PlaylistDetailUiAction.OnReorderClick ->
                                state.value = state.value.copy(isReordering = true)

                            PlaylistDetailUiAction.OnFinishReorderingClick ->
                                state.value = state.value.copy(isReordering = false)

                            else -> Unit
                        }
                    },
                )
            }
        }

        val play = composeRule.onNodeWithContentDescription("Play")
        val video = composeRule.onNodeWithText("One")
        composeRule.onNodeWithContentDescription("Remove").performClick()
        video.assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Play").assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("Remove video")[0].performClick()
        video.assertDoesNotExist()
        composeRule.onNodeWithText("Discard changes?").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Navigate up").performClick()
        composeRule.onNodeWithText("Discard changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep editing").performClick()
        video.assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Navigate up").performClick()
        composeRule.onNodeWithText("Discard").performClick()
        play.assertIsDisplayed()
        video.assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Reorder playlist").performClick()
        video.assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Play").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Finish reordering").performClick()
        play.assertIsDisplayed()
    }

    @Test
    fun tvRowsPlayWithoutFloatingPlayOrReorderControls() {
        val actions = mutableListOf<PlaylistDetailUiAction>()
        val playlist = playlist(
            item(
                uri = "content://one",
                name = "One.mp4",
                parentPath = "/Movies",
                position = 0,
            ),
            item(
                uri = "content://two",
                name = "Two.mp4",
                parentPath = "/Movies",
                position = 1,
            ),
        )
        setContent(
            playlist = playlist,
            isTv = true,
            onAction = actions::add,
        )

        composeRule.onAllNodesWithContentDescription(
            label = "Reorder playlist",
        ).assertCountEquals(expectedSize = 0)
        composeRule.onAllNodesWithContentDescription(
            label = "Play",
        ).assertCountEquals(expectedSize = 0)
        composeRule.onAllNodesWithContentDescription(
            label = "Move up",
        ).assertCountEquals(expectedSize = 0)
        composeRule.onAllNodesWithContentDescription(
            label = "Move down",
        ).assertCountEquals(expectedSize = 0)

        composeRule.onNodeWithText(text = "One").performClick()
        assertEquals(
            PlaylistDetailUiAction.OnPlay(
                Uri.parse("content://one"),
                itemId = 1,
            ),
            actions.single(),
        )
    }

    private fun setContent(
        playlist: Playlist,
        isTv: Boolean = false,
        updateActionState: ActionState = ActionState.Idle,
        isSearching: Boolean = false,
        searchQuery: String = "",
        isReordering: Boolean = false,
        onAction: (PlaylistDetailUiAction) -> Unit = {},
    ) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(
            "Requires ${if (isTv) "TV" else "phone"} device",
            context.isTelevision == isTv,
        )
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistDetailScreenForTest(
                    state = PlaylistDetailUiState(
                        playlistDataState = DataState.Success(value = playlist),
                        updateActionState = updateActionState,
                        isSearching = isSearching,
                        searchQuery = searchQuery,
                        isReordering = isReordering,
                    ),
                    onAction = onAction,
                )
            }
        }
    }
}

private fun playlist(vararg items: PlaylistItem) = Playlist(
    id = 7,
    name = "Movies",
    type = PlaylistType.LOCAL,
    source = null,
    items = items.toList(),
    lastRefreshedAt = null,
)

private fun item(
    uri: String,
    name: String,
    parentPath: String,
    position: Int,
    lastPlayedAt: Long? = null,
) = PlaylistItem(
    id = position.toLong() + 1,
    position = position,
    uri = uri,
    title = null,
    tvgLogo = null,
    duration = -1,
    groupTitle = null,
    lastPlayedAt = lastPlayedAt,
    video = Video(
        id = position.toLong(),
        path = "$parentPath/$name",
        parentPath = parentPath,
        duration = 1_000,
        uriString = uri,
        nameWithExtension = name,
        width = 1920,
        height = 1080,
        size = 1_000,
    ),
)

@Composable
private fun PlaylistDetailScreenForTest(
    state: PlaylistDetailUiState,
    videosToAdd: List<Video> = emptyList(),
    onAddToHomeScreen: ((PlaylistSummary, Bitmap?) -> Unit)? = null,
    onAction: (PlaylistDetailUiAction) -> Unit = {},
) {
    PlaylistDetailScreenContent(
        state = state.withPresentation(),
        videosToAdd = videosToAdd,
        onAddToHomeScreen = onAddToHomeScreen,
        onAction = onAction,
    )
}
