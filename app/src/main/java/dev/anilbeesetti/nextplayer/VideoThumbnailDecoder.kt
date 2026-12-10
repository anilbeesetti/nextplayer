package dev.anilbeesetti.nextplayer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.os.Build.VERSION.SDK_INT
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.get
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.decode.ContentMetadata
import coil3.decode.DecodeResult
import coil3.decode.DecodeUtils
import coil3.decode.Decoder
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.request.maxBitmapSize
import coil3.size.Precision
import coil3.size.Size
import coil3.size.pxOrElse
import coil3.toAndroidUri
import coil3.util.component1
import coil3.util.component2
import dev.anilbeesetti.nextplayer.core.ui.coil.videoFrameTimeMillis
import io.github.anilbeesetti.nextlib.mediainfo.MediaThumbnailRetriever
import kotlin.math.abs
import kotlin.math.roundToInt
import okio.FileSystem

class VideoThumbnailDecoder(
    private val source: ImageSource,
    private val options: Options,
    private val strategy: ThumbnailStrategy,
    private val diskCache: Lazy<DiskCache?>,
) : Decoder {

    private val diskCacheKey: String
        get() {
            val key = options.diskCacheKey ?: run {
                val metadata = source.metadata
                when {
                    metadata is ContentMetadata -> metadata.uri.toAndroidUri().toString()
                    source.fileSystem === FileSystem.SYSTEM -> source.file().toFile().path
                    else -> error(message = "Not supported")
                }
            }
            return options.videoFrameTimeMillis?.let { "video-frame:$it:$key" } ?: key
        }

    @OptIn(ExperimentalCoilApi::class)
    override suspend fun decode(): DecodeResult {
        readFromDiskCache()?.use { snapshot ->
            val file = snapshot.data.toFile()

            // Read cached image dimensions (no pixel allocation)
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            file.inputStream().use {
                BitmapFactory.decodeStream(
                    it,
                    null,
                    boundsOpts,
                )
            }
            val cachedWidth = boundsOpts.outWidth
            val cachedHeight = boundsOpts.outHeight

            // Determine what size the caller actually wants
            val requestedWidth = options.size.width.pxOrElse { 0 }
            val requestedHeight = options.size.height.pxOrElse { 0 }

            // Cache is sufficient only if requested size <= cached size (or size is unspecified)
            val cacheIsSufficient = (requestedWidth == 0 || requestedWidth <= cachedWidth) &&
                (requestedHeight == 0 || requestedHeight <= cachedHeight)

            if (cacheIsSufficient) {
                val dstSize = computeDstSize(
                    srcWidth = cachedWidth,
                    srcHeight = cachedHeight,
                )
                val sampledBitmap = file.inputStream().use { BitmapFactory.decodeStream(it) }
                val normalizedBitmap = normalizeBitmap(
                    inBitmap = sampledBitmap,
                    srcWidth = cachedWidth,
                    srcHeight = cachedHeight,
                    dstSize = dstSize,
                )
                return DecodeResult(
                    image = normalizedBitmap.toDrawable(options.context.resources).asImage(),
                    isSampled = DecodeUtils.computeSizeMultiplier(
                        srcWidth = cachedWidth,
                        srcHeight = cachedHeight,
                        dstWidth = normalizedBitmap.width,
                        dstHeight = normalizedBitmap.height,
                        scale = options.scale,
                        maxSize = options.maxBitmapSize,
                    ) < 1.0,
                )
            }
        }

        // Cache miss OR cache insufficient: decode fresh thumbnail
        val rawBitmap = options.videoFrameTimeMillis?.let(::decodeVideoFrame) ?: decodeThumbnail()

        val srcWidth = rawBitmap.width
        val srcHeight = rawBitmap.height
        val dstSize = computeDstSize(
            srcWidth = srcWidth,
            srcHeight = srcHeight,
        )
        val scaledBitmap = normalizeBitmap(
            inBitmap = rawBitmap,
            srcWidth = srcWidth,
            srcHeight = srcHeight,
            dstSize = dstSize,
        )

        writeToDiskCache(inBitmap = scaledBitmap)

        return DecodeResult(
            image = scaledBitmap.toDrawable(options.context.resources).asImage(),
            isSampled = DecodeUtils.computeSizeMultiplier(
                srcWidth = srcWidth,
                srcHeight = srcHeight,
                dstWidth = scaledBitmap.width,
                dstHeight = scaledBitmap.height,
                scale = options.scale,
                maxSize = options.maxBitmapSize,
            ) < 1.0,
        )
    }

    private fun decodeThumbnail(): Bitmap = MediaMetadataRetriever().use { nativeRetriever ->
        MediaThumbnailRetriever().use { ffmpegRetriever ->
            val systemRetriever = runCatching {
                nativeRetriever.apply { setDataSource(source = source) }
            }.getOrNull()
            val fallbackRetriever = try {
                ffmpegRetriever.setDataSource(source = source)
                ffmpegRetriever
            } catch (_: IllegalArgumentException) {
                // Either reader can reject a source the other one supports.
                null
            }

            // First, try to get embedded picture (album art/metadata thumbnail)
            val embeddedPicture =
                runCatching { systemRetriever?.embeddedPicture }.getOrNull()
                    ?: fallbackRetriever?.getEmbeddedPicture()
            val embeddedPictureBitmap = embeddedPicture?.let { pictureBytes ->
                BitmapFactory.decodeByteArray(
                    pictureBytes,
                    0,
                    pictureBytes.size,
                )
            }

            if (embeddedPictureBitmap != null) return@use embeddedPictureBitmap

            val videoDuration = runCatching {
                systemRetriever?.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.takeIf { it > 0 }
            }.getOrNull() ?: fallbackRetriever?.durationMillis ?: 0L

            fun frameAt(timeUs: Long): Bitmap? =
                runCatching { systemRetriever?.getFrameAtTime(timeUs) }.getOrNull()
                    ?: fallbackRetriever?.getFrameAtTime(timeUs)

            return@use when (strategy) {
                is ThumbnailStrategy.FirstFrame -> {
                    frameAt(0)
                }

                is ThumbnailStrategy.FrameAtPercentage -> {
                    val timeUs = (videoDuration * strategy.percentage * 1000).toLong()
                    frameAt(timeUs)
                }

                is ThumbnailStrategy.Hybrid -> {
                    val firstFrame = frameAt(0)
                    if (firstFrame == null || isSolidColor(bitmap = firstFrame)) {
                        val timeUs = (videoDuration * strategy.percentage * 1000).toLong()
                        frameAt(timeUs)
                    } else {
                        firstFrame
                    }
                }
            } ?: throw IllegalStateException("Failed to get video thumbnail.")
        }
    }

    private fun decodeVideoFrame(timeMillis: Long): Bitmap =
        MediaMetadataRetriever().use { retriever ->
            retriever.setDataSource(source)
            val timeMicros = Math.multiplyExact(
                timeMillis,
                1_000L,
            )
            val width = options.size.width.pxOrElse { 0 }
            val height = options.size.height.pxOrElse { 0 }
            val scaledFrame = if (SDK_INT >= 27 && width > 0 && height > 0) {
                runCatching {
                    retriever.getScaledFrameAtTime(
                        timeMicros,
                        MediaMetadataRetriever.OPTION_CLOSEST,
                        width,
                        height,
                    )
                }.getOrNull()
            } else {
                null
            }
            // The FFmpeg thumbnail fallback currently seeks to a keyframe.
            scaledFrame ?: checkNotNull(
                retriever.getFrameAtTime(
                    timeMicros,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                ),
            ) { "Failed to decode video frame at ${timeMillis}ms." }
        }

    private fun MediaMetadataRetriever.setDataSource(source: ImageSource) {
        val metadata = source.metadata
        when {
            metadata is ContentMetadata -> {
                setDataSource(
                    options.context,
                    metadata.uri.toAndroidUri(),
                )
            }

            source.fileSystem === FileSystem.SYSTEM -> {
                setDataSource(source.file().toFile().path)
            }

            else -> error(message = "Not supported")
        }
    }

    private fun MediaThumbnailRetriever.setDataSource(source: ImageSource) {
        val metadata = source.metadata
        when {
            metadata is ContentMetadata -> {
                // MediaStore can grant URI access to trashed videos while their paths
                // are inaccessible. Reuse the descriptor Coil already opened.
                setDataSource(metadata.assetFileDescriptor.parcelFileDescriptor)
            }

            source.fileSystem === FileSystem.SYSTEM -> {
                setDataSource(source.file().toFile().path)
            }

            else -> error(message = "Not supported")
        }
    }

    private fun readFromDiskCache(): DiskCache.Snapshot? =
        if (options.diskCachePolicy.readEnabled) {
            diskCache.value?.openSnapshot(key = diskCacheKey)
        } else {
            null
        }

    private fun writeToDiskCache(inBitmap: Bitmap) {
        if (!options.diskCachePolicy.writeEnabled) return
        val editor = diskCache.value?.openEditor(key = diskCacheKey) ?: return
        try {
            editor.data.toFile().outputStream().use { output ->
                inBitmap.compress(
                    Bitmap.CompressFormat.JPEG,
                    90,
                    output,
                )
            }
            editor.commit()
        } catch (_: Exception) {
            runCatching { editor.abort() }
        }
    }

    private fun normalizeBitmap(
        inBitmap: Bitmap,
        srcWidth: Int,
        srcHeight: Int,
        dstSize: Size,
    ): Bitmap {
        val scale = DecodeUtils.computeSizeMultiplier(
            srcWidth = srcWidth,
            srcHeight = srcHeight,
            dstWidth = dstSize.width.pxOrElse { inBitmap.width },
            dstHeight = dstSize.height.pxOrElse { inBitmap.height },
            scale = options.scale,
            maxSize = options.maxBitmapSize,
        ).toFloat()

        if (scale == 1f) return inBitmap

        val dstWidth = (scale * inBitmap.width).roundToInt()
        val dstHeight = (scale * inBitmap.height).roundToInt()

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val outBitmap = createBitmap(
            width = dstWidth,
            height = dstHeight,
            config =
                inBitmap.config ?: Bitmap.Config.ARGB_8888,
        )
        outBitmap.applyCanvas {
            scale(
                scale,
                scale,
            )
            drawBitmap(
                inBitmap,
                0f,
                0f,
                paint,
            )
        }
        inBitmap.recycle()
        return outBitmap
    }

    @OptIn(ExperimentalCoilApi::class)
    private fun computeDstSize(srcWidth: Int, srcHeight: Int): Size {
        if (srcWidth <= 0 || srcHeight <= 0) return Size.ORIGINAL

        val (dstWidth, dstHeight) = DecodeUtils.computeDstSize(
            srcWidth = srcWidth,
            srcHeight = srcHeight,
            targetSize = options.size,
            scale = options.scale,
            maxSize = options.maxBitmapSize,
        )
        val rawScale = DecodeUtils.computeSizeMultiplier(
            srcWidth = srcWidth,
            srcHeight = srcHeight,
            dstWidth = dstWidth,
            dstHeight = dstHeight,
            scale = options.scale,
            maxSize = options.maxBitmapSize,
        )
        val finalScale = if (options.precision == Precision.INEXACT) {
            rawScale.coerceAtMost(maximumValue = 1.0)
        } else {
            rawScale
        }
        return Size(
            (finalScale * srcWidth).roundToInt(),
            (finalScale * srcHeight).roundToInt(),
        )
    }

    class Factory(private val thumbnailStrategy: () -> ThumbnailStrategy) : Decoder.Factory {
        override fun create(
            result: SourceFetchResult,
            options: Options,
            imageLoader: ImageLoader,
        ): Decoder? {
            if (options.videoFrameTimeMillis == null && !isApplicable(result.mimeType)) return null
            return VideoThumbnailDecoder(
                source = result.source,
                options = options,
                strategy = thumbnailStrategy(),
                diskCache = lazy { imageLoader.diskCache },
            )
        }

        private fun isApplicable(mimeType: String?): Boolean =
            mimeType != null && mimeType.startsWith(prefix = "video/")
    }
}

