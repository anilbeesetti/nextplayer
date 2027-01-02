package dev.anilbeesetti.nextplayer.core.common.navigation

import android.os.Build.VERSION_CODES.BAKLAVA
import android.os.Build.VERSION_CODES.CINNAMON_BUN
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorOsPredictiveBackTest {
    @Test
    fun `workaround is scoped to Oppo devices on Android 17`() {
        assertTrue(
            needsColorOsPredictiveBackWorkaround(
                sdk = CINNAMON_BUN,
                manufacturer = "OPPO",
            ),
        )
        assertFalse(
            needsColorOsPredictiveBackWorkaround(
                sdk = CINNAMON_BUN,
                manufacturer = "Google",
            ),
        )
        assertFalse(
            needsColorOsPredictiveBackWorkaround(
                sdk = BAKLAVA,
                manufacturer = "OPPO",
            ),
        )
    }
}
