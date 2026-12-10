package dev.anilbeesetti.nextplayer

import android.Manifest
import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.database.Cursor
import android.database.MatrixCursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size
import coil3.toBitmap
import dev.anilbeesetti.nextplayer.core.ui.coil.videoFrameAt
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class VideoThumbnailDecoderTest {
    @Test
    fun timedRequestsDecodeNonKeyframesAndCacheEachTimestampSeparately() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val directory = context.cacheDir.resolve("timed-thumbnails-${UUID.randomUUID()}").apply {
            mkdirs()
        }
        val file = directory.resolve("video.mp4")
        instrumentation.context.assets.open("thumbnail-test.mp4").use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        val imageLoader = ImageLoader.Builder(context)
            .components { add(VideoThumbnailDecoder.Factory { ThumbnailStrategy.FirstFrame }) }
            .diskCache {
                DiskCache.Builder().directory(directory.resolve("cache").toOkioPath()).build()
            }
            .build()

        suspend fun load(
            timeMillis: Long? = null,
            memoryCachePolicy: CachePolicy = CachePolicy.ENABLED,
            size: Size = Size.ORIGINAL,
        ) = (
            imageLoader.execute(
                ImageRequest.Builder(context)
                    .data(Uri.fromFile(file))
                    .size(size)
                    .memoryCachePolicy(memoryCachePolicy)
                    .apply { timeMillis?.let { videoFrameAt(it) } }
                    .build(),
            ) as SuccessResult
            ).image.toBitmap()

        try {
            val cover = load()
            val first = load(timeMillis = 0L)
            val second = load(timeMillis = 333L)
            val expected = MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(file.path)
                checkNotNull(
                    retriever.getFrameAtTime(
                        333_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST,
                    ),
                )
            }
            assertTrue(first.sameAs(cover))
            assertTrue(second.sameAs(expected))
            assertFalse(first.sameAs(second))
            assertTrue(second.sameAs(load(timeMillis = 333L)))

            val diskFirst = load(
                timeMillis = 0L,
                memoryCachePolicy = CachePolicy.DISABLED,
            )
            val diskSecond = load(
                timeMillis = 333L,
                memoryCachePolicy = CachePolicy.DISABLED,
            )
            assertFalse(diskFirst.sameAs(diskSecond))

            val scaled = load(
                timeMillis = 667L,
                size = Size(
                    80,
                    45,
                ),
            )
            val expectedScaled = MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(file.path)
                checkNotNull(
                    retriever.getScaledFrameAtTime(
                        667_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST,
                        80,
                        45,
                    ),
                )
            }
            assertTrue(scaled.sameAs(expectedScaled))
        } finally {
            imageLoader.shutdown()
            directory.deleteRecursively()
        }
    }

    @Test
    fun contentVideoWithInaccessiblePathDecodesWithoutCachedThumbnail() = runBlocking {
        val targetContext = ApplicationProvider.getApplicationContext<Context>()
        val file = File(
            targetContext.cacheDir,
            "thumbnail-test.mp4",
        )
        InstrumentationRegistry.getInstrumentation().context.assets.open(
            "thumbnail-test.mp4",
        ).use { input -> file.outputStream().use { input.copyTo(out = it) } }
        val provider = object : ContentProvider() {
            override fun onCreate(): Boolean = true

            override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
                ParcelFileDescriptor.open(
                    file,
                    ParcelFileDescriptor.MODE_READ_ONLY,
                )

            override fun getType(uri: Uri): String = "video/mp4"

            override fun query(
                uri: Uri,
                projection: Array<out String>?,
                selection: String?,
                selectionArgs: Array<out String>?,
                sortOrder: String?,
            ): Cursor = MatrixCursor(arrayOf(MediaStore.Video.Media.DATA)).apply {
                addRow(arrayOf("/inaccessible/.trashed-1234567890-video.mp4"))
            }

            override fun insert(uri: Uri, values: ContentValues?): Uri? = null
            override fun delete(
                uri: Uri,
                selection: String?,
                selectionArgs: Array<out String>?,
            ): Int = 0
            override fun update(
                uri: Uri,
                values: ContentValues?,
                selection: String?,
                selectionArgs: Array<out String>?,
            ): Int = 0
        }
        val resolver = ContentResolver.wrap(provider)
        val context = object : ContextWrapper(targetContext) {
            override fun getContentResolver(): ContentResolver = resolver
        }

        try {
            assertDecodesAllStrategies(
                context = context,
                uri = "content://media/external/video/media/1",
            )
        } finally {
            file.delete()
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 30)
    fun trashedMediaStoreVideoDecodesWithoutCachedThumbnail() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "nextplayer-thumbnail-${UUID.randomUUID()}.mp4"
        val uri = checkNotNull(
            context.contentResolver.insert(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                ContentValues().apply {
                    put(
                        MediaStore.MediaColumns.DISPLAY_NAME,
                        name,
                    )
                    put(
                        MediaStore.MediaColumns.MIME_TYPE,
                        "video/mp4",
                    )
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        "Movies/",
                    )
                    put(
                        MediaStore.MediaColumns.IS_PENDING,
                        1,
                    )
                },
            ),
        )
        val readPermission = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        instrumentation.uiAutomation.adoptShellPermissionIdentity(readPermission)
        try {
            instrumentation.context.assets.open("thumbnail-test.mp4").use { input ->
                context.contentResolver.openOutputStream(uri)!!.use { input.copyTo(out = it) }
            }
            context.contentResolver.update(
                uri,
                ContentValues().apply {
                    put(
                        MediaStore.MediaColumns.IS_PENDING,
                        0,
                    )
                },
                null,
                null,
            )
            context.grantUriPermission(
                context.packageName,
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
            // Transfer ownership so the test covers another app's trashed video.
            shell(
                command = "content update --uri $uri " +
                    "--bind owner_package_name:s:com.android.shell --bind is_trashed:i:1",
            )
            assertTrue(
                shell(command = "content query --uri $uri --projection owner_package_name")
                    .contains("owner_package_name=com.android.shell"),
            )
            context.contentResolver.query(
                uri,
                arrayOf(
                    MediaStore.MediaColumns.IS_TRASHED,
                ),
                Bundle().apply {
                    putInt(
                        MediaStore.QUERY_ARG_MATCH_TRASHED,
                        MediaStore.MATCH_INCLUDE,
                    )
                },
                null,
            )!!.use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(
                    1,
                    cursor.getInt(0),
                )
            }

            assertDecodesAllStrategies(
                context = context,
                uri.toString(),
            )
        } finally {
            context.revokeUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
            shell(command = "content delete --uri $uri")
            instrumentation.uiAutomation.dropShellPermissionIdentity()
        }
    }

    private suspend fun assertDecodesAllStrategies(context: Context, uri: String) {
        for (strategy in listOf(
            ThumbnailStrategy.FirstFrame,
            ThumbnailStrategy.FrameAtPercentage(),
            ThumbnailStrategy.Hybrid(),
        )) {
            val imageLoader = ImageLoader.Builder(context = context)
                .components { add(VideoThumbnailDecoder.Factory { strategy }) }
                .build()
            try {
                val result = imageLoader.execute(
                    ImageRequest.Builder(context = context)
                        .data(data = uri)
                        .size(
                            width = 160,
                            height = 90,
                        )
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .diskCachePolicy(CachePolicy.DISABLED)
                        .build(),
                )
                assertTrue(
                    "$strategy: $result",
                    result is SuccessResult,
                )
                assertTrue((result as SuccessResult).image.width > 0)
                assertTrue(result.image.height > 0)
            } finally {
                imageLoader.shutdown()
            }
        }
    }

    private fun shell(command: String): String = ParcelFileDescriptor.AutoCloseInputStream(
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command),
    ).bufferedReader().use { it.readText() }
}