private inline fun <T> MediaMetadataRetriever.use(block: (MediaMetadataRetriever) -> T): T {
    try {
        return block(this)
    } finally {
        // We must call 'close' on API 29+ to avoid a strict mode warning.
        if (SDK_INT >= 29) {
            close()
        } else {
            release()
        }
    }
}

/**
 * Sealed class representing different thumbnail generation strategies
 */
sealed class ThumbnailStrategy {
    data object FirstFrame : ThumbnailStrategy()
    data class FrameAtPercentage(val percentage: Float = 0.33f) : ThumbnailStrategy()
    data class Hybrid(val percentage: Float = 0.33f) : ThumbnailStrategy()
}

/**
 * Checks if a bitmap is mostly a solid color.
 * Uses a scaling approach to sample the center region and compares pixels to the center color.
 * Returns true if [threshold] (default 95%) or more of sampled pixels are similar.
 */
private fun isSolidColor(bitmap: Bitmap, threshold: Float = 0.7f): Boolean {
    val width = bitmap.width
    val height = bitmap.height

    // Sample a grid in the center region (avoiding edges which may be black bars)
    val marginX = width / 10
    val marginY = height / 10
    val sampleAreaRight = width - marginX
    val sampleAreaBottom = height - marginY

    // Create a grid of sample points
    val gridSize = 10
    val stepX = (sampleAreaRight - marginX) / gridSize
    val stepY = (sampleAreaBottom - marginY) / gridSize

    if (stepX <= 0 || stepY <= 0) return false

    val sampledColors = mutableListOf<Int>()

    for (x in 0 until gridSize) {
        for (y in 0 until gridSize) {
            val pixelX = marginX + x * stepX
            val pixelY = marginY + y * stepY
            if (pixelX < width && pixelY < height) {
                sampledColors.add(element = bitmap[pixelX, pixelY])
            }
        }
    }

    if (sampledColors.isEmpty()) return false

    // Use the first color as reference
    val referenceColor = sampledColors[0]
    val referenceR = (referenceColor shr 16) and 0xFF
    val referenceG = (referenceColor shr 8) and 0xFF
    val referenceB = referenceColor and 0xFF

    // Count similar colors (within a tolerance)
    val tolerance = 30 // RGB tolerance
    val similarCount = sampledColors.count { color ->
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF

        abs(n = r - referenceR) <= tolerance &&
            abs(n = g - referenceG) <= tolerance &&
            abs(n = b - referenceB) <= tolerance
    }

    val similarityRatio = similarCount.toFloat() / sampledColors.size
    return similarityRatio >= threshold
}
