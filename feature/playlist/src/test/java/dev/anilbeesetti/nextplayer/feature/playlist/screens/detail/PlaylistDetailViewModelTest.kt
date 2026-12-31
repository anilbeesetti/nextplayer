package dev.anilbeesetti.nextplayer.feature.playlist.screens.detail

import android.content.Context
import android.net.Uri
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UDocumentPermissionManager
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UParser
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.domain.GetSortedVideosUseCase
import dev.anilbeesetti.nextplayer.core.domain.ObservePlaylistUseCase
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistIcon
import dev.anilbeesetti.nextplayer.core.model.PlaylistItemRecord
import dev.anilbeesetti.nextplayer.core.model.PlaylistRecord
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.base.ActionState
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.feature.playlist.FakePlaylistRepository
import dev.anilbeesetti.nextplayer.feature.playlist.FakeSystemService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class PlaylistDetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var repository: FakePlaylistRepository
    private lateinit var systemService: FakeSystemService
    private lateinit var mediaRepository: FakeMediaRepository
    private lateinit var preferencesRepository: FakePreferencesRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher = dispatcher)
        context = RuntimeEnvironment.getApplication()
        repository = FakePlaylistRepository()
        systemService = FakeSystemService()
        mediaRepository = FakeMediaRepository()
        preferencesRepository = FakePreferencesRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun fileRefreshReplacesItemsAndPreservesSavedName() = runTest(context = dispatcher) {
        val sourceFile = kotlin.io.path.createTempFile(suffix = ".m3u").toFile()
        sourceFile.writeText(text = "#PLAYLIST:New source name\nhttps://media.example/new")
        repository.playlist.value = linkedRecord(Uri.fromFile(sourceFile).toString())
        val viewModel = viewModel()
        try {
            runCurrent()
            viewModel.onAction(action = PlaylistDetailUiAction.Refresh)
            advanceUntilIdle()

            assertEquals(
                listOf(element = "https://media.example/new"),
                repository.replacementCalls.single().second.map { it.uri },
            )
            val playlist = (viewModel.state.value.playlistDataState as DataState.Success).value
            assertEquals(
                "Saved name",
                playlist?.name,
            )
            assertFalse(viewModel.state.value.isRefreshing)
            assertEquals(
                1,
                systemService.toasts.size,
            )
        } finally {
            sourceFile.delete()
        }
    }

    @Test
    fun timestampOnlyRefreshKeepsThePresentedRowsByReference() = runTest(context = dispatcher) {
        val record = linkedRecord(source = "file:///list.m3u")
        repository.playlist.value = record
        val viewModel = viewModel()
        runCurrent()

        val initial = viewModel.state.value
        repository.playlist.value = record.copy(
            items = record.items.map { it.copy() },
            lastRefreshedAt = 456L,
        )
        runCurrent()

        val refreshed = viewModel.state.value
        assertEquals(
            456L,
            refreshed.playlistDataState.result?.lastRefreshedAt,
        )
        assertSame(
            initial.sortedItems,
            refreshed.sortedItems,
        )
        assertSame(
            initial.visibleItems,
            refreshed.visibleItems,
        )

        repository.playlist.value = record.copy(
            items = record.items.map { it.copy(title = "Updated title") },
            lastRefreshedAt = 789L,
        )
        runCurrent()

        assertEquals(
            "Updated title",
            viewModel.state.value.visibleItems.single().displayTitle,
        )
    }

    @Test
    fun failedRefreshKeepsCachedItemsAndSkipsReplacement() = runTest(context = dispatcher) {
        repository.playlist.value = linkedRecord(source = "file:///missing/list.m3u")
        val viewModel = viewModel()
        runCurrent()

        viewModel.onAction(action = PlaylistDetailUiAction.Refresh)
        advanceUntilIdle()

        val playlist = (viewModel.state.value.playlistDataState as DataState.Success).value
        assertEquals(
            listOf(element = "https://media.example/cached"),
            playlist?.items?.map { it.uri },
        )
        assertTrue(repository.replacementCalls.isEmpty())
        assertFalse(viewModel.state.value.isRefreshing)
        assertEquals(
            1,
            systemService.toasts.size,
        )
    }

    @Test
    fun localRefreshIsIgnored() = runTest(context = dispatcher) {
        repository.playlist.value = linkedRecord(source = null).copy(type = PlaylistType.LOCAL)
        val viewModel = viewModel()
        runCurrent()

        viewModel.onAction(action = PlaylistDetailUiAction.Refresh)
        advanceUntilIdle()

        assertTrue(repository.replacementCalls.isEmpty())
        assertTrue(systemService.toasts.isEmpty())
    }

    @Test
    fun stagedRemovalsAreOnlyWrittenWhenSaved() = runTest(context = dispatcher) {
        val firstUri = "content://one"
        val secondUri = "content://two"
        mediaRepository.videos.add(Video.sample.copy(uriString = firstUri))
        mediaRepository.videos.add(Video.sample.copy(uriString = secondUri))
        val record = linkedRecord(source = null)
        val item = record.items.single()
        repository.playlist.value = record.copy(
            type = PlaylistType.LOCAL,
            items = listOf(
                item.copy(uri = firstUri),
                item.copy(
                    id = 2,
                    position = 1,
                    uri = secondUri,
                ),
            ),
        )
        val viewModel = viewModel()
        runCurrent()
        viewModel.onAction(PlaylistDetailUiAction.StageVideoRemoval(firstUri))
        runCurrent()
        assertTrue(viewModel.state.value.isRemoving)
        assertEquals(
            setOf(firstUri),
            viewModel.state.value.pendingRemovalUris,
        )
        viewModel.onAction(PlaylistDetailUiAction.DiscardVideoRemovals)
        runCurrent()
        assertFalse(viewModel.state.value.isRemoving)
        assertTrue(viewModel.state.value.pendingRemovalUris.isEmpty())
        assertTrue(repository.removalCalls.isEmpty())

        viewModel.onAction(PlaylistDetailUiAction.StageVideoRemoval(firstUri))
        viewModel.onAction(PlaylistDetailUiAction.StageVideoRemoval(secondUri))
        runCurrent()
        assertTrue(repository.removalCalls.isEmpty())

        repository.removalFailure = IllegalStateException("Save failed")
        viewModel.onAction(PlaylistDetailUiAction.SaveVideoRemovals)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.isRemoving)
        assertEquals(
            setOf(
                firstUri,
                secondUri,
            ),
            viewModel.state.value.pendingRemovalUris,
        )
        assertEquals(
            2,
            repository.playlist.value?.items?.size,
        )

        repository.removalFailure = null
        viewModel.onAction(PlaylistDetailUiAction.SaveVideoRemovals)
        advanceUntilIdle()
        assertEquals(
            setOf(
                firstUri,
                secondUri,
            ),
            repository.removalCalls.single(),
        )
        assertFalse(viewModel.state.value.isRemoving)
        assertTrue(viewModel.state.value.pendingRemovalUris.isEmpty())
        assertTrue(repository.playlist.value?.items.orEmpty().isEmpty())
    }

    @Test
    fun editAndDeleteOperateOnTheOpenPlaylist() = runTest(context = dispatcher) {
        repository.playlist.value = linkedRecord(source = null).copy(type = PlaylistType.LOCAL)
        var navigatedUp = false
        val viewModel = viewModel { navigatedUp = true }
        runCurrent()

        val artwork = PlaylistArtwork.Icon(icon = PlaylistIcon.STAR)
        viewModel.onAction(
            PlaylistDetailUiAction.EditPlaylist(
                name = "Renamed",
                artwork = artwork,
            ),
        )
        advanceUntilIdle()
        assertEquals(
            "Renamed",
            repository.playlist.value?.name,
        )
        assertEquals(
            artwork,
            repository.playlist.value?.artwork,
        )
        assertFalse(navigatedUp)

        viewModel.onAction(PlaylistDetailUiAction.DeletePlaylist)
        advanceUntilIdle()
        assertTrue(repository.playlist.value == null)
        assertTrue(navigatedUp)
    }

    @Test
    fun filePlaylistDeletionSurvivesGrantCleanupFailure() = runTest(context = dispatcher) {
        repository.playlist.value = linkedRecord(source = "content://playlist")
        repository.countFilePlaylistsFailure = IllegalStateException("Cleanup failed")
        var navigatedUp = false
        val viewModel = viewModel { navigatedUp = true }
        runCurrent()

        viewModel.onAction(PlaylistDetailUiAction.DeletePlaylist)
        advanceUntilIdle()

        assertTrue(repository.playlist.value == null)
        assertTrue(navigatedUp)
    }

    @Test
    fun sortingPreservesSavedOrderAndDraggingReturnsToDefault() = runTest(context = dispatcher) {
        val last = Video.sample.copy(
            uriString = "content://last",
            nameWithExtension = "Z.mp4",
        )
        val first = Video.sample.copy(
            uriString = "content://first",
            nameWithExtension = "A.mp4",
        )
        mediaRepository.videos.addAll(
            listOf(
                last,
                first,
            ),
        )
        val record = linkedRecord(source = null)
        val item = record.items.single()
        val storedItems = listOf(
            item.copy(
                uri = last.uriString,
                title = null,
            ),
            item.copy(
                id = 2,
                position = 1,
                uri = first.uriString,
                title = null,
            ),
        )
        repository.playlist.value = record.copy(
            type = PlaylistType.LOCAL,
            items = storedItems,
        )
        val sort = Sort(
            by = Sort.By.TITLE,
            order = Sort.Order.ASCENDING,
        )
        val viewModel = viewModel()
        runCurrent()

        viewModel.onAction(PlaylistDetailUiAction.ChangeSort(sort))
        runCurrent()
        val state = viewModel.state.value
        assertEquals(
            listOf(
                first.uriString,
                last.uriString,
            ),
            state.sortedItems?.map { it.uri },
        )
        assertEquals(
            storedItems,
            repository.playlist.value?.items,
        )
        assertEquals(
            null,
            repository.reorderedUris,
        )

        viewModel.onAction(PlaylistDetailUiAction.OnReorderClick)
        runCurrent()
        assertEquals(
            sort,
            viewModel.state.value.sort,
        )

        val draggedOrder = listOf(
            last.uriString,
            first.uriString,
        )
        viewModel.onAction(PlaylistDetailUiAction.ReplaceOrder(draggedOrder))
        runCurrent()
        assertEquals(
            draggedOrder,
            repository.reorderedUris,
        )
        assertEquals(
            Sort.DEFAULT_PLAYLIST_ORDER,
            preferencesRepository.applicationPreferences.value.playlistItemSorts[record.id],
        )
    }

    @Test
    fun playbackOfSelectedRowsUsesOnlyTheirEntryIdsInDisplayOrder() =
        runTest(context = dispatcher) {
            val record = linkedRecord(source = null)
            val first = record.items.single()
            repository.playlist.value = record.copy(
                items = listOf(
                    first,
                    first.copy(
                        id = 2,
                        position = 1,
                    ),
                    first.copy(
                        id = 3,
                        position = 2,
                    ),
                ),
            )
            val played = mutableListOf<Long>()
            val viewModel = viewModel(playSelected = { _, _, ids -> played.addAll(ids.toList()) })
            runCurrent()
            viewModel.onAction(PlaylistDetailUiAction.ToggleSelection(3))
            viewModel.onAction(PlaylistDetailUiAction.ToggleSelection(1))
            runCurrent()
            assertEquals(
                mapOf(
                    3L to 1,
                    1L to 2,
                ),
                viewModel.state.value.selectionNumbers,
            )
            viewModel.onAction(PlaylistDetailUiAction.PlaySelected)
            runCurrent()

            assertEquals(
                listOf(
                    1L,
                    3L,
                ),
                played,
            )
            assertTrue(viewModel.state.value.selectedItemIds.isEmpty())
        }

    @Test
    fun addingSelectedVideosToCheckedPlaylistsSubmitsOneBatch() = runTest(context = dispatcher) {
        val video = Video.sample.copy(uriString = "content://selected")
        mediaRepository.videos.add(video)
        val record = linkedRecord(source = null)
        repository.playlist.value = record.copy(
            type = PlaylistType.LOCAL,
            items = listOf(record.items.single().copy(uri = video.uriString)),
        )
        repository.playlists.value = listOf(
            7L,
            8L,
            9L,
        ).map { id ->
            PlaylistSummary(
                id = id,
                name = "Playlist $id",
                type = PlaylistType.LOCAL,
                itemCount = 0,
                lastRefreshedAt = null,
            )
        }
        val viewModel = viewModel()
        runCurrent()
        viewModel.onAction(PlaylistDetailUiAction.ToggleSelection(1))
        viewModel.onAction(PlaylistDetailUiAction.ShowSelectionTargets)
        runCurrent()

        viewModel.onAction(PlaylistDetailUiAction.TogglePlaylistTarget(7L))
        viewModel.onAction(PlaylistDetailUiAction.AddSelectedToPlaylists)
        runCurrent()
        assertTrue(repository.addVideosToPlaylistsCalls.isEmpty())
        viewModel.onAction(PlaylistDetailUiAction.TogglePlaylistTarget(8L))
        viewModel.onAction(PlaylistDetailUiAction.TogglePlaylistTarget(9L))
        viewModel.onAction(PlaylistDetailUiAction.AddSelectedToPlaylists)
        viewModel.onAction(PlaylistDetailUiAction.AddSelectedToPlaylists)
        runCurrent()

        assertEquals(
            listOf(
                setOf(
                    8L,
                    9L,
                ) to listOf(video.uriString),
            ),
            repository.addVideosToPlaylistsCalls,
        )
        assertTrue(viewModel.state.value.selectedItemIds.isEmpty())
        assertTrue(viewModel.state.value.checkedPlaylistIds.isEmpty())
    }

    @Test
    fun failedSelectionRemovalKeepsTheSelectionAndReorderClearsIt() =
        runTest(context = dispatcher) {
            val video = Video.sample.copy(uriString = "content://selected")
            mediaRepository.videos.add(video)
            val record = linkedRecord(source = null)
            repository.playlist.value = record.copy(
                type = PlaylistType.LOCAL,
                items = listOf(record.items.single().copy(uri = video.uriString)),
            )
            val viewModel = viewModel()
            runCurrent()
            viewModel.onAction(PlaylistDetailUiAction.ToggleSelection(1))
            repository.removalFailure = IllegalStateException("Could not remove")
            viewModel.onAction(PlaylistDetailUiAction.RemoveSelected)
            runCurrent()

            assertEquals(
                setOf(1L),
                viewModel.state.value.selectedItemIds,
            )
            assertTrue(viewModel.state.value.updateActionState is ActionState.Failed)
            viewModel.onAction(PlaylistDetailUiAction.EnterRemoveMode)
            runCurrent()
            assertTrue(viewModel.state.value.isRemoving)
            assertTrue(viewModel.state.value.selectedItemIds.isEmpty())
            viewModel.onAction(PlaylistDetailUiAction.ToggleSelection(1))
            runCurrent()
            assertTrue(viewModel.state.value.selectedItemIds.isEmpty())
        }

    private fun viewModel(
        playSelected: (Long, Uri, LongArray) -> Unit = { _, _, _ -> },
        navigateUp: () -> Unit = {},
    ) = PlaylistDetailViewModel(
        observePlaylist = ObservePlaylistUseCase(
            playlistRepository = repository,
            mediaRepository = mediaRepository,
        ),
        playlistRepository = repository,
        mediaRepository = mediaRepository,
        mediaOperationsService = null,
        preferencesRepository = preferencesRepository,
        documentPermissionManager = M3UDocumentPermissionManager(
            context = context,
            ioDispatcher = Dispatchers.Unconfined,
        ),
        m3uParser = M3UParser(
            context = context,
            Dispatchers.Unconfined,
        ),
        systemService = systemService,
        getSortedVideos = GetSortedVideosUseCase(
            mediaRepository = mediaRepository,
            preferencesRepository = FakePreferencesRepository(),
            defaultDispatcher = Dispatchers.Unconfined,
        ),
        defaultDispatcher = dispatcher,
        input = PlaylistDetailViewModel.Input(playlistId = 7),
        output = PlaylistDetailViewModel.Output(
            navigateUp = navigateUp,
            playPlaylist = { _, _, _, _ -> },
            playSelected = playSelected,
        ),
    )

    private fun linkedRecord(source: String?) = PlaylistRecord(
        id = 7,
        name = "Saved name",
        type = PlaylistType.M3U_FILE,
        source = source,
        items = listOf(
            element = PlaylistItemRecord(
                id = 1,
                position = 0,
                uri = "https://media.example/cached",
                title = "Cached",
            ),
        ),
        lastRefreshedAt = 123,
    )
}
