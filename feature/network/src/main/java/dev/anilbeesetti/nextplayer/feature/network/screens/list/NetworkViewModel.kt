package dev.anilbeesetti.nextplayer.feature.network.screens.list

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.data.repository.NetworkConnectionRepository
import dev.anilbeesetti.nextplayer.core.media.network.keys.SshKeyStore
import dev.anilbeesetti.nextplayer.core.model.NetworkAuthentication
import dev.anilbeesetti.nextplayer.core.model.NetworkConnection
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.nameOrDateComparator
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import dev.anilbeesetti.nextplayer.core.ui.base.SavedListSort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel
import org.koin.core.annotation.Named

data class NetworkUiState(
    val sort: Sort = Sort(
        by = Sort.By.TITLE,
        order = Sort.Order.ASCENDING,
    ),
    val connections: List<NetworkConnection> = emptyList(),
    val isLoading: Boolean = true,
)

@KoinViewModel
class NetworkViewModel(
    private val repository: NetworkConnectionRepository,
    private val sshKeyStore: SshKeyStore,
    @InjectedParam internal var output: Output,
    savedStateHandle: SavedStateHandle = SavedStateHandle(),
    @Named(
        DiQualifiers.DEFAULT_DISPATCHER,
    ) defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : MviViewModel<NetworkUiState, NetworkAction>() {

    data class Output(
        val addConnection: () -> Unit,
        val editConnection: (Long) -> Unit,
        val openConnection: (Long) -> Unit,
        val openSettings: () -> Unit,
        val openStream: (Uri) -> Unit,
    )

    private val stateInternal = MutableStateFlow(value = NetworkUiState())
    private val listSort = SavedListSort(
        savedStateHandle,
        stateInternal.value.sort,
    )
    override val state: StateFlow<NetworkUiState> = stateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            repository.getConnections()
                .combine(listSort.changes) { items, sort ->
                    val sortedItems = items.sortedWith(
                        sort.nameOrDateComparator(
                            name = NetworkConnection::name,
                            createdAt = NetworkConnection::createdAt,
                            id = NetworkConnection::id,
                        ),
                    )
                    sort to sortedItems
                }
                .flowOn(defaultDispatcher)
                .collect { (sort, items) ->
                    stateInternal.update {
                        it.copy(
                            sort = sort,
                            connections = items,
                            isLoading = false,
                        )
                    }
                }
        }
    }

    override fun onAction(action: NetworkAction) {
        when (action) {
            is NetworkAction.ChangeSort -> listSort.update(action.sort)
            is NetworkAction.AddConnection -> output.addConnection()
            is NetworkAction.EditConnection -> output.editConnection(action.id)
            is NetworkAction.OpenConnection -> output.openConnection(action.id)
            is NetworkAction.OpenSettings -> output.openSettings()
            is NetworkAction.OpenStream -> output.openStream(action.uri)
            is NetworkAction.DeleteConnection -> deleteConnection(action.id)
        }
    }

    private fun deleteConnection(id: Long) {
        viewModelScope.launch {
            try {
                deleteConnectionAndCleanup(
                    id = id,
                    repository = repository,
                    sshKeyStore = sshKeyStore,
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // There is no deletion error UI yet; key cleanup restores the row before failure.
            }
        }
    }
}

sealed interface NetworkAction {
    data class ChangeSort(val sort: Sort) : NetworkAction
    data object AddConnection : NetworkAction
    data class EditConnection(val id: Long) : NetworkAction
    data class OpenConnection(val id: Long) : NetworkAction
    data object OpenSettings : NetworkAction
    data class OpenStream(val uri: Uri) : NetworkAction

    data class DeleteConnection(val id: Long) : NetworkAction
}

internal suspend fun deleteConnectionAndCleanup(
    id: Long,
    repository: NetworkConnectionRepository,
    sshKeyStore: SshKeyStore,
) {
    val connection = repository.getConnection(id = id) ?: return
    withContext(context = NonCancellable) {
        repository.delete(id = id)
        if (
            connection.authentication == NetworkAuthentication.SSH_KEY &&
            connection.privateKeyFileName.isNotBlank()
        ) {
            try {
                sshKeyStore.delete(connection.privateKeyFileName)
            } catch (keyFailure: Throwable) {
                try {
                    repository.upsert(connection = connection)
                } catch (rollbackFailure: Throwable) {
                    if (rollbackFailure !== keyFailure) {
                        keyFailure.addSuppressed(exception = rollbackFailure)
                    }
                }
                throw keyFailure
            }
        }
    }
}
