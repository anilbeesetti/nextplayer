package dev.anilbeesetti.nextplayer.core.media.sync

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import coil3.ImageLoader
import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.common.extensions.getStorageVolumes
import dev.anilbeesetti.nextplayer.core.common.extensions.scanPaths
import dev.anilbeesetti.nextplayer.core.common.extensions.scanStorage
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.database.converter.UriListConverter
import dev.anilbeesetti.nextplayer.core.database.dao.MediumStateDao
import dev.anilbeesetti.nextplayer.core.database.dao.PlaylistDao
import dev.anilbeesetti.nextplayer.core.media.services.MediaService
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single

@Single
class LocalMediaSynchronizer(
    private val mediumStateDao: MediumStateDao,
    private val playlistDao: PlaylistDao,
    private val imageLoader: ImageLoader,
    private val mediaService: MediaService,
    @Named(DiQualifiers.APPLICATION_SCOPE) private val applicationScope: CoroutineScope,
    private val context: Context,
) : MediaSynchronizer {

    private var mediaSyncingJob: Job? = null
    private var finishedFilesJob: Job? = null
    private var outdatedFilesJob: Job? = null

    override suspend fun refresh(path: String?): Boolean = path?.let {
        context.scanPaths(paths = listOf(element = path))
    }
        ?: context.getStorageVolumes().all { context.scanStorage(it.path) }

    override fun startSync() {
        startScanningFinishedFiles()
        if (mediaSyncingJob?.isActive == true) return
        mediaSyncingJob = mediaService.observeVideoUris()
            .onEach { uris -> updateMedia(uris = uris) }
            .catch {
                // A failed MediaStore query is not a complete snapshot. Leave stored state alone;
                // startSync can retry after storage permission or the provider becomes available.
            }
            .launchIn(scope = applicationScope)
    }

    override fun stopSync() {
        mediaSyncingJob?.cancel()
        finishedFilesJob?.cancel()
    }

    override fun scanOutdatedFiles() {
        if (outdatedFilesJob?.isActive == true || !context.hasStoragePermission()) return
        outdatedFilesJob = applicationScope.launch {
            try {
                context.scanPaths(paths = outdatedVideoPaths(videos = mediaService.fetchVideos()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The next app start or return tries again.
                e.printStackTrace()
            }
        }
    }

    private fun startScanningFinishedFiles() {
        if (finishedFilesJob?.isActive == true) return
        finishedFilesJob = finishedVideoFiles(folders = mediaService.observeVideoFolderPaths())
            .onEach { path -> context.scanPaths(paths = listOf(element = path)) }
            // As above: startSync retries once the provider is available again.
            .catch {}
            .launchIn(scope = applicationScope)
    }

    private fun Context.hasStoragePermission(): Boolean = ContextCompat.checkSelfPermission(
        this,
        storagePermission,
    ) ==
        PackageManager.PERMISSION_GRANTED

    private suspend fun updateMedia(uris: Set<String>) = withContext(Dispatchers.Default) {
        if (!context.hasStoragePermission()) return@withContext

        playlistDao.removeMissingLocalItems(existingUris = uris)

        val (wantedMediaStates, unwantedMediaStates) = mediumStateDao.getAll().first().partition {
            it.uriString in uris ||
                !ContentResolver.SCHEME_CONTENT.equals(
                    it.uriString.toUri().scheme,
                    ignoreCase = true,
                )
        }

        mediumStateDao.delete(unwantedMediaStates.map { it.uriString })

        // Delete unwanted thumbnails
        unwantedMediaStates.forEach { mediaState ->
            try {
                imageLoader.diskCache?.remove(mediaState.uriString)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Release external subtitle uri permission if not used by any other media
        launch {
            val currentMediaExternalSubs = wantedMediaStates.flatMap {
                UriListConverter.fromStringToList(it.externalSubs)
            }.toSet()

            unwantedMediaStates.onEach { mediaState ->
                for (sub in UriListConverter.fromStringToList(mediaState.externalSubs)) {
                    if (sub !in currentMediaExternalSubs) {
                        try {
                            context.contentResolver.releasePersistableUriPermission(
                                sub,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION,
                            )
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
            }
        }
    }
}
