package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerPreferencesTest {
    @Test
    fun orientationSelectionPreservesTheOtherOrientationAndLegacyDefaults() {
        val original = Json.decodeFromString<PlayerPreferences>(
            """{"activePlayerLayoutId":"mx","seekbarLayout":"TIME_ABOVE"}""",
        )
        val portraitLayout = SavedPlayerLayout(
            id = "portrait",
            name = "Portrait",
            controls = PlayerLayoutControls(seekbarLayout = SeekbarLayout.TIME_ON_SIDES),
        )
        val selected = original.applyPlayerLayout(
            portraitLayout,
            BottomControlsOrientation.PORTRAIT,
        )
        val restored = Json.decodeFromString<PlayerPreferences>(Json.encodeToString(selected))

        assertEquals(
            portraitLayout,
            restored.resolvePlayerLayout(BottomControlsOrientation.PORTRAIT),
        )
        assertEquals(
            original.resolvePlayerLayout(BottomControlsOrientation.LANDSCAPE),
            restored.resolvePlayerLayout(BottomControlsOrientation.LANDSCAPE),
        )
        assertEquals(
            original.resolvePlayerLayout(null),
            restored.resolvePlayerLayout(null),
        )
    }

    @Test
    fun savingAnExplicitLayoutKeepsTheLegacySeekbarForTheOtherOrientation() {
        val layout = SavedPlayerLayout(
            id = "custom",
            name = "Custom",
            controls = PlayerLayoutControls(seekbarLayout = SeekbarLayout.TIME_ON_SIDES),
        )
        val preferences = PlayerPreferences(
            activePlayerLayoutId = layout.id,
            activePlayerLayoutIds = mapOf(BottomControlsOrientation.PORTRAIT to layout.id),
            savedPlayerLayouts = listOf(layout),
            seekbarLayout = SeekbarLayout.TIME_ABOVE,
        )

        val updated = layout.copy(controls = layout.controls.copy(seekbarStyle = SeekbarStyle.WAVY))
        val saved = preferences.savePlayerLayout(
            updated,
            BottomControlsOrientation.PORTRAIT,
        )

        assertEquals(
            updated,
            saved.resolvePlayerLayout(BottomControlsOrientation.PORTRAIT),
        )
        assertEquals(
            SeekbarLayout.TIME_ABOVE,
            saved.resolvePlayerLayout(BottomControlsOrientation.LANDSCAPE).controls.seekbarLayout,
        )
    }

    @Test
    fun deletingAnOrientationLayoutRepairsItsSelectionWithoutChangingTheOtherOne() {
        val layout = SavedPlayerLayout(
            id = "custom",
            name = "Custom",
            controls = PlayerLayoutControls(),
        )
        val preferences = PlayerPreferences(
            activePlayerLayoutId = PlayerLayoutPresets.Mx,
            savedPlayerLayouts = listOf(layout),
            activePlayerLayoutIds = mapOf(
                BottomControlsOrientation.PORTRAIT to layout.id,
                BottomControlsOrientation.LANDSCAPE to PlayerLayoutPresets.Mx,
            ),
        )
        val deleted = preferences.deletePlayerLayout(layout.id)

        assertEquals(
            PlayerLayoutPresets.YouTube,
            deleted.resolvePlayerLayout(BottomControlsOrientation.PORTRAIT).id,
        )
        assertEquals(
            PlayerLayoutPresets.Mx,
            deleted.resolvePlayerLayout(BottomControlsOrientation.LANDSCAPE).id,
        )
    }

    @Test
    fun `seekbar layout defaults by controls layout until an override is saved`() {
        val centered = Json.decodeFromString<PlayerPreferences>("{}")
        assertEquals(
            PlayerLayoutPresets.YouTube,
            centered.activePlayerLayout.id,
        )
        val bottom = centered.copy(activePlayerLayoutId = PlayerLayoutPresets.Mx)
        assertEquals(
            SeekbarLayout.TIME_ABOVE,
            centered.effectiveSeekbarLayout,
        )
        assertEquals(
            SeekbarLayout.TIME_ON_SIDES,
            bottom.effectiveSeekbarLayout,
        )

        val preferences = centered.copy(seekbarLayout = SeekbarLayout.TIME_ON_SIDES)
        val restored = Json.decodeFromString<PlayerPreferences>(Json.encodeToString(preferences))
        assertEquals(
            SeekbarLayout.TIME_ON_SIDES,
            restored.effectiveSeekbarLayout,
        )
        assertEquals(
            SeekbarLayout.TIME_ON_SIDES,
            restored.copy(activePlayerLayoutId = PlayerLayoutPresets.Mx).effectiveSeekbarLayout,
        )
        assertEquals(
            SeekbarLayout.TIME_ABOVE,
            bottom.copy(seekbarLayout = SeekbarLayout.TIME_ABOVE).effectiveSeekbarLayout,
        )
    }

    @Test
    fun legacyBottomLayoutMigratesAndKeepsBothOrientations() {
        val legacy = Json.parseToJsonElement(
            """{"controlsLayout":"BOTTOM","portraitBottomControls":{"title":["QUEUE"]},"seekbarLayout":"TIME_ABOVE"}""",
        ).jsonObject
        val preferences = Json.decodeFromJsonElement(
            PlayerPreferences.serializer(),
            migratePlayerLayouts(legacy),
        )
        assertEquals(
            PlayerLayoutPresets.Legacy,
            preferences.activePlayerLayout.id,
        )
        assertEquals(
            listOf(BottomControlAction.QUEUE),
            preferences.activePlayerLayout.controls.portraitBottomControls.title,
        )
        assertEquals(
            BottomControlsLayout.Default,
            preferences.activePlayerLayout.controls.landscapeBottomControls,
        )
        assertEquals(
            SeekbarLayout.TIME_ABOVE,
            preferences.effectiveSeekbarLayout,
        )
        assertEquals(
            SeekbarLayout.TIME_ABOVE,
            preferences.selectPlayerLayout(PlayerLayoutPresets.Mx)
                .selectPlayerLayout(PlayerLayoutPresets.Legacy).effectiveSeekbarLayout,
        )
        assertEquals(
            preferences,
            Json.decodeFromString<PlayerPreferences>(Json.encodeToString(preferences)),
        )
    }

    @Test
    fun legacyCenteredKeepsCustomBottomLayoutInTheCatalog() {
        val legacy = Json.parseToJsonElement(
            """{"landscapeBottomControls":{"title":["AUDIO"]}}""",
        ).jsonObject
        val preferences = Json.decodeFromJsonElement(
            PlayerPreferences.serializer(),
            migratePlayerLayouts(legacy),
        )
        assertEquals(
            PlayerLayoutPresets.YouTube,
            preferences.activePlayerLayout.id,
        )
        val custom = preferences.selectPlayerLayout(PlayerLayoutPresets.Legacy)
        assertEquals(
            listOf(BottomControlAction.AUDIO),
            custom.activePlayerLayout.controls.landscapeBottomControls.title,
        )
        assertEquals(
            SeekbarLayout.TIME_ON_SIDES,
            custom.effectiveSeekbarLayout,
        )
    }

    @Test
    fun `controls avoid cutouts by default and overrides survive serialization`() {
        val existingPreferences = Json.decodeFromString<PlayerPreferences>("{}")
        assertTrue(existingPreferences.avoidControlsDisplayCutout)
        assertFalse(existingPreferences.avoidOverlayDisplayCutout)
        val preferences = PlayerPreferences(
            avoidControlsDisplayCutout = false,
            avoidOverlayDisplayCutout = true,
        )
        assertEquals(
            preferences,
            Json.decodeFromString<PlayerPreferences>(Json.encodeToString(preferences)),
        )
    }

    @Test
    fun controlBackgroundDecodesLegacyLayoutOptionsAndHonorsExplicitChoices() {
        assertEquals(
            PlayerControlBackground.MATERIAL_YOU,
            Json.decodeFromString<PlayerLayoutOptions>(
                """{"useMaterialYouControls":true}""",
            ).controlBackground,
        )
        assertEquals(
            PlayerControlBackground.TRANSLUCENT_BLACK,
            Json.decodeFromString<PlayerLayoutOptions>("{}").controlBackground,
        )
        val layout = Json.decodeFromString<PlayerLayoutOptions>(
            """{"useMaterialYouControls":true,"controlBackground":"TRANSPARENT"}""",
        )
        assertEquals(
            PlayerControlBackground.TRANSPARENT,
            layout.controlBackground,
        )
        assertEquals(
            layout,
            Json.decodeFromString<PlayerLayoutOptions>(Json.encodeToString(layout)),
        )
    }

    @Test
    fun `saved layouts use independent control options after serialization`() {
        val options = PlayerLayoutOptions(
            controlBackground = PlayerControlBackground.MATERIAL_YOU,
            avoidControlsDisplayCutout = false,
            showSystemBarsWithControls = false,
        )
        val custom = SavedPlayerLayout(
            "custom",
            "Custom",
            PlayerLayoutControls(options = options),
        )
        val legacy = SavedPlayerLayout(
            "legacy",
            "Legacy",
            PlayerLayoutControls(),
        )
        val preferences = PlayerPreferences(useMaterialYouControls = true)
            .savePlayerLayout(legacy)
            .applyPlayerLayout(custom)
        val restored = Json.decodeFromString<PlayerPreferences>(Json.encodeToString(preferences))
        assertEquals(
            options,
            restored.layoutOptions(restored.activePlayerLayout.controls),
        )
        val selectedLegacy = restored.selectPlayerLayout(legacy.id)
        assertEquals(
            PlayerLayoutOptions(controlBackground = PlayerControlBackground.MATERIAL_YOU),
            selectedLegacy.layoutOptions(selectedLegacy.activePlayerLayout.controls),
        )
    }

    @Test
    fun `custom seekbar style survives serialization and follows the selected layout`() {
        val layout = SavedPlayerLayout(
            id = "custom",
            name = "Custom",
            controls = PlayerLayoutControls(seekbarStyle = SeekbarStyle.WAVY),
        )
        val preferences = PlayerPreferences().savePlayerLayout(layout).selectPlayerLayout(layout.id)
        val restored = Json.decodeFromString<PlayerPreferences>(Json.encodeToString(preferences))

        assertEquals(
            layout,
            restored.activePlayerLayout,
        )
        assertEquals(
            null,
            restored.selectPlayerLayout(
                PlayerLayoutPresets.Mx,
            ).activePlayerLayout.controls.seekbarStyle,
        )
    }

    @Test
    fun `built-in settings survive serialization without changing the preset or other layouts`() {
        val original = PlayerPreferences(
            activePlayerLayoutId = "missing",
            seekbarLayout = SeekbarLayout.TIME_ON_SIDES,
        )
        val preset = original.activePlayerLayout
        val options = PlayerLayoutOptions(showSystemBarsWithControls = false)
        val updated = original.savePlayerLayout(
            preset.copy(
                name = "Changed name",
                controls = PlayerLayoutPresets.emptyControls.copy(options = options),
            ),
        )
        val restored = Json.decodeFromString<PlayerPreferences>(Json.encodeToString(updated))
        val changedPreset = preset.copy(controls = preset.controls.copy(options = options))

        assertEquals(
            changedPreset,
            restored.activePlayerLayout,
        )
        assertEquals(
            SeekbarLayout.TIME_ON_SIDES,
            restored.effectiveSeekbarLayout,
        )
        assertEquals(
            original.selectPlayerLayout(PlayerLayoutPresets.Mx).activePlayerLayout,
            restored.selectPlayerLayout(PlayerLayoutPresets.Mx).activePlayerLayout,
        )
        assertTrue(restored.savedPlayerLayouts.isEmpty())
    }

    @Test
    fun `deleting an active custom layout falls back to YouTube and clears its seekbar override`() {
        val layout = SavedPlayerLayout(
            "custom",
            "Custom",
            PlayerLayoutControls(),
        )
        val other = layout.copy(id = "other")
        val options = PlayerLayoutOptions(controlBackground = PlayerControlBackground.MATERIAL_YOU)
        val preferences = PlayerPreferences(
            activePlayerLayoutId = layout.id,
            savedPlayerLayouts = listOf(
                layout,
                other,
            ),
            builtInLayoutOptions = mapOf(PlayerLayoutPresets.YouTube to options),
            seekbarLayout = SeekbarLayout.TIME_ON_SIDES,
        )

        val updated = preferences.deletePlayerLayout(layout.id)

        assertEquals(
            PlayerLayoutPresets.YouTube,
            updated.activePlayerLayout.id,
        )
        assertEquals(
            options,
            updated.activePlayerLayout.controls.options,
        )
        assertEquals(
            SeekbarLayout.TIME_ABOVE,
            updated.effectiveSeekbarLayout,
        )
        assertEquals(
            listOf(other),
            updated.savedPlayerLayouts,
        )
    }

    @Test
    fun `deleting an inactive custom layout keeps the active controls and protects presets`() {
        val layout = SavedPlayerLayout(
            "custom",
            "Custom",
            PlayerLayoutControls(),
        )
        val preferences = PlayerPreferences(
            activePlayerLayoutId = PlayerLayoutPresets.Mx,
            savedPlayerLayouts = listOf(layout),
            seekbarLayout = SeekbarLayout.TIME_ABOVE,
        )

        assertEquals(
            preferences,
            preferences.deletePlayerLayout(PlayerLayoutPresets.Mx),
        )
        assertEquals(
            preferences.copy(savedPlayerLayouts = emptyList()),
            preferences.deletePlayerLayout(layout.id),
        )
    }

    @Test
    fun `existing preferences keep tunneled playback disabled`() {
        val preferences = Json.decodeFromString<PlayerPreferences>(
            string = """{"autoplay":false,"preferredAudioLanguage":"en"}""",
        )

        assertFalse(preferences.enableTunneledPlayback)
        assertFalse(preferences.autoplay)
        assertEquals(
            "en",
            preferences.preferredAudioLanguage,
        )
    }

    @Test
    fun `tunneled playback survives serialization`() {
        val preferences = PlayerPreferences(enableTunneledPlayback = true)
        val restored = Json.decodeFromString<PlayerPreferences>(
            Json.encodeToString(value = preferences),
        )

        assertTrue(restored.enableTunneledPlayback)
        assertEquals(
            preferences,
            restored,
        )
    }

    @Test
    fun `fast seeking defaults on for existing preferences and can be disabled`() {
        val existing = Json.decodeFromString<PlayerPreferences>("{}")
        assertTrue(existing.enableFastSeeking)
        val disabled = existing.copy(enableFastSeeking = false)

        assertFalse(
            Json.decodeFromString<PlayerPreferences>(
                Json.encodeToString(disabled),
            ).enableFastSeeking,
        )
    }

    @Test
    fun `existing preferences without decoder choices default to hardware`() {
        val preferences = Json.decodeFromString<PlayerPreferences>("{}")

        assertEquals(
            VideoDecoderPreference.HARDWARE,
            preferences.localVideoDecoder,
        )
        assertEquals(
            VideoDecoderPreference.HARDWARE,
            preferences.networkVideoDecoder,
        )
    }

    @Test
    fun `local and network decoder choices survive serialization`() {
        val preferences = PlayerPreferences(
            localVideoDecoder = VideoDecoderPreference.HW_PLUS,
            networkVideoDecoder = VideoDecoderPreference.SOFTWARE,
        )

        assertEquals(
            preferences,
            Json.decodeFromString<PlayerPreferences>(Json.encodeToString(preferences)),
        )
    }
}
