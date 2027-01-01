package dev.anilbeesetti.nextplayer.feature.network.screens.browse

import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.NetworkConnectionRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.media.network.NetworkClient
import dev.anilbeesetti.nextplayer.core.media.network.NetworkClientFactory
import dev.anilbeesetti.nextplayer.core.media.network.NetworkUri
import dev.anilbeesetti.nextplayer.core.media.network.isNetworkVideoFile
import dev.anilbeesetti.nextplayer.core.media.network.sftp.HostKeyMismatch
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.NetworkConnection
import dev.anilbeesetti.nextplayer.core.model.NetworkFile
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel
import org.koin.core.annotation.Named

data class NetworkBrowseUiState(
    val title: String = "",
    val files: List<NetworkFile> = emptyList(),
    val playbackHistory: Map<String, Video> = emptyMap(),
    val recentlyPlayedPath: String? = null,
    val preferences: ApplicationPreferences = ApplicationPreferences(),
    val appliedSort: Sort? = null,
    val isLoading: Boolean = true,
    val error: NetworkBrowseError? = null,
)

data class NetworkBrowseHostKeyMismatch(
    val trustedFingerprint: String,
    val presentedFingerprint: String,
)

data class NetworkBrowseError(
    val message: String?,
    val hostKeyMismatch: NetworkBrowseHostKeyMismatch? = null,
)

/**
 * Browses a single folder on a network connection. Each folder is its own navigation destination
 * (like the media picker), so back navigation returns to the already-loaded parent instantly.
 */
