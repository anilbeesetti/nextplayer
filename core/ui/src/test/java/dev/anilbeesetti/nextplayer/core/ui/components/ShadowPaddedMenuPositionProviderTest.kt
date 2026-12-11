package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
class ShadowPaddedMenuPositionProviderTest {
    private val shadowPadding = 16
    private val gap = 2
    private val windowSize = IntSize(
        400,
        400,
    )
    private val popupSize = IntSize(
        160,
        120,
    )
    private val provider = ShadowPaddedMenuPositionProvider(
        shadowPadding,
        gap,
    )

    @Test
    fun visibleSurfaceAlignsWithAnchorWhenMenuOpensBelow() {
        val anchor = IntRect(
            100,
            24,
            140,
            64,
        )
        val offset = provider.calculatePosition(
            anchor,
            windowSize,
            LayoutDirection.Ltr,
            popupSize,
        )

        assertEquals(
            anchor.left,
            offset.x + shadowPadding,
        )
        assertEquals(
            anchor.bottom + gap,
            offset.y + shadowPadding,
        )
    }

    @Test
    fun visibleSurfaceAlignsWithAnchorWhenMenuFlipsAboveAndAlignsToEnd() {
        val anchor = IntRect(
            340,
            340,
            380,
            380,
        )
        val offset = provider.calculatePosition(
            anchor,
            windowSize,
            LayoutDirection.Ltr,
            popupSize,
        )

        assertEquals(
            anchor.right,
            offset.x + popupSize.width - shadowPadding,
        )
        assertEquals(
            anchor.top - gap,
            offset.y + popupSize.height - shadowPadding,
        )
    }

    @Test
    fun shadowPaddingDoesNotDisplaceMenuNearTheWindowEdge() {
        val anchor = IntRect(
            360,
            348,
            400,
            388,
        )
        val offset = provider.calculatePosition(
            anchor,
            windowSize,
            LayoutDirection.Ltr,
            popupSize,
        )

        assertEquals(
            anchor.right,
            offset.x + popupSize.width - shadowPadding,
        )
        assertEquals(
            anchor.top - gap,
            offset.y + popupSize.height - shadowPadding,
        )
    }
}
