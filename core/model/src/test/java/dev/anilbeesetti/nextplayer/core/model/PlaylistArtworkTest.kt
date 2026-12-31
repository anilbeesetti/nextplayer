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
    fun savedStarWithoutCustomScaleUsesTheLargerDefault() {
        val saved = """
            {"type":"dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork.Icon","icon":"STAR","shape":"STAR"}
        """.trimIndent()
        val artwork = Json.decodeFromString<PlaylistArtwork>(saved) as PlaylistArtwork.Icon

        assertEquals(
            1.45f,
            artwork.starScale,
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
            starScale = 0.8f,
        )

        assertEquals(
            artwork,
            Json.decodeFromString<PlaylistArtwork>(Json.encodeToString(artwork)),
        )
    }
}
