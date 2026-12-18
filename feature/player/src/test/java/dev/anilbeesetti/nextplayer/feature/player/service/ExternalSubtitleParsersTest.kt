package dev.anilbeesetti.nextplayer.feature.player.service

import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.SubtitleParser
import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
@UnstableApi
class ExternalSubtitleParsersTest {
    @Test
    fun legacyWebVttUsesTheSelectedEncodingWithinTheRequestedRange() {
        val windows1251 = Charset.forName("windows-1251")
        val data = "WEBVTT\n\n00:01.000 --> 00:04.000\nДа\n".toByteArray(windows1251)
        val parser = ExternalSubtitleParsers(windows1251).create(subtitleFormat(MimeTypes.TEXT_VTT))
        val text = mutableListOf<String>()

        parser.parse(
            byteArrayOf(
                0,
                0,
            ) + data + byteArrayOf(0),
            2,
            data.size,
            SubtitleParser.OutputOptions.allCues(),
        ) {
            text += it.cues.map { cue -> cue.text.toString() }
        }

        assertEquals(
            listOf("Да"),
            text,
        )
    }

    @Test
    fun legacySsaWorksThroughTheLegacyParserAndNativeScriptTransform() {
        val windows1251 = Charset.forName("windows-1251")
        val script = """
            [Script Info]
            ScriptType: v4.00+

            [Events]
            Format: Start, End, Text
            Dialogue: 0:00:01.00,0:00:04.00,Да
        """.trimIndent()
        val parsers = ExternalSubtitleParsers(windows1251)
        val parser = parsers.create(subtitleFormat(MimeTypes.TEXT_SSA))
        val data = script.toByteArray(windows1251)

        val subtitle = parser.parseToLegacySubtitle(
            data,
            0,
            data.size,
        )

        assertEquals(
            "Да",
            subtitle.getCues(2_000_000).single().text.toString(),
        )
        assertEquals(
            script,
            parsers.normalizeAss(data).decodeToString(),
        )
    }

    @Test
    fun ttmlAutoDetectsItsXmlDeclaration() {
        val document = """
            <?xml version="1.0" encoding="windows-1251"?>
            <tt xmlns="http://www.w3.org/ns/ttml"><body><div>
            <p begin="1s" end="4s">Да</p>
            </div></body></tt>
        """.trimIndent()
        val parser = ExternalSubtitleParsers(
            null,
        ).create(subtitleFormat(MimeTypes.APPLICATION_TTML))
        val data = document.toByteArray(Charset.forName("windows-1251"))

        val subtitle = parser.parseToLegacySubtitle(
            data,
            0,
            data.size,
        )

        assertEquals(
            "Да",
            subtitle.getCues(2_000_000).single().text.toString(),
        )
    }

    private fun subtitleFormat(mimeType: String): Format =
        Format.Builder().setSampleMimeType(mimeType).build()
}
