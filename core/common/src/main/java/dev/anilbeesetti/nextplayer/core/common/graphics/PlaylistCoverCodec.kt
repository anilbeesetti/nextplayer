package dev.anilbeesetti.nextplayer.core.common.graphics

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
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

suspend fun decodePlaylistThumbnail(thumbnail: String): Bitmap? = withContext(Dispatchers.Default) {
    try {
        val bytes = Base64.decode(
            thumbnail,
            Base64.NO_WRAP,
        )
        BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
        )
    } catch (_: IllegalArgumentException) {
        null
    }
}

suspend fun loadPlaylistCover(resolver: ContentResolver, uri: Uri): Bitmap =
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

suspend fun encodePlaylistCover(bitmap: Bitmap, crop: Rect): String =
    withContext(Dispatchers.Default) {
        val size = crop.width().coerceAtMost(256)
        val thumbnail = Bitmap.createBitmap(
            size,
            size,
            Bitmap.Config.ARGB_8888,
        )
        try {
            Canvas(thumbnail).drawBitmap(
                bitmap,
                crop,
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
