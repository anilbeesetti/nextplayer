package dev.anilbeesetti.nextplayer.core.ui.components

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.MediaStore
import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class PlaylistArtworkImageTest {
    @Test
    fun copiesBoundedThumbnailAndRejectsUnreadableImage() = runBlocking {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val values = ContentValues().apply {
            put(
                MediaStore.Images.Media.DISPLAY_NAME,
                "PlaylistThumbnailTest.png",
            )
            put(
                MediaStore.Images.Media.MIME_TYPE,
                "image/png",
            )
        }
        val uri = checkNotNull(
            resolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values,
            ),
        )

        try {
            val source = Bitmap.createBitmap(
                1024,
                512,
                Bitmap.Config.ARGB_8888,
            )
            try {
                checkNotNull(resolver.openOutputStream(uri)).use { stream ->
                    check(
                        source.compress(
                            Bitmap.CompressFormat.PNG,
                            100,
                            stream,
                        ),
                    )
                }
            } finally {
                source.recycle()
            }

            val bytes = Base64.decode(
                loadPlaylistThumbnail(
                    resolver,
                    uri,
                ),
                Base64.NO_WRAP,
            )
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                bounds,
            )
            assertEquals(
                256,
                bounds.outWidth,
            )
            assertEquals(
                128,
                bounds.outHeight,
            )
        } finally {
            resolver.delete(
                uri,
                null,
                null,
            )
        }

        assertTrue(
            runCatching {
                loadPlaylistThumbnail(
                    resolver,
                    uri,
                )
            }.isFailure,
        )
    }
}
