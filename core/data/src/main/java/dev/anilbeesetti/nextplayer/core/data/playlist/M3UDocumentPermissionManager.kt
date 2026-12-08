package dev.anilbeesetti.nextplayer.core.data.playlist

import android.content.Context
import android.content.Intent
import android.net.Uri
import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single

private data class PersistedM3UGrant(val uri: Uri, val newlyPersisted: Boolean)

@Single
class M3UDocumentPermissionManager(
    private val context: Context,
    @Named(DiQualifiers.IO_DISPATCHER)
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val grants = Mutex()

    suspend fun <T> save(
        uri: Uri,
        permissionError: (Throwable) -> Throwable,
        persist: suspend () -> T,
    ): T = grants.withLock {
        withContext(ioDispatcher + NonCancellable) {
            val grant = acquire(uri).getOrElse { throw permissionError(it) }
            try {
                persist()
            } catch (error: Throwable) {
                if (grant.newlyPersisted) {
                    try {
                        release(grant.uri)
                    } catch (cleanup: Exception) {
                        if (cleanup !== error) error.addSuppressed(cleanup)
                    }
                }
                throw error
            }
        }
    }

    suspend fun delete(uri: Uri, remove: suspend () -> Boolean) {
        grants.withLock {
            withContext(ioDispatcher + NonCancellable) {
                if (remove()) {
                    try {
                        release(uri)
                    } catch (_: Exception) {
                        // Deleting the playlist succeeds even if the provider rejects cleanup.
                    }
                }
            }
        }
    }

    private fun acquire(uri: Uri): Result<PersistedM3UGrant> = runCatching {
        val alreadyPersisted = context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission
        }
        if (!alreadyPersisted) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        PersistedM3UGrant(
            uri = uri,
            newlyPersisted = !alreadyPersisted,
        )
    }

    private fun release(uri: Uri) {
        try {
            context.contentResolver.releasePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            // The document provider may already have revoked the grant.
        }
    }
}
