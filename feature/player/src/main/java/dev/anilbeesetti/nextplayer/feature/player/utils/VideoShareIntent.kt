package dev.anilbeesetti.nextplayer.feature.player.utils

import android.content.ClipData
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import dev.anilbeesetti.nextplayer.core.common.extensions.getMediaContentUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun createVideoShareIntent(uri: Uri): Intent = Intent.createChooser(
    Intent(Intent.ACTION_SEND).apply {
        type = "video/*"
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        clipData = ClipData.newRawUri(
            null,
            uri,
        )
        putExtra(
            Intent.EXTRA_STREAM,
            uri,
        )
    },
    null,
)

internal fun Uri.isShareableVideo(): Boolean =
    scheme == ContentResolver.SCHEME_CONTENT || scheme == ContentResolver.SCHEME_FILE

internal suspend fun Context.sharePlayerVideo(uri: Uri): Boolean {
    val contentUri = when (uri.scheme) {
        ContentResolver.SCHEME_CONTENT -> uri

        // shortcut: unindexed files need an export path before they can be shared.
        ContentResolver.SCHEME_FILE ->
            withContext(Dispatchers.IO) { getMediaContentUri(uri) }

        else -> null
    } ?: return false
    return runCatching { startActivity(createVideoShareIntent(contentUri)) }.isSuccess
}
