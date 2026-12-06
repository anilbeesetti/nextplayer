package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistArtworkTest {
    @Test
    fun previouslySavedIconsKeepDefaultStyling() {
        val saved = """
            {"type":"dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork.Icon","icon":"STAR"}
        """.trimIndent()
        assertEquals(
            PlaylistArtwork.Icon(PlaylistIcon.STAR),
            Json.decodeFromString<PlaylistArtwork>(saved),
        )
    }

    @Test
    fun customIconStylingRoundTrips() {
        val artwork: PlaylistArtwork = PlaylistArtwork.Icon(
            icon = PlaylistIcon.HEADPHONES,
            color = PlaylistIconColor.TERTIARY,
            shape = PlaylistIconShape.STAR,
            starSides = 7,
            starRotation = 25f,
        )

        assertEquals(
            artwork,
            Json.decodeFromString<PlaylistArtwork>(Json.encodeToString(artwork)),
        )
    }
}
