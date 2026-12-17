package dev.anilbeesetti.nextplayer.feature.network.screens.browse

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import dev.anilbeesetti.nextplayer.core.data.repository.NetworkConnectionRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakePreferencesRepository
import dev.anilbeesetti.nextplayer.core.media.network.NetworkClient
import dev.anilbeesetti.nextplayer.core.media.network.NetworkClientFactory
import dev.anilbeesetti.nextplayer.core.media.network.NetworkUri
import dev.anilbeesetti.nextplayer.core.media.network.sftp.HostKeyMismatch
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.NetworkConnection
import dev.anilbeesetti.nextplayer.core.model.NetworkFile
import dev.anilbeesetti.nextplayer.core.model.NetworkProtocol
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.feature.network.MainDispatcherRule
import java.io.InputStream
import java.util.Date
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetworkBrowseViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `wrapped host key mismatch retains trusted and presented fingerprints`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val mismatch = HostKeyMismatch(
                expectedFingerprint = "SHA256:trusted",
                presentedFingerprint = "SHA256:presented",
            )
            val viewModel = viewModel(
                connectResult = Result.failure(
                    exception = IllegalStateException(
                        "SSH failed",
                        mismatch,
                    ),
                ),
            )

            advanceUntilIdle()

            assertEquals(
                NetworkBrowseError(
                    message = "SSH failed",
                    hostKeyMismatch = NetworkBrowseHostKeyMismatch(
                        trustedFingerprint = "SHA256:trusted",
                        presentedFingerprint = "SHA256:presented",
                    ),
                ),
                viewModel.state.value.error,
            )
        }

    @Test
    fun `ordinary connection error keeps its message without fingerprint details`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = viewModel(
                connectResult = Result.failure(
                    exception = IllegalStateException("Server unavailable"),
                ),
            )

            advanceUntilIdle()

            assertEquals(
                "Server unavailable",
                viewModel.state.value.error?.message,
            )
            assertNull(viewModel.state.value.error?.hostKeyMismatch)
        }

    @Test
    fun `play queues folder videos in display order and preserves selection`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val conn = connection().copy(protocol = NetworkProtocol.WEBDAV)
            val first = NetworkFile(
                name = "a #1.mp4",
                path = "Series/a #1.mp4",
                isDirectory = false,
            )
            val second = NetworkFile(
                name = "B.mp4",
                path = "Series/B.mp4",
                isDirectory = false,
            )
            val folder = NetworkFile(
                name = "Subfolder",
                path = "Series/Subfolder",
                isDirectory = true,
            )
            val requests = mutableListOf<Pair<List<Uri>, Uri>>()
            val viewModel = viewModel(
                conn = conn,
                files = listOf(
                    second,
                    folder,
                    NetworkFile(
                        name = "Notes.txt",
                        path = "Series/Notes.txt",
                        isDirectory = false,
                    ),
                    first,
                ),
                onPlayVideos = { uris, startUri -> requests.add(element = uris to startUri) },
            )
            advanceUntilIdle()

            viewModel.onAction(NetworkBrowseAction.PlayVideo(file = second))
            viewModel.onAction(action = NetworkBrowseAction.PlayAll)
            viewModel.onAction(NetworkBrowseAction.PlayVideo(file = folder))
            viewModel.onAction(
                NetworkBrowseAction.PlayVideo(
                    file = NetworkFile(
                        name = "Missing.mp4",
                        path = "Missing.mp4",
                        isDirectory = false,
                    ),
                ),
            )

            val queue = listOf(
                first,
                second,
            ).map {
                NetworkUri.build(
                    connection = conn,
                    it.path,
                )
            }
            assertEquals(
                listOf(
                    queue to queue[1],
                    queue to queue[0],
                ),
                requests,
            )
        }

    @Test
    fun `play all does nothing when the folder has no videos`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = viewModel(
                files = listOf(
                    element = NetworkFile(
                        name = "Subfolder",
                        path = "/Subfolder",
                        isDirectory = true,
                    ),
                ),
                onPlayVideos = { _, _ ->
                    error(message = "An empty folder must not start playback")
                },
            )
            advanceUntilIdle()

            viewModel.onAction(action = NetworkBrowseAction.PlayAll)
        }

    @Test
    fun `history tracks progress and descendants without mixing connections or sibling folders`() =
        runTest(mainDispatcherRule.testDispatcher) {
            NetworkProtocol.entries.forEach { protocol ->
                val conn = connection().copy(protocol = protocol)
                val path = if (protocol == NetworkProtocol.FTP ||
                    protocol == NetworkProtocol.SFTP
                ) {
                    "/Series"
                } else {
                    "Series"
                }
                val mediaRepository = FakeMediaRepository()
                val video = Video.sample.copy(
                    uriString = NetworkUri.build(
                        connection = conn,
                        filePath = "$path/Season #1/Episode 1.mp4",
                    ).toString(),
                    lastPlayedAt = Date(100),
                    playbackPosition = 250,
                    duration = 1_000,
                )
                mediaRepository.videos.addAll(
                    elements = listOf(
                        video,
                        video.copy(
                            uriString = NetworkUri.build(
                                conn.copy(id = 8),
                                filePath = "$path/Other.mp4",
                            ).toString(),
                            lastPlayedAt = Date(200),
                        ),
                        video.copy(
                            uriString = NetworkUri.build(
                                conn.copy(host = "other.example"),
                                filePath = "$path/Other.mp4",
                            ).toString(),
                            lastPlayedAt = Date(300),
                        ),
                        video.copy(
                            uriString = NetworkUri.build(
                                connection = conn,
                                filePath = "${path}2/Other.mp4",
                            ).toString(),
                            lastPlayedAt = Date(400),
                        ),
                        video.copy(
                            uriString = "content://media/external/video/media/1",
                            lastPlayedAt = Date(500),
                        ),
                    ),
                )
                val viewModel = viewModel(
                    conn = conn,
                    path = path,
                    mediaRepository = mediaRepository,
                    connectionDelayMillis = 1_000,
                )
                advanceUntilIdle()

                assertEquals(
                    setOf(element = "$path/Season #1/Episode 1.mp4"),
                    viewModel.state.value.playbackHistory.keys,
                )
                assertEquals(
                    "$path/Season #1/Episode 1.mp4",
                    viewModel.state.value.recentlyPlayedPath,
                )
                assertEquals(
                    0.25f,
                    viewModel.state.value.playbackHistory.values.single().playedPercentage,
                )

                val finished = video.copy(
                    uriString = NetworkUri.build(
                        connection = conn,
                        filePath = "$path/Episode 2.mp4",
                    ).toString(),
                    lastPlayedAt = Date(600),
                    playbackPosition = -1,
                )
                mediaRepository.videos.add(element = finished)
                mediaRepository.notifyMediaChanged()
                advanceUntilIdle()
                viewModel.onAction(action = NetworkBrowseAction.Retry)
                advanceUntilIdle()

                assertEquals(
                    "$path/Episode 2.mp4",
                    viewModel.state.value.recentlyPlayedPath,
                )
                assertEquals(
                    1f,
                    viewModel.state.value.playbackHistory["$path/Episode 2.mp4"]?.playedPercentage,
                )

                mediaRepository.videos.clear()
                mediaRepository.notifyMediaChanged()
                advanceUntilIdle()
                assertNull(viewModel.state.value.recentlyPlayedPath)
                assertTrue(viewModel.state.value.playbackHistory.isEmpty())
            }
        }

    @Test
    fun `display preferences update without reloading the folder`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val preferences = FakePreferencesRepository()
            preferences.updateApplicationPreferences {
                it.copy(
                    markLastPlayedMedia = false,
                    showPlayedProgress = false,
                )
            }
            val viewModel = viewModel(preferencesRepository = preferences)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.preferences.markLastPlayedMedia)
            assertFalse(viewModel.state.value.preferences.showPlayedProgress)

            preferences.updateApplicationPreferences {
                it.copy(
                    markLastPlayedMedia = true,
                    showPlayedProgress = true,
                )
            }
            advanceUntilIdle()

            assertTrue(viewModel.state.value.preferences.markLastPlayedMedia)
            assertTrue(viewModel.state.value.preferences.showPlayedProgress)
        }

    @Test
    fun `quick settings persist and reorder loaded files and playback without a network reload`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val preferences = FakePreferencesRepository()
            val conn = connection().copy(protocol = NetworkProtocol.WEBDAV)
            val small = NetworkFile(
                name = "Small.mp4",
                path = "small.mp4",
                isDirectory = false,
                size = 10,
            )
            val large = NetworkFile(
                name = "Large.mp4",
                path = "large.mp4",
                isDirectory = false,
                size = 100,
            )
            val folder = NetworkFile(
                name = "Folder",
                path = "folder",
                isDirectory = true,
            )
            var loads = 0
            val requests = mutableListOf<Pair<List<Uri>, Uri>>()
            val viewModel = viewModel(
                conn = conn,
                files = listOf(
                    small,
                    folder,
                    large,
                    NetworkFile(
                        name = "Notes.txt",
                        path = "notes.txt",
                        isDirectory = false,
                    ),
                ),
                preferencesRepository = preferences,
                onListFiles = { loads++ },
                onPlayVideos = { uris, startUri -> requests.add(element = uris to startUri) },
            )
            advanceUntilIdle()

            viewModel.onAction(
                NetworkBrowseAction.UpdateQuickSettings(
                    MediaLayoutMode.GRID,
                    sort = Sort(
                        Sort.By.SIZE,
                        Sort.Order.ASCENDING,
                    ),
                ),
            )
            advanceUntilIdle()

            assertEquals(
                listOf(
                    folder,
                    small,
                    large,
                ),
                viewModel.state.value.files,
            )
            assertEquals(
                MediaLayoutMode.GRID,
                preferences.applicationPreferences.value.networkMediaLayoutMode,
            )
            assertEquals(
                Sort.By.SIZE,
                preferences.applicationPreferences.value.networkSortBy,
            )
            assertEquals(
                Sort.By.TITLE,
                preferences.applicationPreferences.value.sortBy,
            )
            assertEquals(
                MediaLayoutMode.LIST,
                preferences.applicationPreferences.value.mediaLayoutMode,
            )
            viewModel.onAction(action = NetworkBrowseAction.PlayAll)
            val queue = listOf(
                small,
                large,
            ).map {
                NetworkUri.build(
                    connection = conn,
                    it.path,
                )
            }
            assertEquals(
                listOf(element = queue to queue.first()),
                requests,
            )

            preferences.updateApplicationPreferences {
                it.copy(networkSortOrder = Sort.Order.DESCENDING)
            }
            advanceUntilIdle()
            assertEquals(
                listOf(
                    folder,
                    large,
                    small,
                ),
                viewModel.state.value.files,
            )
            assertEquals(
                1,
                loads,
            )

            val reopened = viewModel(
                conn = conn,
                files = listOf(
                    small,
                    large,
                    folder,
                ),
                preferencesRepository = preferences,
            )
            advanceUntilIdle()
            assertEquals(
                listOf(
                    folder,
                    large,
                    small,
                ),
                reopened.state.value.files,
            )
            assertEquals(
                MediaLayoutMode.GRID,
                reopened.state.value.preferences.networkMediaLayoutMode,
            )
        }

    @Test
    fun `clearing waits for an in flight connection before disconnecting`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val finishConnect = CompletableDeferred<Unit>()
            val events = mutableListOf<String>()
            val viewModel = viewModel(
                onConnect = {
                    events += "connecting"
                    // Model a blocking socket operation that can complete after cancellation.
                    withContext(NonCancellable) { finishConnect.await() }
                    events += "connected"
                },
                onDisconnect = { events += "disconnected" },
                onListFiles = { events += "listing" },
            )
            val store = ViewModelStore()
            val provider = ViewModelProvider(
                store = store,
                factory = object : ViewModelProvider.Factory {
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        @Suppress("UNCHECKED_CAST")
                        return viewModel as T
                    }
                },
            )
            provider[NetworkBrowseViewModel::class.java]

            try {
                runCurrent()
                viewModel.onAction(action = NetworkBrowseAction.Retry)
                runCurrent()
                assertEquals(
                    listOf("connecting"),
                    events,
                )

                store.clear()
                runCurrent()
                assertEquals(
                    listOf("connecting"),
                    events,
                )
            } finally {
                store.clear()
                finishConnect.complete(Unit)
                runCurrent()
            }
            assertEquals(
                listOf(
                    "connecting",
                    "connected",
                    "disconnected",
                ),
                events,
            )
        }

    private fun viewModel(
        connectResult: Result<Unit> = Result.success(value = Unit),
        conn: NetworkConnection = connection(),
        path: String? = null,
        files: List<NetworkFile> = emptyList(),
        mediaRepository: FakeMediaRepository = FakeMediaRepository(),
        preferencesRepository: FakePreferencesRepository = FakePreferencesRepository(),
        onPlayVideos: (List<Uri>, Uri) -> Unit = { _, _ -> },
        connectionDelayMillis: Long = 0,
        onListFiles: () -> Unit = {},
        onConnect: suspend () -> Unit = {},
        onDisconnect: () -> Unit = {},
    ): NetworkBrowseViewModel {
        val client = FakeNetworkClient(
            connectResult = connectResult,
            files = files,
            onListFiles = onListFiles,
            onConnect = onConnect,
            onDisconnect = onDisconnect,
        )
        val factory = NetworkClientFactory { client }
        return NetworkBrowseViewModel(
            input = NetworkBrowseViewModel.Input(
                connectionId = conn.id,
                path = path,
            ),
            output = NetworkBrowseViewModel.Output(
                navigateUp = {},
                playVideos = onPlayVideos,
                openFolder = { _, _ -> },
            ),
            repository = FakeRepository(
                connection = conn,
                connectionDelayMillis = connectionDelayMillis,
            ),
            clientFactory = factory,
            mediaRepository = mediaRepository,
            preferencesRepository = preferencesRepository,
        )
    }

    private fun connection() = NetworkConnection(
        id = 7,
        name = "Media server",
        protocol = NetworkProtocol.SFTP,
        host = "sftp.example",
        username = "media",
        hostKeyFingerprint = "SHA256:trusted",
    )
}

