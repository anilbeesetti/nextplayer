package dev.anilbeesetti.nextplayer.feature.playlist.screens.list

import android.content.Context
import android.net.Uri
import com.sun.net.httpserver.HttpServer
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UDocumentPermissionManager
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UParser
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.domain.GetSortedVideosUseCase
import dev.anilbeesetti.nextplayer.core.media.sync.MediaSynchronizer
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistIcon
import dev.anilbeesetti.nextplayer.core.model.PlaylistItemRecord
import dev.anilbeesetti.nextplayer.core.model.PlaylistRecord
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.ui.base.ActionState
import dev.anilbeesetti.nextplayer.feature.playlist.FakePlaylistRepository
import dev.anilbeesetti.nextplayer.feature.playlist.FakeSystemService
import dev.anilbeesetti.nextplayer.feature.playlist.PlaylistFileActions
import java.net.InetSocketAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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
class PlaylistListViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var repository: FakePlaylistRepository
    private lateinit var systemService: FakeSystemService

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher = dispatcher)
        context = RuntimeEnvironment.getApplication()
        repository = FakePlaylistRepository()
        systemService = FakeSystemService()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun selectionTogglesWithoutOpeningRowsAndMergeUsesListOrder() = runTest(dispatcher) {
        seedPlaylists()
        val openedIds = mutableListOf<Long>()
        val viewModel = viewModel(openedIds)
        advanceUntilIdle()

        val second = viewModel.state.value.playlists.last()
        viewModel.onAction(PlaylistUiAction.ToggleSelection(second.id))
        viewModel.onAction(PlaylistUiAction.OnPlaylistClick(second))
        assertTrue(viewModel.state.value.selectedIds.isEmpty())
        assertTrue(openedIds.isEmpty())

        viewModel.onAction(PlaylistUiAction.SelectAll)
        viewModel.onAction(PlaylistUiAction.ShowBatchDialog(PlaylistBatchDialog.MERGE))
        viewModel.onAction(PlaylistUiAction.MergeSelection("Combined"))
        advanceUntilIdle()

        assertEquals(
            listOf(
                "content://first",
                "content://second",
            ),
            repository.createdUris,
        )
        assertEquals(
            listOf(repository.createdId),
            openedIds,
        )
        assertTrue(viewModel.state.value.selectedIds.isEmpty())
        assertTrue(repository.deletedIds.isEmpty())
    }

    @Test
    fun failedBulkDeleteKeepsTheRemainingSelectionForRetry() = runTest(dispatcher) {
        seedPlaylists()
        repository.deleteFailureId = 2L
        val viewModel = viewModel(mutableListOf())
        advanceUntilIdle()
        viewModel.onAction(PlaylistUiAction.SelectAll)
        viewModel.onAction(PlaylistUiAction.ShowBatchDialog(PlaylistBatchDialog.DELETE))
        viewModel.onAction(PlaylistUiAction.DeleteSelection)
        viewModel.onAction(PlaylistUiAction.DeleteSelection)
        advanceUntilIdle()

        assertEquals(
            listOf(1L),
            repository.deletedIds,
        )
        assertEquals(
            setOf(2L),
            viewModel.state.value.selectedIds,
        )
        assertEquals(
            PlaylistBatchDialog.DELETE,
            viewModel.state.value.batchDialog,
        )
        assertTrue(viewModel.state.value.batchError != null)
        repository.deleteFailureId = null
        viewModel.onAction(PlaylistUiAction.DeleteSelection)
        advanceUntilIdle()

        assertEquals(
            listOf(
                1L,
                2L,
            ),
            repository.deletedIds,
        )
        assertTrue(viewModel.state.value.selectedIds.isEmpty())
        assertEquals(
            null,
            viewModel.state.value.batchDialog,
        )
    }

    private fun seedPlaylists() {
        repository.playlists.value = listOf(
            "first",
            "second",
        ).mapIndexed { index, name ->
            val id = index + 1L
            repository.records[id] = PlaylistRecord(
                id = id,
                name = name,
                type = PlaylistType.LOCAL,
                source = null,
                items = listOf(
                    PlaylistItemRecord(
                        id,
                        0,
                        "content://$name",
                    ),
                ),
                lastRefreshedAt = null,
            )
            PlaylistSummary(
                id,
                name,
                PlaylistType.LOCAL,
                1,
                null,
                createdAt = id,
            )
        }
    }

    @Test
    fun urlLoadsDraftThenCreatesWithEditedNameAndArtwork() = runTest(context = dispatcher) {
        val server = playlistServer()
        val openedIds = mutableListOf<Long>()
        val viewModel = viewModel(openedIds = openedIds)
        val source = "http://127.0.0.1:${server.address.port}/News_List.m3u"
        try {
            viewModel.onAction(PlaylistUiAction.LoadM3UUrl(url = source))
            advanceUntilIdle()

            assertEquals(
                PlaylistCreationDialog.M3U_REVIEW,
                viewModel.state.value.creationDialog,
            )
            val draft = checkNotNull(viewModel.state.value.importedM3U)
            assertEquals(
                "News List",
                draft.playlist.playlistName,
            )
            assertEquals(
                "Live news",
                draft.playlist.items.single().title,
            )
            assertTrue(repository.createM3UCalls.isEmpty())
            assertTrue(openedIds.isEmpty())

            val artwork = PlaylistArtwork.Icon(icon = PlaylistIcon.MUSIC)
            viewModel.onAction(
                PlaylistUiAction.CreateImportedM3U(
                    "My news",
                    artwork,
                ),
            )
            advanceUntilIdle()

            val call = repository.createM3UCalls.single()
            assertEquals(
                artwork,
                call.artwork,
            )
            assertEquals(
                draft.playlist.items,
                call.playlist.items,
            )
            assertEquals(
                PlaylistType.M3U_URL,
                call.type,
            )
            assertEquals(
                source,
                call.source,
            )
            assertEquals(
                "My news",
                call.playlist.playlistName,
            )
            assertEquals(
                listOf(element = "https://media.example/live"),
                call.playlist.items.map { it.uri },
            )
            assertEquals(
                listOf(element = 42L),
                openedIds,
            )
            assertEquals(
                PlaylistCreationDialog.NONE,
                viewModel.state.value.creationDialog,
            )
            assertTrue(viewModel.state.value.saveActionState is ActionState.Success)
            assertTrue(systemService.toasts.isEmpty())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun urlPersistenceFailureRemainsInlineAndDoesNotNavigate() = runTest(context = dispatcher) {
        val server = playlistServer()
        repository.createM3UFailure = IllegalStateException("Database unavailable")
        val openedIds = mutableListOf<Long>()
        val viewModel = viewModel(openedIds = openedIds)
        try {
            viewModel.onAction(
                PlaylistUiAction.LoadM3UUrl(
                    url = "http://127.0.0.1:${server.address.port}/News_List.m3u",
                ),
            )
            advanceUntilIdle()

            viewModel.onAction(
                PlaylistUiAction.CreateImportedM3U(
                    "News List",
                    null,
                ),
            )
            advanceUntilIdle()

            assertEquals(
                PlaylistCreationDialog.M3U_REVIEW,
                viewModel.state.value.creationDialog,
            )
            assertTrue(viewModel.state.value.saveActionState is ActionState.Failed)
            assertEquals(
                "Database unavailable",
                viewModel.state.value.saveActionState.errorMessage,
            )
            assertTrue(openedIds.isEmpty())
            assertTrue(systemService.toasts.isEmpty())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun duplicateLoadRequestsDoNotCreatePlaylists() = runTest(context = dispatcher) {
        val server = playlistServer()
        val viewModel = viewModel(openedIds = mutableListOf())
        val source = "http://127.0.0.1:${server.address.port}/News_List.m3u"
        try {
            viewModel.onAction(PlaylistUiAction.LoadM3UUrl(url = source))
            viewModel.onAction(PlaylistUiAction.LoadM3UUrl(url = source))
            advanceUntilIdle()

            assertEquals(
                PlaylistCreationDialog.M3U_REVIEW,
                viewModel.state.value.creationDialog,
            )
            assertTrue(repository.createM3UCalls.isEmpty())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun fileLoadsPrefilledDraftAndDismissDoesNotPersistIt() = runTest(context = dispatcher) {
        val file = context.cacheDir.resolve("Sample.m3u")
        file.writeText(
            "#EXTM3U\n#PLAYLIST:Imported file\n#EXTINF:30,Local item\n" +
                "https://media.example/file",
        )
        val openedIds = mutableListOf<Long>()
        val viewModel = viewModel(openedIds)

        viewModel.onAction(PlaylistUiAction.LoadM3UFile(Uri.fromFile(file)))
        advanceUntilIdle()

        assertEquals(
            PlaylistCreationDialog.M3U_REVIEW,
            viewModel.state.value.creationDialog,
        )
        val draft = checkNotNull(viewModel.state.value.importedM3U)
        assertEquals(
            PlaylistType.M3U_FILE,
            draft.type,
        )
        assertEquals(
            "Imported file",
            draft.playlist.playlistName,
        )
        assertEquals(
            "Local item",
            draft.playlist.items.single().title,
        )
        assertEquals(
            30,
            draft.playlist.items.single().duration,
        )

        viewModel.onAction(PlaylistUiAction.DismissCreation)
        assertEquals(
            PlaylistCreationDialog.NONE,
            viewModel.state.value.creationDialog,
        )
        assertEquals(
            null,
            viewModel.state.value.importedM3U,
        )
        assertTrue(repository.createM3UCalls.isEmpty())
        assertTrue(openedIds.isEmpty())
    }

    private fun viewModel(openedIds: MutableList<Long>) = PlaylistListViewModel(
        playlistRepository = repository,
        m3uParser = M3UParser(
            context = context,
            Dispatchers.Unconfined,
        ),
        documentPermissionManager = M3UDocumentPermissionManager(
            context = context,
            ioDispatcher = Dispatchers.Unconfined,
        ),
        mediaSynchronizer = FakeMediaSynchronizer,
        systemService = systemService,
        getSortedVideos = GetSortedVideosUseCase(
            FakeMediaRepository(),
            FakePreferencesRepository(),
            Dispatchers.Unconfined,
        ),
        playlistFileActions = PlaylistFileActions(
            context,
            FakeMediaRepository(),
        ),
        defaultDispatcher = dispatcher,
        output = PlaylistListViewModel.Output(
            openPlaylist = openedIds::add,
            openSettings = {},
        ),
    )

    private fun playlistServer(): HttpServer = HttpServer.create(
        InetSocketAddress(0),
        0,
    ).apply {
        createContext("/News_List.m3u") { exchange ->
            val body = "#EXTM3U\n#EXTINF:-1,Live news\nhttps://media.example/live"
                .encodeToByteArray()
            exchange.sendResponseHeaders(
                200,
                body.size.toLong(),
            )
            exchange.responseBody.use { it.write(body) }
        }
        start()
    }

    private object FakeMediaSynchronizer : MediaSynchronizer {
        override suspend fun refresh(path: String?): Boolean = true

        override fun startSync() = Unit

        override fun stopSync() = Unit
    }
}
