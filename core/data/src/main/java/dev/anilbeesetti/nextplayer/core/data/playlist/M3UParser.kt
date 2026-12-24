package dev.anilbeesetti.nextplayer.core.data.playlist

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.model.M3UPlaylist
import dev.anilbeesetti.nextplayer.core.model.M3UPlaylistItem
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory
import org.koin.core.annotation.Named

internal sealed interface M3USource {
    val fallbackName: String

    data class Remote(val uri: URI, override val fallbackName: String) : M3USource

    data class Document(val uri: Uri, override val fallbackName: String) : M3USource
}

private data class PendingEntryMetadata(
    val title: String? = null,
    val duration: Int = M3UPlaylistItem.UNKNOWN_DURATION,
    val tvgLogo: String? = null,
    val groupTitle: String? = null,
)

sealed interface M3UUrlProgress {
    data object Connecting : M3UUrlProgress
    data class Downloading(val percent: Int?) : M3UUrlProgress
    data object ReadingEntries : M3UUrlProgress
}

@Factory
class M3UParser(
    private val context: Context,
    @Named(DiQualifiers.IO_DISPATCHER)
    private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun parseUrl(
        url: String,
        onProgress: ((M3UUrlProgress) -> Unit)? = null,
    ): Result<M3UPlaylist> = withContext(context = ioDispatcher) {
        resultCatching {
            val sourceUri = parseM3UHttpSource(url)
                ?: throw IllegalArgumentException("M3U URL must use HTTP or HTTPS")
            val connection = URL(sourceUri.toString()).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = NETWORK_TIMEOUT_MILLIS
                connection.readTimeout = NETWORK_TIMEOUT_MILLIS
                connection.instanceFollowRedirects = true
                onProgress?.invoke(M3UUrlProgress.Connecting)
                val status = connection.responseCode
                if (status !in 200..299) {
                    throw IOException("HTTP $status while reading M3U playlist")
                }
                val finalUri = connection.url.toURI()
                val input = connection.inputStream
                val trackedInput = if (onProgress != null) {
                    ensureActive()
                    val length = connection.getHeaderField("Content-Length")?.toLongOrNull()
                        ?.takeIf { it > 0 && connection.contentEncoding == null }
                    val initialPercent = if (length == null) null else 0
                    onProgress(M3UUrlProgress.Downloading(initialPercent))
                    input.withDownloadProgress(length) { percent ->
                        onProgress(M3UUrlProgress.Downloading(percent))
                    }
                } else {
                    input
                }
                val content = trackedInput.bufferedReader(Charsets.UTF_8).use { it.readText() }
                ensureActive()
                onProgress?.invoke(M3UUrlProgress.ReadingEntries)
                parseContent(
                    content = content,
                    source = M3USource.Remote(
                        uri = finalUri,
                        fallbackName = finalUri.sourceName(),
                    ),
                ).getOrThrow()
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun parseUri(uri: Uri): Result<M3UPlaylist> = withContext(context = ioDispatcher) {
        resultCatching {
            require(uri.isReadableDocumentUri()) {
                "M3U file must use a content URI or an absolute file URI"
            }
            val content = context.contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: throw IOException("Unable to open M3U document")
            parseContent(
                content = content,
                source = M3USource.Document(
                    uri = uri,
                    fallbackName = context.queryDisplayName(uri = uri)
                        ?: uri.lastPathSegment
                        ?: DEFAULT_PLAYLIST_NAME,
                ),
            ).getOrThrow()
        }
    }

    internal fun parseContent(content: String, source: M3USource): Result<M3UPlaylist> =
        runCatching {
            val normalizedContent = content.removePrefix(prefix = "\uFEFF")
            require(
                normalizedContent.lineSequence().none {
                    it.trim().startsWith(
                        prefix = "#EXT-X-",
                        ignoreCase = true,
                    )
                },
            ) { "HLS manifests cannot be imported as M3U playlists" }

            val entries = mutableListOf<M3UPlaylistItem>()
            var playlistName: String? = null
            var pending = PendingEntryMetadata()

            normalizedContent.lineSequence().forEach { rawLine ->
                val line = rawLine.trim()
                when {
                    line.isEmpty() -> Unit

                    line.startsWith(
                        prefix = "#PLAYLIST:",
                        ignoreCase = true,
                    ) -> {
                        if (playlistName == null) {
                            playlistName =
                                line.substringAfter(delimiter = ':').trim().ifBlank { null }
                        }
                    }

                    line.startsWith(
                        prefix = "#EXTINF:",
                        ignoreCase = true,
                    ) ->
                        pending =
                            line.parseExtInf()

                    line.startsWith(
                        prefix = "#EXTIMG:",
                        ignoreCase = true,
                    ) -> {
                        if (pending.tvgLogo == null) {
                            pending = pending.copy(
                                tvgLogo = line.substringAfter(delimiter = ':').trim().ifBlank {
                                    null
                                },
                            )
                        }
                    }

                    line.startsWith(char = '#') -> Unit

                    else -> {
                        val resolvedUri = resolveMediaUri(
                            rawValue = line,
                            source = source,
                        )
                        if (resolvedUri != null) {
                            entries += M3UPlaylistItem(
                                uri = resolvedUri,
                                title = pending.title ?: deriveItemTitle(uri = resolvedUri),
                                tvgLogo = pending.tvgLogo?.let {
                                    resolveArtworkUri(
                                        rawValue = it,
                                        source = source,
                                    )
                                },
                                duration = pending.duration,
                                groupTitle = pending.groupTitle,
                            )
                        }
                        pending = PendingEntryMetadata()
                    }
                }
            }

            require(entries.isNotEmpty()) { "M3U playlist contains no playable entries" }
            M3UPlaylist(
                playlistName = playlistName ?: derivePlaylistName(source = source),
                items = entries,
            )
        }

    private companion object {
        const val NETWORK_TIMEOUT_MILLIS = 15_000
        const val DEFAULT_PLAYLIST_NAME = "M3U Playlist"
    }
}

fun isValidM3UHttpSource(url: String): Boolean = parseM3UHttpSource(url) != null

private val httpSchemes = setOf(
    "http",
    "https",
)

private fun parseM3UHttpSource(url: String): URI? = runCatching { URI(url.trim()) }
    .getOrNull()?.takeIf { it.isValidNetworkUri(schemes = httpSchemes) }

private suspend fun InputStream.withDownloadProgress(
    contentLength: Long?,
    onProgress: (Int) -> Unit,
): InputStream {
    val context = currentCoroutineContext()
    return object : FilterInputStream(this) {
        private var bytesRead = 0L
        private var lastPercent = 0

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            context.ensureActive()
            val count = super.read(
                buffer,
                offset,
                length,
            )
            context.ensureActive()
            if (count > 0 && contentLength != null) {
                bytesRead += count
                val percent = (bytesRead.toDouble() / contentLength * 100).toInt().coerceAtMost(100)
                if (percent != lastPercent) {
                    lastPercent = percent
                    onProgress(percent)
                }
            }
            return count
        }
    }
}

private val extInfAttribute = Regex(
    pattern = """([A-Za-z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s,]+))""",
)

private fun String.parseExtInf(): PendingEntryMetadata {
    val metadata = substringAfter(delimiter = ':')
    val commaIndex = metadata.firstUnquotedComma()
    val attributeSection = if (commaIndex >= 0) {
        metadata.substring(
            startIndex = 0,
            endIndex = commaIndex,
        )
    } else {
        metadata
    }
    val attributes = attributeSection.parseAttributes()
    val commaTitle = if (commaIndex >= 0) {
        metadata.substring(startIndex = commaIndex + 1).trim()
    } else {
        ""
    }
    val duration = signedIntegerAtStart
        .find(attributeSection.trim())
        ?.value
        ?.toIntOrNull()
        ?: M3UPlaylistItem.UNKNOWN_DURATION
    return PendingEntryMetadata(
        title = commaTitle.ifBlank { attributes["tvg-name"].orEmpty() }.ifBlank { null },
        duration = duration,
        tvgLogo = attributes["tvg-logo"]?.takeIf(predicate = String::isNotBlank)
            ?: attributes["logo"]?.takeIf(predicate = String::isNotBlank),
        groupTitle = attributes["group-title"]?.takeIf(predicate = String::isNotBlank),
    )
}

private fun String.parseAttributes(): Map<String, String> =
    extInfAttribute.findAll(input = this).associate { match ->
        val value = match.groupValues.drop(
            n = 2,
        ).firstOrNull(predicate = String::isNotEmpty).orEmpty()
        match.groupValues[1].lowercase(Locale.ROOT) to value
    }

private fun String.firstUnquotedComma(): Int {
    var quote: Char? = null
    forEachIndexed { index, char ->
        when {
            quote == null && (char == '\'' || char == '"') -> quote = char
            quote == char -> quote = null
            quote == null && char == ',' -> return index
        }
    }
    return -1
}

private fun resolveMediaUri(rawValue: String, source: M3USource): String? = resolveUri(
    rawValue = rawValue,
    source = source,
    acceptedSchemes = MEDIA_SCHEMES,
)

private fun resolveArtworkUri(rawValue: String, source: M3USource): String? = resolveUri(
    rawValue = rawValue,
    source = source,
    acceptedSchemes = ARTWORK_SCHEMES,
)

private fun resolveUri(
    rawValue: String,
    source: M3USource,
    acceptedSchemes: Set<String>,
): String? = runCatching {
    val entry = rawValue.toUriOrNull() ?: return null
    if (!entry.isAbsolute &&
        entry.path.orEmpty().split('/').any { it == "." || it == ".." || '\\' in it }
    ) {
        return null
    }
    val resolved = when {
        entry.isAbsolute -> entry

        source is M3USource.Remote -> source.uri.resolve(entry)

        source is M3USource.Document &&
            source.uri.scheme.equals(
                ContentResolver.SCHEME_FILE,
                ignoreCase = true,
            ) -> {
            val segments = entry.path?.split('/').orEmpty()
            if (segments.any { it.isEmpty() || it == "." || it == ".." || '\\' in it }) return null
            URI(source.uri.toString()).resolve(entry)
        }

        else -> return null
    }
    resolved.validated(acceptedSchemes = acceptedSchemes)
}.getOrNull()

private fun URI.validated(acceptedSchemes: Set<String>): String? {
    val normalizedScheme = scheme?.lowercase(Locale.ROOT) ?: return null
    if (normalizedScheme !in acceptedSchemes) return null
    if (path.orEmpty().split('/').any { it == "." || it == ".." || '\\' in it }) return null
    return when (normalizedScheme) {
        "http", "https", "rtsp" -> toString().takeIf { !isOpaque && !host.isNullOrBlank() }

        "content" -> toString().takeIf {
            !isOpaque && !rawAuthority.isNullOrBlank() && path?.trim('/')?.isNotBlank() == true
        }

        "file" -> toString().takeIf {
            !isOpaque &&
                rawAuthority.isNullOrBlank() &&
                !path.isNullOrBlank() &&
                path.startsWith(char = '/')
        }

        else -> null
    }
}

private fun String.toUriOrNull(): URI? = runCatching { URI(this) }
    .recoverCatching {
        require(value = ':' !in this && '\\' !in this)
        URI(
            null,
            null,
            this,
            null,
        )
    }
    .recoverCatching {
        val uri = URI(
            replace(
                oldValue = " ",
                newValue = "%20",
            ),
        )
        require(uri.isAbsolute)
        uri
    }
    .getOrNull()

private fun URI.isValidNetworkUri(schemes: Set<String>): Boolean =
    scheme?.lowercase(Locale.ROOT) in schemes && !isOpaque && !host.isNullOrBlank()

private fun Uri.isReadableDocumentUri(): Boolean = when {
    scheme.equals(
        ContentResolver.SCHEME_CONTENT,
        ignoreCase = true,
    ) ->
        !authority.isNullOrBlank()

    scheme.equals(
        ContentResolver.SCHEME_FILE,
        ignoreCase = true,
    ) ->
        !path.isNullOrBlank() && path.orEmpty().startsWith(char = '/')

    else -> false
}

private fun Context.queryDisplayName(uri: Uri): String? = runCatching {
    contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null,
    )?.use { cursor ->
        val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (nameColumn >= 0 && cursor.moveToFirst()) cursor.getString(nameColumn) else null
    }
}.getOrNull()?.takeIf(predicate = String::isNotBlank)

