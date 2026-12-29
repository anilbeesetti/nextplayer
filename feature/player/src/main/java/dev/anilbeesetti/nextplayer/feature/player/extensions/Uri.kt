package dev.anilbeesetti.nextplayer.feature.player.extensions

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import dev.anilbeesetti.nextplayer.core.common.extensions.getFilenameFromUri

private fun String.getSubtitleMime(): String = when (
    substringAfterLast(
        '.',
        "",
    ).lowercase()
) {
    "ssa", "ass" -> MimeTypes.TEXT_SSA
    "vtt" -> MimeTypes.TEXT_VTT
    "ttml", "xml", "dfxp" -> MimeTypes.APPLICATION_TTML
    else -> MimeTypes.APPLICATION_SUBRIP
}

val Uri.isSchemaContent: Boolean
    get() = ContentResolver.SCHEME_CONTENT.equals(
        other = scheme,
        ignoreCase = true,
    )

fun Context.uriToSubtitleConfiguration(
    uri: Uri,
    isSelected: Boolean = false,
    label: String? = null,
    filename: String? = null,
): MediaItem.SubtitleConfiguration {
    val subtitleFilename = filename ?: getFilenameFromUri(uri)
    return MediaItem.SubtitleConfiguration.Builder(uri).apply {
        setId(uri.toString())
        setMimeType(subtitleFilename.getSubtitleMime())
        setLabel(label ?: subtitleFilename)
        if (isSelected) setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
    }.build()
}

/** Accept the documented Uri[] and legacy clients sending an ArrayList<Uri>. */
@Suppress("DEPRECATION")
fun Bundle.getParcelableUriArray(key: String): List<Uri?>? = when (val value = get(key)) {
    is Array<*> -> value.map { it as? Uri }
    is ArrayList<*> -> value.map { it as? Uri }
    else -> null
}
