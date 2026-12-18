package dev.anilbeesetti.nextplayer.feature.player.subtitles

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import dev.anilbeesetti.nextplayer.core.common.extensions.convertToUTF8
import dev.anilbeesetti.nextplayer.core.common.extensions.getFilenameFromUri
import java.io.File
import java.nio.charset.Charset
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads two external subtitle files and stores their merged version in the app's own files so it
 * can be attached like any other side-loaded subtitle.
 *
 * Each video gets its own folder and each pair of source files its own sub folder, so the track
 * label only contains the two source file names and re-merging the same pair updates that track
 * instead of adding another one.
 */
object DualSubtitleFiles {

    private const val DIRECTORY_NAME = "dual_subtitles"
    private const val HASH_LENGTH = 12

    suspend fun merge(
        context: Context,
        mediaId: String,
        upperUri: Uri,
        lowerUri: Uri,
        charset: Charset? = null,
    ): File = withContext(Dispatchers.IO) {
        val upperName = context.fileName(uri = upperUri)
        val lowerName = context.fileName(uri = lowerUri)
        val srt = DualSubtitleMerger.mergeToSrt(
            upperText = context.readSubtitleText(
                uri = upperUri,
                charset = charset,
            ),
            lowerText = context.readSubtitleText(
                uri = lowerUri,
                charset = charset,
            ),
            upperFileName = upperName,
            lowerFileName = lowerName,
        )
        require(srt.isNotBlank()) { "No subtitle cues found" }

        val directory = File(
            File(
                File(
                    context.filesDir,
                    DIRECTORY_NAME,
                ),
                mediaId.hashCode().toUInt().toString(radix = 16),
            ),
            "${upperUri.shortHash()}-${lowerUri.shortHash()}",
        ).apply { mkdirs() }

        val file = File(
            directory,
            DualSubtitleMerger.trackFileName(
                upperName,
                lowerName,
            ),
        )
        // Older generated files are kept on purpose: a previously attached track may still point
        // at them, and deleting it would break subtitles for that video.
        // Always UTF-8: legacy charsets such as GBK cannot represent Thai text. The file name
        // carries the UTF-8 marker so later loads do not use the user's subtitle encoding.
        file.writeText(
            text = srt,
            charset = Charsets.UTF_8,
        )
        file
    }

    private suspend fun Context.readSubtitleText(uri: Uri, charset: Charset?): String {
        val utf8Uri = convertToUTF8(
            uri = uri,
            charset = charset,
        )
        return contentResolver.openInputStream(utf8Uri)
            ?.bufferedReader(charset = Charsets.UTF_8)
            ?.use { it.readText() }
            ?: throw IllegalStateException("Cannot read subtitle $uri")
    }

    // A file uri keeps its path encoded, so FileProvider and local media both need the real name.
    private fun Context.fileName(uri: Uri): String = if (ContentResolver.SCHEME_FILE.equals(
            uri.scheme,
            ignoreCase = true,
        )
    ) {
        uri.path?.let { File(it).name }.orEmpty()
    } else {
        getFilenameFromUri(uri = uri)
    }

    private fun Uri.shortHash(): String = MessageDigest.getInstance("SHA-256")
        .digest(toString().toByteArray(Charsets.UTF_8))
        .joinToString(separator = "") { byte -> "%02x".format(byte) }
        .take(HASH_LENGTH)
}
