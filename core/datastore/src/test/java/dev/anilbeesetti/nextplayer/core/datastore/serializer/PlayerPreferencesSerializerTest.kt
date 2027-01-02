package dev.anilbeesetti.nextplayer.core.datastore.serializer

import dev.anilbeesetti.nextplayer.core.model.VideoDecoderPreference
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

    @Test
    fun existingLongPressPreferencesDefaultToAdjustableSpeed() = runBlocking {
        val preferences = serializer.readFrom(
            """{"useLongPressControls":true}""".byteInputStream(),
        )

        assertTrue(preferences.enableLongPressSpeedAdjustment)
    }

    @Test
    fun disabledSpeedAdjustmentSurvivesSerialization() = runBlocking {
        val preferences = serializer.defaultValue.copy(enableLongPressSpeedAdjustment = false)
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

    @Test
    fun longPressSpeedHintStartsUnseenAndPersistsWhenShown() = runBlocking {
        val defaults = serializer.defaultValue
        assertFalse(defaults.hasShownLongPressSpeedHint)
        val preferences = defaults.copy(hasShownLongPressSpeedHint = true)
        val output = ByteArrayOutputStream()
        serializer.writeTo(
            preferences,
            output,
        )

        val restored = serializer.readFrom(output.toByteArray().inputStream())
        assertTrue(restored.hasShownLongPressSpeedHint)
    }

    @Test
    fun legacyNullDecoderUsesHardwareAndPreservesOtherPreferences() = runBlocking {
        val preferences = PlayerPreferencesSerializer.readFrom(
            """
            {"localVideoDecoder":null,"networkVideoDecoder":"HW_PLUS","autoplay":false}
            """.trimIndent().byteInputStream(),
        )

        assertEquals(
            VideoDecoderPreference.HARDWARE,
            preferences.localVideoDecoder,
        )
        assertEquals(
            VideoDecoderPreference.HW_PLUS,
            preferences.networkVideoDecoder,
        )
        assertFalse(preferences.autoplay)
    }
}
