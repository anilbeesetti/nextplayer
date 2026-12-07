package dev.anilbeesetti.nextplayer

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import dev.anilbeesetti.nextplayer.core.common.extensions.VIDEO_COLLECTION_URI
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.media.services.MediaService
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.R)
class TrashPlaybackHistoryTest {
    @Test
    fun trashPlaybackDoesNotAppearInHistory() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val resolver = context.contentResolver
        val koin = GlobalContext.get()
        val mediaService = koin.get<MediaService>()
        val repository = koin.get<MediaRepository>()
        val insertedUri = checkNotNull(
            resolver.insert(
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                ContentValues().apply {
                    put(
                        MediaStore.MediaColumns.DISPLAY_NAME,
                        "trash-history-${UUID.randomUUID()}.mp4",
                    )
                    put(
                        MediaStore.MediaColumns.MIME_TYPE,
                        "video/mp4",
                    )
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        "Movies",
                    )
                    put(
                        MediaStore.MediaColumns.IS_PENDING,
                        1,
                    )
                },
            ),
        )
        val trashUri = ContentUris.withAppendedId(
            VIDEO_COLLECTION_URI,
            ContentUris.parseId(insertedUri),
        )
        try {
            resolver.openOutputStream(insertedUri)!!.use { output ->
                InstrumentationRegistry.getInstrumentation().context.assets.open(
                    "thumbnail-test.mp4",
                )
                    .use { it.copyTo(output) }
            }
            resolver.update(
                insertedUri,
                ContentValues().apply {
                    put(
                        MediaStore.MediaColumns.IS_PENDING,
                        0,
                    )
                },
                null,
                null,
            )
            assertFalse(mediaService.isTrashedMedia(insertedUri))
            assertEquals(
                1,
                resolver.update(
                    insertedUri,
                    ContentValues().apply {
                        put(
                            MediaStore.MediaColumns.IS_TRASHED,
                            1,
                        )
                    },
                    null,
                    null,
                ),
            )
            assertTrue(
                "Trashed source URI: $insertedUri",
                mediaService.isTrashedMedia(insertedUri),
            )
            assertTrue(
                "Trashed library URI: $trashUri",
                mediaService.isTrashedMedia(trashUri),
            )
            withTimeout(5_000) {
                mediaService.observeTrashedVideoUris().first { trashUri in it }
            }
            repository.updateMediumLastPlayedTime(
                trashUri.toString(),
                System.currentTimeMillis(),
                1_000,
            )
            assertFalse(
                repository.observePlaybackHistory().first().any {
                    it.uriString ==
                        trashUri.toString()
                },
            )
        } finally {
            repository.removeFromPlaybackHistory(listOf(trashUri.toString()))
            resolver.delete(
                insertedUri,
                null,
                null,
            )
        }
    }
}
