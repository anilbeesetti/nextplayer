package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ApplicationPreferencesTest {
    @Test
    fun `existing preferences default to the floating bar without blur`() {
        val preferences = Json.decodeFromString<ApplicationPreferences>(
            """{"useDynamicColors":false}""",
        )

        assertEquals(
            BottomBarStyle.FLOATING,
            preferences.bottomBarStyle,
        )
        assertFalse(preferences.useBottomBarBlur)
    }

    @Test
    fun `bottom bar preferences survive serialization`() {
        val preferences = ApplicationPreferences(
            bottomBarStyle = BottomBarStyle.MATERIAL,
            useBottomBarBlur = true,
        )
        val restored = Json.decodeFromString<ApplicationPreferences>(
            Json.encodeToString(value = preferences),
        )

        assertEquals(
            preferences,
            restored,
        )
    }
}
