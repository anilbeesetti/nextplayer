package dev.anilbeesetti.nextplayer.core.ui.components

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.provider.MediaStore
import android.util.Base64
import androidx.compose.ui.unit.IntRect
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
    fun exportsOffCenterSquareCoverAndRejectsUnreadableImage() = runBlocking {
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
                2048,
                1024,
                Bitmap.Config.ARGB_8888,
            )
            try {
                source.eraseColor(Color.RED)
                Canvas(source).drawRect(
                    1024f,
                    0f,
                    2048f,
                    1024f,
                    Paint().apply {
                        color = Color.BLUE
                    },
                )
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

            val cover = loadPlaylistCover(
                resolver,
                uri,
            )
            try {
                assertEquals(
                    1536,
                    cover.width,
                )
                assertEquals(
                    768,
                    cover.height,
                )
                val bytes = Base64.decode(
                    encodePlaylistCover(
                        cover,
                        IntRect(
                            960,
                            64,
                            1280,
                            384,
                        ),
                    ),
                    Base64.NO_WRAP,
                )
                val thumbnail = BitmapFactory.decodeByteArray(
                    bytes,
                    0,
                    bytes.size,
                )
                try {
                    assertEquals(
                        256,
                        thumbnail.width,
                    )
                    assertEquals(
                        256,
                        thumbnail.height,
                    )
                    assertTrue(
                        Color.blue(
                            thumbnail.getPixel(
                                0,
                                0,
                            ),
                        ) > 240,
                    )
                    assertTrue(
                        Color.blue(
                            thumbnail.getPixel(
                                255,
                                255,
                            ),
                        ) > 240,
                    )
                } finally {
                    thumbnail.recycle()
                }
            } finally {
                cover.recycle()
            }
        } finally {
            resolver.delete(
                uri,
                null,
                null,
            )
        }

        assertTrue(
            runCatching {
                loadPlaylistCover(
                    resolver,
                    uri,
                )
            }.isFailure,
        )
    }
}
