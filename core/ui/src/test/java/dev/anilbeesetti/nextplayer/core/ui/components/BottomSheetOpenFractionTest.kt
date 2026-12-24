package dev.anilbeesetti.nextplayer.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class BottomSheetOpenFractionTest {
    @Test
    fun scrimProgressTracksVisibleSheetHeight() {
        val hiddenOffset = 900
        val sheetHeight = 320

        assertEquals(
            0f,
            bottomSheetOpenFraction(
                hiddenOffset,
                sheetHeight,
                900f,
            ),
            0f,
        )
        assertEquals(
            .25f,
            bottomSheetOpenFraction(
                hiddenOffset,
                sheetHeight,
                820f,
            ),
            0f,
        )
        assertEquals(
            .75f,
            bottomSheetOpenFraction(
                hiddenOffset,
                sheetHeight,
                660f,
            ),
            0f,
        )
        assertEquals(
            1f,
            bottomSheetOpenFraction(
                hiddenOffset,
                sheetHeight,
                580f,
            ),
            0f,
        )
        assertEquals(
            1f,
            bottomSheetOpenFraction(
                hiddenOffset,
                sheetHeight,
                560f,
            ),
            0f,
        )
        assertEquals(
            0f,
            bottomSheetOpenFraction(
                hiddenOffset,
                sheetHeight,
                920f,
            ),
            0f,
        )
    }

    @Test
    fun scrimIsTransparentUntilTheSheetHasAHeight() {
        assertEquals(
            0f,
            bottomSheetOpenFraction(
                900,
                0,
                900f,
            ),
            0f,
        )
    }
}