@KoinViewModel
class NetworkBrowseViewModel(
    @InjectedParam private val input: Input,
    @InjectedParam internal var output: Output,
    private val repository: NetworkConnectionRepository,
    private val clientFactory: NetworkClientFactory,
    mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    @Named(
        DiQualifiers.DEFAULT_DISPATCHER,
    ) defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : MviViewModel<NetworkBrowseUiState, NetworkBrowseAction>() {

    data class Input(val connectionId: Long, val path: String?)
    data class Output(
        val navigateUp: () -> Unit,
        val playVideos: (List<Uri>, Uri) -> Unit,
        val openFolder: (Long, String) -> Unit,
    )

    private val connectionId = input.connectionId
    private val path = input.path

    private val connection = MutableStateFlow<NetworkConnection?>(value = null)
    private var client: NetworkClient? = null
    private val currentPath = MutableStateFlow(path)

    private val directoryFiles = MutableStateFlow<List<NetworkFile>?>(null)

    private val stateInternal = MutableStateFlow(value = NetworkBrowseUiState())
    override val state: StateFlow<NetworkBrowseUiState> = stateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                flow = connection,
                mediaRepository.observePlaybackHistory(),
                currentPath,
            ) { conn, history, path ->
                val folderPrefix = path?.trimEnd('/').orEmpty()
                val playbackHistory = if (conn == null) {
                    emptyMap()
                } else {
                    history.mapNotNull { video ->
                        val uri = video.uriString.toUri()
                        if (!NetworkUri.isNetworkUri(uri = uri) ||
                            NetworkUri.connectionIdOf(uri = uri) != connectionId
                        ) {
                            return@mapNotNull null
                        }
                        val filePath = NetworkUri.filePathOf(
                            uri = uri,
                            conn.protocol,
                        )
                        if (uri != NetworkUri.build(
                                connection = conn,
                                filePath = filePath,
                            )
                        ) {
                            return@mapNotNull null
                        }
                        if (folderPrefix.isNotEmpty() &&
                            !filePath.startsWith(prefix = "$folderPrefix/")
                        ) {
                            return@mapNotNull null
                        }
                        filePath to video
                    }.toMap()
                }
                val recentlyPlayedPath = playbackHistory.maxByOrNull {
                    it.value.lastPlayedAt?.time ?: Long.MIN_VALUE
                }?.key
                playbackHistory to recentlyPlayedPath
            }.flowOn(defaultDispatcher).collect { (playbackHistory, recentlyPlayedPath) ->
                stateInternal.update {
                    it.copy(
                        playbackHistory = playbackHistory,
                        recentlyPlayedPath = recentlyPlayedPath,
                    )
                }
            }
        }
        viewModelScope.launch {
            preferencesRepository.applicationPreferences.collect { preferences ->
                stateInternal.update { it.copy(preferences = preferences) }
            }
        }
        viewModelScope.launch {
            val sorts = preferencesRepository.applicationPreferences
                .map(ApplicationPreferences::networkSort)
                .distinctUntilChanged()
            directoryFiles.combine(sorts) { files, sort ->
                val visibleFiles = files.orEmpty()
                    .filter { it.isDirectory || isNetworkVideoFile(it.name) }
                    .sortedWith(sort.networkFileComparator())
                Triple(
                    files,
                    sort,
                    visibleFiles,
                )
            }.flowOn(defaultDispatcher).collect { (source, sort, files) ->
                if (source != null && directoryFiles.value === source) {
                    stateInternal.update {
                        it.copy(
                            files = files,
                            appliedSort = sort,
                            isLoading = false,
                        )
                    }
                }
            }
        }
        connectAndLoad()
    }

    /** Loads the connection, (re)establishes the client, then lists the current folder. */
    private fun connectAndLoad() {
        stateInternal.update {
            it.copy(
                isLoading = true,
                error = null,
            )
        }
        viewModelScope.launch {
            val conn = connection.value ?: repository.getConnection(id = connectionId)
            if (conn == null) {
                stateInternal.update {
                    it.copy(
                        isLoading = false,
                        error = NetworkBrowseError(message = "Connection not found"),
                    )
                }
                return@launch
            }
            val activeClient =
                client ?: clientFactory.create(connection = conn).also { client = it }
            if (currentPath.value == null) currentPath.value = activeClient.rootPath
            connection.value = conn
            if (!activeClient.isConnected()) {
                val connected = activeClient.connect()
                if (connected.isFailure) {
                    stateInternal.update {
                        it.copy(
                            title = title(conn = conn),
                            isLoading = false,
                            error = connected.exceptionOrNull()?.toNetworkBrowseError(),
                        )
                    }
                    return@launch
                }
            }
            loadCurrent()
        }
    }

    private fun loadCurrent() {
        val client = client ?: return
        val conn = connection.value ?: return
        val path = currentPath.value ?: return
        directoryFiles.value = null
        stateInternal.update {
            it.copy(
                isLoading = true,
                error = null,
            )
        }
        viewModelScope.launch {
            client.listFiles(path = path).fold(
                onSuccess = { files ->
                    stateInternal.update { it.copy(title = title(conn = conn)) }
                    directoryFiles.value = files
                },
                onFailure = { e ->
                    stateInternal.update {
                        it.copy(
                            isLoading = false,
                            error = e.toNetworkBrowseError(),
                        )
                    }
                },
            )
        }
    }

    /** Root folder shows the connection name; nested folders show the last path segment. */
    private fun title(conn: NetworkConnection): String =
        path?.trimEnd('/')?.substringAfterLast(delimiter = '/')?.takeIf { it.isNotEmpty() }
            ?: conn.name

    override fun onAction(action: NetworkBrowseAction) {
        when (action) {
            is NetworkBrowseAction.NavigateUp -> output.navigateUp()

            is NetworkBrowseAction.OpenFolder -> output.openFolder(
                connectionId,
                action.file.path,
            )

            is NetworkBrowseAction.UpdateQuickSettings -> viewModelScope.launch {
                preferencesRepository.updateApplicationPreferences {
                    it.copy(
                        networkMediaLayoutMode = action.layoutMode,
                        networkSortBy = action.sort.by,
                        networkSortOrder = action.sort.order,
                    )
                }
            }

            is NetworkBrowseAction.Retry -> retry()

            is NetworkBrowseAction.PlayVideo -> playVideo(action.file)

            is NetworkBrowseAction.PlayAll -> stateInternal.value.files.firstOrNull {
                !it.isDirectory
            }?.let(block = ::playVideo)
        }
    }

    private fun retry() {
        if (currentPath.value == null || client?.isConnected() != true) {
            connectAndLoad()
        } else {
            loadCurrent()
        }
    }

    private fun playVideo(file: NetworkFile) {
        val conn = connection.value ?: return
        val videos = stateInternal.value.files.filter { !it.isDirectory }
        if (file !in videos) return
        output.playVideos(
            videos.map {
                NetworkUri.build(
                    connection = conn,
                    it.path,
                )
            },
            NetworkUri.build(
                connection = conn,
                file.path,
            ),
        )
    }

    override fun onCleared() {
        val client = client ?: return
        // Best-effort disconnect on a detached IO scope, since viewModelScope is already cancelled.
        CoroutineScope(Dispatchers.IO).launch { runCatching { client.disconnect() } }
    }
}

sealed interface NetworkBrowseAction {
    data object NavigateUp : NetworkBrowseAction
    data class OpenFolder(val file: NetworkFile) : NetworkBrowseAction

    data class UpdateQuickSettings(val layoutMode: MediaLayoutMode, val sort: Sort) :
        NetworkBrowseAction
    data object Retry : NetworkBrowseAction
    data class PlayVideo(val file: NetworkFile) : NetworkBrowseAction
    data object PlayAll : NetworkBrowseAction
}

private fun Throwable.toNetworkBrowseError(): NetworkBrowseError {
    val mismatch = generateSequence(seed = this) { it.cause }
        .filterIsInstance<HostKeyMismatch>()
        .firstOrNull()
    return NetworkBrowseError(
        message = message,
        hostKeyMismatch = mismatch?.let {
            NetworkBrowseHostKeyMismatch(
                trustedFingerprint = it.expectedFingerprint,
                presentedFingerprint = it.presentedFingerprint,
            )
        },
    )
}

private fun ApplicationPreferences.networkSort(): Sort = Sort(
    by = networkSortBy,
    order = networkSortOrder,
)
