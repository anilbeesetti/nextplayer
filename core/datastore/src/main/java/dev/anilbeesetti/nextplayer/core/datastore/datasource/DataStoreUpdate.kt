package dev.anilbeesetti.nextplayer.core.datastore.datasource

import androidx.datastore.core.DataStore
import dev.anilbeesetti.nextplayer.core.common.Logger
import kotlinx.coroutines.CancellationException

internal suspend fun <T> DataStore<T>.updateDataOrLog(
    tag: String,
    description: String,
    transform: suspend (T) -> T,
) {
    try {
        updateData(transform = transform)
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        Logger.logError(
            tag = tag,
            message = "Failed to update $description: $exception",
        )
    }
}
