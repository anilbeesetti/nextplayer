package dev.anilbeesetti.nextplayer.core.datastore.serializer

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.migratePlayerLayouts
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

object PlayerPreferencesSerializer : Serializer<PlayerPreferences> {

    private val jsonFormat = Json {
        ignoreUnknownKeys = true
        // Older versions allowed explicit null for an unset decoder preference.
        coerceInputValues = true
    }

    override val defaultValue: PlayerPreferences
        get() = PlayerPreferences()

    override suspend fun readFrom(input: InputStream): PlayerPreferences {
        try {
            val fields =
                jsonFormat.parseToJsonElement(input.readBytes().decodeToString()) as? JsonObject
                    ?: throw SerializationException("Expected a player preferences object")
            val preferences = jsonFormat.decodeFromJsonElement(
                PlayerPreferences.serializer(),
                migratePlayerLayouts(
                    fields,
                    migrateStandaloneSeekbar = true,
                ),
            )
            // Older versions omitted the flag when long press was off.
            return if ("useLongPressControls" !in fields) {
                preferences.copy(useLongPressControls = false)
            } else {
                preferences
            }
        } catch (exception: SerializationException) {
            throw CorruptionException(
                message = "Cannot read datastore",
                cause = exception,
            )
        }
    }

    @Suppress("BlockingMethodInNonBlockingContext")
    override suspend fun writeTo(t: PlayerPreferences, output: OutputStream) {
        output.write(
            jsonFormat.encodeToString(
                serializer = PlayerPreferences.serializer(),
                value = t,
            ).encodeToByteArray(),
        )
    }
}
