package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private val layoutJson = Json { ignoreUnknownKeys = true }

fun migratePlayerLayouts(
    fields: JsonObject,
    migrateStandaloneSeekbar: Boolean = false,
): JsonObject {
    val legacyKeys = setOf(
        "controlsLayout",
        "portraitBottomControls",
        "landscapeBottomControls",
    )
    val migrated = (fields - legacyKeys).toMutableMap()
    if ("activePlayerLayoutId" in fields || "savedPlayerLayouts" in fields) {
        return JsonObject(migrated)
    }
    val seekbar = (fields["seekbarLayout"] as? JsonPrimitive)?.contentOrNull
        ?.let { value -> SeekbarLayout.entries.firstOrNull { it.name == value } }
    if (fields.keys.none { it in legacyKeys } && !(migrateStandaloneSeekbar && seekbar != null)) {
        return fields
    }

    fun legacyLayout(key: String): BottomControlsLayout {
        val value = fields[key] ?: return BottomControlsLayout.Default
        return try {
            layoutJson.decodeFromJsonElement(
                BottomControlsLayout.serializer(),
                value,
            ).updateLegacyDefaults()
        } catch (_: SerializationException) {
            BottomControlsLayout.Default
        }
    }

    val usedBottomControls = (fields["controlsLayout"] as? JsonPrimitive)?.contentOrNull == "BOTTOM"
    val portrait = legacyLayout("portraitBottomControls")
    val landscape = legacyLayout("landscapeBottomControls")
    val bottomSeekbar = seekbar ?: SeekbarLayout.TIME_ON_SIDES
    val bottomCustomized = portrait != BottomControlsLayout.Default ||
        landscape != BottomControlsLayout.Default ||
        (usedBottomControls && bottomSeekbar != SeekbarLayout.TIME_ON_SIDES)
    val centeredCustomized = !usedBottomControls && seekbar == SeekbarLayout.TIME_ON_SIDES
    val layouts = buildList {
        if (bottomCustomized) {
            add(
                SavedPlayerLayout(
                    id = PlayerLayoutPresets.Legacy,
                    name = "Previous layout",
                    controls = PlayerLayoutControls(
                        portrait,
                        landscape,
                        bottomSeekbar,
                    ),
                    basePresetId = PlayerLayoutPresets.Mx,
                ),
            )
        }
        if (centeredCustomized) {
            add(
                SavedPlayerLayout(
                    id = PlayerLayoutPresets.LegacyCentered,
                    name = "Previous centered layout",
                    controls = checkNotNull(PlayerLayoutPresets.find(PlayerLayoutPresets.YouTube))
                        .controls.copy(seekbarLayout = SeekbarLayout.TIME_ON_SIDES),
                    basePresetId = PlayerLayoutPresets.YouTube,
                ),
            )
        }
    }
    if (layouts.isNotEmpty()) {
        migrated["savedPlayerLayouts"] = layoutJson.encodeToJsonElement(
            ListSerializer(SavedPlayerLayout.serializer()),
            layouts,
        )
    }
    migrated["seekbarLayout"] = JsonNull
    migrated["activePlayerLayoutId"] = JsonPrimitive(
        when {
            usedBottomControls && bottomCustomized -> PlayerLayoutPresets.Legacy
            usedBottomControls -> PlayerLayoutPresets.Mx
            centeredCustomized -> PlayerLayoutPresets.LegacyCentered
            else -> PlayerLayoutPresets.YouTube
        },
    )
    return JsonObject(migrated)
}
