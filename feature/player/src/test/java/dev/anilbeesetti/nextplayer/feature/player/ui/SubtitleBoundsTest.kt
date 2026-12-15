package dev.anilbeesetti.nextplayer.feature.player.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import androidx.compose.ui.geometry.Rect
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SubtitleBoundsTest {
    @Test
    fun scansPaddedRowsAndIgnoresNearlyTransparentPixels() {
        val view = object : View(ApplicationProvider.getApplicationContext()) {
            private val paint = Paint()

            override fun onDraw(canvas: Canvas) {
                paint.alpha = 255
                canvas.drawRect(
                    39f,
                    9f,
                    51f,
                    15f,
                    paint,
                )
                paint.alpha = 8
                canvas.drawRect(
                    0f,
                    0f,
                    3f,
                    3f,
                    paint,
                )
            }
        }
        view.layout(
            0,
            0,
            51,
            24,
        )

        assertEquals(
            Rect(
                39f,
                9f,
                51f,
                15f,
            ),
            measureDrawnBounds(view),
        )
    }

    @Test
    fun emptyViewHasNoBounds() {
        val view = View(ApplicationProvider.getApplicationContext())
        view.layout(
            0,
            0,
            51,
            24,
        )

        assertNull(measureDrawnBounds(view))
    }
}