private fun derivePlaylistName(source: M3USource): String =
    source.fallbackName.cleanPlaylistName().ifBlank { "M3U Playlist" }

private fun URI.sourceName(): String =
    rawPath?.substringAfterLast(delimiter = '/')?.decodePathSegment().orEmpty()
        .ifBlank { host.orEmpty() }
        .ifBlank { "M3U Playlist" }

private fun String.cleanPlaylistName(): String = decodePathSegment()
    .replace(
        regex = Regex(pattern = "(?i)\\.m3u8?$"),
        replacement = "",
    )
    .replace(
        oldChar = '_',
        newChar = ' ',
    )
    .replace(
        oldChar = '-',
        newChar = ' ',
    )
    .trim()

private fun deriveItemTitle(uri: String): String = runCatching {
    val parsed = URI(uri)
    parsed.rawPath
        ?.substringAfterLast(delimiter = '/')
        ?.decodePathSegment()
        ?.substringBeforeLast(
            delimiter = '.',
            missingDelimiterValue = parsed.rawPath.substringAfterLast(
                delimiter = '/',
            ).decodePathSegment(),
        )
        ?.replace(
            oldChar = '_',
            newChar = ' ',
        )
        ?.replace(
            oldChar = '-',
            newChar = ' ',
        )
        ?.trim()
        .orEmpty()
}.getOrDefault(defaultValue = "").ifBlank { uri.substringAfterLast(delimiter = '/').take(n = 80) }

private fun String.decodePathSegment(): String = runCatching {
    URLDecoder.decode(
        replace(
            oldValue = "+",
            newValue = "%2B",
        ),
        Charsets.UTF_8.name(),
    )
}.getOrDefault(defaultValue = this)

private inline fun <T> resultCatching(block: () -> T): Result<T> = try {
    Result.success(value = block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (error: Exception) {
    Result.failure(exception = error)
}

private val MEDIA_SCHEMES = setOf(
    "http",
    "https",
    "rtsp",
    "content",
    "file",
)
private val ARTWORK_SCHEMES = setOf(
    "http",
    "https",
    "content",
    "file",
)
private val signedIntegerAtStart = Regex(pattern = """^[+-]?\d+""")
