package dev.anilbeesetti.nextplayer.core.media.services

import android.net.Uri
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.annotation.ChecksSdkIntAtLeast
import java.io.File
import kotlinx.coroutines.flow.Flow

interface MediaOperationsService {
    fun initialize(activity: ComponentActivity)
    suspend fun deleteMedia(uris: List<Uri>, permanently: Boolean = false): Boolean

    /**
     * Permanently deletes [uris] without any system confirmation dialog. This needs the
     * "All files access" permission, which is requested on first use.
     *
     * @return the result of the deletion, or null when direct deletion isn't available
     * (permission not granted, or not supported), so the caller can fall back to [deleteMedia].
     */
    suspend fun deleteMediaWithoutPrompt(uris: List<Uri>): Boolean? = null
    suspend fun restoreMedia(uris: List<Uri>): Boolean
    suspend fun renameMedia(uri: Uri, to: String): Boolean
    suspend fun shareMedia(uris: List<Uri>)
    suspend fun moveMedia(targets: Map<Uri, File>): Map<Uri, File?>

    fun transferMedia(uris: List<Uri>, folderUri: Uri, mode: TransferMode): Flow<TransferEvent>

    companion object {
        @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.R)
        fun willSystemAsksForDeleteConfirmation(): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

        @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.R)
        fun supportsTrash(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    }
}

enum class TransferMode { COPY, MOVE }

sealed interface TransferEvent {
    data class Progress(val progress: TransferProgress) : TransferEvent
    data class Completed(val result: TransferResult) : TransferEvent
}

data class TransferProgress(
    val totalFiles: Int,
    val currentIndex: Int = 0,
    val currentName: String? = null,
    val currentBytesCopied: Long = 0,
    val currentBytesTotal: Long = 0,
    val overallBytesCopied: Long = 0,
    val overallBytesTotal: Long = 0,
) {
    val currentFraction: Float?
        get() = if (currentBytesTotal > 0) {
            (currentBytesCopied.toFloat() / currentBytesTotal).coerceIn(
                minimumValue = 0f,
                maximumValue = 1f,
            )
        } else {
            null
        }

    val overallFraction: Float
        get() = if (overallBytesTotal > 0) {
            (overallBytesCopied.toFloat() / overallBytesTotal).coerceIn(
                minimumValue = 0f,
                maximumValue = 1f,
            )
        } else if (totalFiles > 0) {
            (currentIndex.toFloat() / totalFiles).coerceIn(
                minimumValue = 0f,
                maximumValue = 1f,
            )
        } else {
            0f
        }
}

data class TransferResult(
    val succeeded: Int,
    val failed: Int,
    val sameFolderSkipped: Int = 0,
    val originalsNotDeleted: Boolean = false,
)