private class FakeRepository(
    private val connection: NetworkConnection,
    private val connectionDelayMillis: Long,
) : NetworkConnectionRepository {
    override fun getConnections(): Flow<List<NetworkConnection>> =
        flowOf(value = listOf(element = connection))

    override suspend fun getConnection(id: Long): NetworkConnection {
        delay(timeMillis = connectionDelayMillis)
        return connection
    }

    override suspend fun upsert(connection: NetworkConnection): Long = error(message = "Not used")

    override suspend fun delete(id: Long) = error(message = "Not used")
}

private class FakeNetworkClient(
    private val connectResult: Result<Unit>,
    private val files: List<NetworkFile>,
    private val onListFiles: () -> Unit,
    private val onConnect: suspend () -> Unit,
    private val onDisconnect: () -> Unit,
) : NetworkClient {
    override val rootPath: String = "/"

    override suspend fun connect(): Result<Unit> {
        onConnect()
        return connectResult
    }

    override suspend fun disconnect() = onDisconnect()

    override fun isConnected(): Boolean = false

    override suspend fun listFiles(path: String): Result<List<NetworkFile>> {
        onListFiles()
        return Result.success(value = files)
    }

    override suspend fun fileSize(path: String): Long = error(message = "Not used")

    override suspend fun openStream(path: String, offset: Long): InputStream =
        error(message = "Not used")
}
