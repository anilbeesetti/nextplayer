package dev.anilbeesetti.nextplayer.feature.playlist

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.model.PlaylistRecord
import dev.anilbeesetti.nextplayer.core.model.Video
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory

@Factory
class PlaylistFileActions(
    private val context: Context,
    private val mediaRepository: MediaRepository,
) {
    suspend fun export(playlists: List<PlaylistRecord>, folder: Uri) = withContext(Dispatchers.IO) {
        require(playlists.isNotEmpty())
        val resolver = context.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(
            folder,
            DocumentsContract.getTreeDocumentId(folder),
        )
        val videos = mediaRepository.observeVideos().first().associateBy(Video::uriString)
        for (playlist in playlists) {
            val uri = checkNotNull(
                DocumentsContract.createDocument(
                    resolver,
                    parent,
                    "audio/x-mpegurl",
                    playlist.fileName(),
                ),
            )
            try {
                checkNotNull(resolver.openOutputStream(uri)).bufferedWriter().use {
                    writePlaylist(
                        playlist,
                        videos,
                        it,
                    )
                }
            } catch (error: Exception) {
                runCatching {
                    DocumentsContract.deleteDocument(
                        resolver,
                        uri,
                    )
                }
                throw error
            }
        }
    }

    suspend fun share(playlists: List<PlaylistRecord>) {
        require(playlists.isNotEmpty())
        val uri = withContext(Dispatchers.IO) {
            val videos = mediaRepository.observeVideos().first().associateBy(Video::uriString)
            val root = File(
                context.cacheDir,
                "shared-playlists",
            ).apply { mkdirs() }
            // Give recipients time to open an earlier share before cleaning up its archive.
            val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
            root.listFiles()?.filter {
                it.lastModified() < cutoff
            }?.forEach { it.deleteRecursively() }
            val directory = File(
                root,
                UUID.randomUUID().toString(),
            ).apply { check(mkdir()) }
            val file = File(
                directory,
                "Playlists.zip",
            )
            try {
                ZipOutputStream(file.outputStream().buffered()).use { archive ->
                    val writer = archive.bufferedWriter()
                    for (playlist in playlists) {
                        archive.putNextEntry(ZipEntry(playlist.fileName()))
                        writePlaylist(
                            playlist,
                            videos,
                            writer,
                        )
                        writer.flush()
                        archive.closeEntry()
                    }
                }
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file,
                )
            } catch (error: Exception) {
                directory.deleteRecursively()
                throw error
            }
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(
                Intent.EXTRA_STREAM,
                uri,
            )
            clipData = ClipData.newRawUri(
                null,
                uri,
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(
                send,
                null,
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

private fun PlaylistRecord.fileName(): String {
    val safeName = name.filter { it.isLetterOrDigit() || it in " -_" }
        .trim().take(80).ifBlank { "Playlist" }
    return "$safeName-$id.m3u"
}

internal fun writePlaylist(
    playlist: PlaylistRecord,
    videos: Map<String, Video>,
    output: Appendable,
) {
    output.appendLine("#EXTM3U")
    output.appendLine("#PLAYLIST:${playlist.name.onOneLine()}")
    for (item in playlist.items) {
        val video = videos[item.uri]
        val uri =
            video?.path?.takeIf { it.startsWith('/') }?.let { File(it).toURI().toASCIIString() }
                ?: item.uri
        if ('\n' in uri || '\r' in uri) continue
        val duration = video?.duration?.div(1000) ?: item.duration.toLong()
        val title = item.title ?: video?.nameWithExtension.orEmpty()
        output.append("#EXTINF:$duration")
        item.tvgLogo?.let {
            output.appendAttribute(
                "tvg-logo",
                it,
            )
        }
        item.groupTitle?.let {
            output.appendAttribute(
                "group-title",
                it,
            )
        }
        output.appendLine(",${title.onOneLine()}")
        output.appendLine(uri)
    }
}

private fun Appendable.appendAttribute(name: String, value: String) {
    val quote = if ('"' in value && '\'' !in value) '\'' else '"'
    val escaped = value.onOneLine().replace(
        quote,
        ' ',
    )
    append(" $name=$quote$escaped$quote")
}

private fun String.onOneLine(): String = replace(
    '\n',
    ' ',
).replace(
    '\r',
    ' ',
)
