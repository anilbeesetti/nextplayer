package dev.anilbeesetti.nextplayer.core.ui.components

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistIcon
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PlaylistArtworkImage(
    artwork: PlaylistArtwork?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val thumbnail = (artwork as? PlaylistArtwork.Image)?.thumbnail
    val bitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = thumbnail,
    ) {
        value = null
        if (thumbnail != null) {
            value = withContext(Dispatchers.Default) {
                try {
                    val bytes = Base64.decode(
                        thumbnail,
                        Base64.NO_WRAP,
                    )
                    BitmapFactory.decodeByteArray(
                        bytes,
                        0,
                        bytes.size,
                    )?.asImageBitmap()
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
        }
    }

    val image = bitmap
    if (thumbnail != null && image != null) {
        Image(
            bitmap = image,
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop,
        )
    } else {
        Icon(
            imageVector =
                (artwork as? PlaylistArtwork.Icon)?.icon?.imageVector ?: NextIcons.Playlist,
            contentDescription = null,
            modifier = modifier,
            tint = tint,
        )
    }
}

internal val PlaylistIcon.imageVector
    get() = when (this) {
        PlaylistIcon.MOVIE -> NextIcons.Movie
        PlaylistIcon.FOLDER -> NextIcons.Folder
        PlaylistIcon.CAMERA -> Icons.Rounded.PhotoCamera
        PlaylistIcon.MUSIC -> Icons.Rounded.MusicNote
        PlaylistIcon.STAR -> Icons.Rounded.Star
        PlaylistIcon.HEART -> Icons.Rounded.Favorite
    }

internal suspend fun loadPlaylistThumbnail(resolver: ContentResolver, uri: Uri): String =
    withContext(Dispatchers.IO) {
        require(uri.scheme == ContentResolver.SCHEME_CONTENT)
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(
                ImageDecoder.createSource(
                    resolver,
                    uri,
                ),
            ) {
                    decoder,
                    info,
                    _,
                ->
                val scale = (
                    ThumbnailSize.toFloat() / maxOf(
                        info.size.width,
                        info.size.height,
                    )
                    ).coerceAtMost(1f)
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1),
                )
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(
                    it,
                    null,
                    bounds,
                )
            }
            val largestSide = maxOf(
                bounds.outWidth,
                bounds.outHeight,
            )
            if (largestSide <= 0) throw IOException("Invalid playlist image")
            val options = BitmapFactory.Options().apply {
                inSampleSize = Integer.highestOneBit((largestSide / ThumbnailSize).coerceAtLeast(1))
            }
            resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(
                    it,
                    null,
                    options,
                )
            }
                ?: throw IOException("Could not read playlist image")
        }
        val largestSide = maxOf(
            bitmap.width,
            bitmap.height,
        )
        val thumbnail = if (largestSide > ThumbnailSize) {
            val scale = ThumbnailSize.toFloat() / largestSide
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            bitmap
        }
        try {
            val output = ByteArrayOutputStream()
            if (!thumbnail.compress(
                    Bitmap.CompressFormat.JPEG,
                    82,
                    output,
                )
            ) {
                throw IOException("Could not encode playlist image")
            }
            Base64.encodeToString(
                output.toByteArray(),
                Base64.NO_WRAP,
            )
        } finally {
            if (thumbnail !== bitmap) thumbnail.recycle()
            bitmap.recycle()
        }
    }

private const val ThumbnailSize = 256
