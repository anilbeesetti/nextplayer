package dev.anilbeesetti.nextplayer.core.datastore.serializer

import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerPreferencesSerializerTest {
    private val serializer = PlayerPreferencesSerializer

    @Test
    fun newPreferencesEnableLongPressAtTwoTimesSpeed() {
        val preferences = serializer.defaultValue

        assertTrue(preferences.useLongPressControls)
        assertEquals(
            2f,
            preferences.longPressControlsSpeed,
        )
    }

    @Test
    fun legacyPreferencesWithoutLongPressFlagStayOff() = runBlocking {
        val preferences = serializer.readFrom(
            """{"longPressControlsSpeed":3.5}""".byteInputStream(),
        )

        assertFalse(preferences.useLongPressControls)
        assertEquals(
            3.5f,
            preferences.longPressControlsSpeed,
        )
    }

    @Test
    fun enabledAndDisabledLongPressSettingsSurviveSerialization() = runBlocking {
        val defaults = serializer.defaultValue
        val disabled = defaults.copy(useLongPressControls = false)
        val settings = listOf(
            defaults,
            disabled,
        )
        for (preferences in settings) {
            val output = ByteArrayOutputStream()
            serializer.writeTo(
                preferences,
                output,
            )

            assertEquals(
                preferences,
                serializer.readFrom(output.toByteArray().inputStream()),
            )
        }
    }
}
