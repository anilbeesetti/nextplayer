package dev.anilbeesetti.nextplayer.core.media.services

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import dev.anilbeesetti.nextplayer.core.common.extensions.VIDEO_COLLECTION_URI
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [30],
    manifest = Config.NONE,
)
class MediaStoreMediaServiceTest {
    private val scope = CoroutineScope(context = SupervisorJob() + Dispatchers.Default)
    private val context = RuntimeEnvironment.getApplication()
    private val provider = VideoProvider()
    private val service = MediaStoreMediaService(
        context = context,
        applicationScope = scope,
    )

    @Before
    fun setUp() {
        ShadowContentResolver.registerProviderInternal(
            "media",
            provider,
        )
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `initial queries run immediately and change notifications are coalesced`() = runTest {
        val service = MediaStoreMediaService(
            context = context,
            applicationScope = backgroundScope,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
        val collector = backgroundScope.launch { service.observeVideos().collect {} }
        runCurrent()
        assertEquals(
            1,
            provider.queries.get(),
        )

        context.contentResolver.notifyChange(
            VIDEO_COLLECTION_URI,
            null,
        )
        advanceTimeBy(200)
        context.contentResolver.notifyChange(
            VIDEO_COLLECTION_URI,
            null,
        )
        advanceTimeBy(249)
        assertEquals(
            1,
            provider.queries.get(),
        )
        advanceTimeBy(1)
        runCurrent()
        assertEquals(
            2,
            provider.queries.get(),
        )

        collector.cancelAndJoin()
        advanceTimeBy(5_000)
        runCurrent()
        backgroundScope.launch { service.observeVideos().collect {} }
        runCurrent()
        assertEquals(
            3,
            provider.queries.get(),
        )
        advanceTimeBy(250)
        runCurrent()
        assertEquals(
            3,
            provider.queries.get(),
        )
    }

    @Test
    fun `picker emits AVI rows without an estimated duration while probing`() = runBlocking {
        val video = File(
            context.cacheDir,
            "picker.avi",
        ).apply { writeText("video") }
        val finishProbe = CountDownLatch(1)
        provider.video = video
        provider.onOpenFile = {
            check(
                finishProbe.await(
                    5,
                    TimeUnit.SECONDS,
                ),
            )
        }
        val snapshots = Channel<List<MediaVideo>>(Channel.UNLIMITED)
        val collector = launch {
            service.observePickerVideos().collect { snapshots.send(it) }
        }
        try {
            val row = withTimeout(2_000) { snapshots.receive() }.single()
            assertEquals(
                video.path,
                row.path,
            )
            assertEquals(
                0L,
                row.duration,
            )
        } finally {
            finishProbe.countDown()
            collector.cancelAndJoin()
            video.delete()
        }
    }

    @Test
    fun `identity snapshots query only ids and paths and skip missing files`() = runBlocking {
        val video = File(
            context.cacheDir,
            "identity.avi",
        ).apply { writeText("video") }
        try {
            provider.video = video
            val uri = ContentUris.withAppendedId(
                VIDEO_COLLECTION_URI,
                1L,
            )
            assertEquals(
                setOf(uri.toString()),
                service.observeVideoUris().first(),
            )
            assertEquals(
                listOf(
                    "_id",
                    "_data",
                ),
                provider.lastProjection,
            )
            assertNull(provider.lastSortOrder)
            check(video.delete())
            assertEquals(
                emptySet<String>(),
                service.observeVideoUris().first(),
            )
        } finally {
            video.delete()
        }
    }

    @Test
    fun `identity snapshots fail closed when the provider is unavailable`() {
        for (failure in listOf(
            IllegalArgumentException("Invalid projection"),
            SecurityException("Permission denied"),
        )) {
            provider.failure = failure
            assertThrows(failure.javaClass) {
                runBlocking { service.observeVideoUris().first() }
            }
        }
        provider.failure = null
        provider.returnNull = true
        assertThrows(IllegalStateException::class.java) {
            runBlocking { service.observeVideoUris().first() }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `identity observer skips a missing volume and resumes on the next change`() = runTest {
        val video = File(
            context.cacheDir,
            "identity.mp4",
        ).apply { writeText("video") }
        try {
            val service = MediaStoreMediaService(
                context = context,
                applicationScope = backgroundScope,
                ioDispatcher = StandardTestDispatcher(testScheduler),
            )
            provider.video = video
            val snapshots = Channel<Set<String>>(Channel.UNLIMITED)
            backgroundScope.launch { service.observeVideoUris().collect { snapshots.send(it) } }
            runCurrent()
            assertEquals(
                1,
                snapshots.receive().size,
            )

            provider.failure = IllegalArgumentException("Volume external_primary not found")
            context.contentResolver.notifyChange(
                VIDEO_COLLECTION_URI,
                null,
            )
            advanceTimeBy(250)
            runCurrent()
            assertEquals(
                2,
                provider.queries.get(),
            )
            assertTrue(snapshots.tryReceive().isFailure)

            provider.failure = null
            provider.video = null
            context.contentResolver.notifyChange(
                VIDEO_COLLECTION_URI,
                null,
            )
            advanceTimeBy(250)
            runCurrent()
            assertEquals(
                emptySet<String>(),
                snapshots.receive(),
            )
        } finally {
            video.delete()
        }
    }

    @Test
    fun `one-shot reads preserve missing volume failures`() {
        val failure = IllegalArgumentException("Volume external_primary not found")
        provider.failure = failure
        assertEquals(
            failure.message,
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { service.fetchVideos() }
            }.message,
        )
        assertEquals(
            failure.message,
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { service.fetchFolders() }
            }.message,
        )
    }

    @Test
    fun `observers recover after a missing volume becomes available`() = runBlocking {
        val video = File(
            context.cacheDir,
            "video.mp4",
        ).apply { writeText(text = "video") }
        try {
            val flows = listOf<Flow<List<*>>>(
                service.observeVideos(),
                service.observeFolders(),
                service.observeTrashVideos(),
            )
            for ((index, flow) in flows.withIndex()) {
                val volume = if (index == 1) "1234-5678" else "external_primary"
                provider.failure = IllegalArgumentException("Volume $volume not found")
                provider.video = video
                val emissions = Channel<List<*>>(Channel.UNLIMITED)
                val collector = launch { flow.collect { emissions.send(element = it) } }
                try {
                    withTimeout(timeMillis = 5_000) {
                        assertEquals(
                            emptyList<Any>(),
                            emissions.receive(),
                        )
                        provider.failure = null
                        context.contentResolver.notifyChange(
                            VIDEO_COLLECTION_URI,
                            null,
                        )
                        assertEquals(
                            1,
                            emissions.receive().size,
                        )
                    }
                } finally {
                    collector.cancelAndJoin()
                }
            }
        } finally {
            video.delete()
        }
    }

    @Test
    fun `trashed video reads the provider expiration time in seconds`() = runBlocking {
        val video = File(
            context.cacheDir,
            "trashed.mp4",
        ).apply { writeText("video") }
        try {
            provider.video = video
            provider.expiresAtEpochSeconds = 1_800_000_000L

            assertEquals(
                1_800_000_000L,
                service.observeTrashVideos().first().single().expiresAtEpochSeconds,
            )
            assertEquals(
                null,
                service.fetchVideos().single().expiresAtEpochSeconds,
            )
        } finally {
            video.delete()
        }
    }

    @Test
    fun `other provider failures are preserved`() {
        for (failure in listOf(
            IllegalArgumentException("Invalid projection"),
            SecurityException("Permission denial"),
        )) {
            provider.failure = failure
            assertEquals(
                failure.message,
                assertThrows(failure.javaClass) {
                    runBlocking { service.observeVideos().first() }
                }.message,
            )
        }
        provider.failure = null
        provider.returnNull = true
        assertThrows(IllegalStateException::class.java) { runBlocking { service.fetchVideos() } }
    }

    private class VideoProvider : ContentProvider() {
        @Volatile
        var failure: RuntimeException? = null
        var video: File? = null
        var returnNull = false
        var expiresAtEpochSeconds: Long? = null
        val queries = AtomicInteger()
        var lastProjection: List<String>? = null
        var lastSortOrder: String? = null
        var onOpenFile: (() -> Unit)? = null

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
            onOpenFile?.invoke()
            return null
        }

        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? {
            queries.incrementAndGet()
            failure?.let { throw it }
            if (returnNull) return null
            lastProjection = projection?.toList()
            lastSortOrder = sortOrder
            return MatrixCursor(projection).apply {
                video?.let {
                    val columns = arrayOf<Any?>(
                        1L,
                        it.path,
                        it.name,
                        100L,
                        1080,
                        1920,
                        it.length(),
                        1L,
                        2L,
                    )
                    addRow(
                        when {
                            projection?.size == 2 -> columns.copyOf(2)

                            projection?.contains(MediaStore.MediaColumns.DATE_EXPIRES) == true ->
                                columns + expiresAtEpochSeconds

                            else -> columns
                        },
                    )
                }
            }
        }

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
            0
        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0
    }
}
