package dev.anilbeesetti.nextplayer.core.ui.components

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MicExternalOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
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
    collageVideoUris: List<String> = emptyList(),
    showCollagePlaceholder: Boolean = false,
) {
    if (artwork is PlaylistArtwork.Icon) {
        PlaylistIconArtwork(
            artwork = artwork,
            modifier = modifier,
        )
        return
    }
    if (artwork == null && (collageVideoUris.isNotEmpty() || showCollagePlaceholder)) {
        PlaylistCollage(
            artworkUris = collageVideoUris,
            modifier = modifier,
        )
        return
    }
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

    Crossfade(
        targetState = if (thumbnail == null) null else bitmap,
        modifier = modifier,
        animationSpec = tween(180),
        label = "Playlist cover",
    ) { image ->
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = NextIcons.Playlist,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                tint = tint,
            )
        }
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
        PlaylistIcon.HEADPHONES -> Icons.Rounded.Headphones
        PlaylistIcon.ALBUM -> Icons.Rounded.Album
        PlaylistIcon.MICROPHONE -> Icons.Rounded.MicExternalOn
        PlaylistIcon.SPEAKER -> Icons.Rounded.Speaker
        PlaylistIcon.PIANO -> Icons.Rounded.Piano
        PlaylistIcon.QUEUE -> Icons.AutoMirrored.Rounded.QueueMusic
    }

@Composable
private fun PlaylistCollage(artworkUris: List<String>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val covers = remember(artworkUris) {
        artworkUris.asSequence()
            .map { Uri.parse(it).normalizeScheme() }
            .filter {
                it.scheme == ContentResolver.SCHEME_CONTENT ||
                    it.scheme == ContentResolver.SCHEME_FILE ||
                    it.scheme == "https" || it.scheme == "http"
            }
            .take(4)
            .toList()
    }
    if (covers.isEmpty()) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.GridView,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxSize(0.45f),
            )
        }
    } else {
        BoxWithConstraints(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            val gap = 2.dp
            val side = minOf(
                maxWidth,
                maxHeight,
            )
            val tileSize = if (covers.size == 1) side else ((side - gap) / 2).coerceAtLeast(0.dp)
            val rows = when (covers.size) {
                3 -> listOf(
                    covers.take(1),
                    covers.drop(1),
                )

                else -> covers.chunked(if (covers.size == 4) 2 else 1)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { uri ->
                            Box(
                                modifier = Modifier
                                    .size(tileSize)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = NextIcons.Video,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(0.45f),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                AsyncImage(
                                    model = remember(
                                        context,
                                        uri,
                                    ) {
                                        ImageRequest.Builder(context)
                                            .data(uri)
                                            .crossfade(180)
                                            .build()
                                    },
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal suspend fun loadPlaylistCover(resolver: ContentResolver, uri: Uri): Bitmap =
    withContext(Dispatchers.IO) {
        require(uri.scheme == ContentResolver.SCHEME_CONTENT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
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
                    CoverDecodeSize.toFloat() / maxOf(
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
            decodeLegacyCover(
                resolver,
                uri,
            )
        }
    }

private fun decodeLegacyCover(resolver: ContentResolver, uri: Uri): Bitmap {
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
        inSampleSize = (Integer.highestOneBit((largestSide - 1) / CoverDecodeSize) * 2)
            .coerceAtLeast(1)
    }
    val bitmap = resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(
            it,
            null,
            options,
        )
    } ?: throw IOException("Could not read playlist image")
    val orientation = resolver.openInputStream(uri)?.use { stream ->
        try {
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } catch (_: IOException) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(
            -1f,
            1f,
        )

        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)

        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(
            1f,
            -1f,
        )

        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.setRotate(90f)
            matrix.postScale(
                -1f,
                1f,
            )
        }

        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)

        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.setRotate(270f)
            matrix.postScale(
                -1f,
                1f,
            )
        }

        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
    }
    if (matrix.isIdentity) return bitmap
    return Bitmap.createBitmap(
        bitmap,
        0,
        0,
        bitmap.width,
        bitmap.height,
        matrix,
        true,
    )
        .also { if (it !== bitmap) bitmap.recycle() }
}

internal suspend fun encodePlaylistCover(bitmap: Bitmap, crop: IntRect): String =
    withContext(Dispatchers.Default) {
        val size = crop.width.coerceAtMost(256)
        val thumbnail = Bitmap.createBitmap(
            size,
            size,
            Bitmap.Config.ARGB_8888,
        )
        try {
            Canvas(thumbnail).drawBitmap(
                bitmap,
                Rect(
                    crop.left,
                    crop.top,
                    crop.right,
                    crop.bottom,
                ),
                Rect(
                    0,
                    0,
                    size,
                    size,
                ),
                Paint(Paint.FILTER_BITMAP_FLAG),
            )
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
            thumbnail.recycle()
        }
    }

private const val CoverDecodeSize = 1536
