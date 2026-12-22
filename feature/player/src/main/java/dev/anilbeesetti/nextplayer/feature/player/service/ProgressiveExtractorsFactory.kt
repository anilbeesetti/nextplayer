package dev.anilbeesetti.nextplayer.feature.player.service

import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.text.SubtitleParser
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegSubtitleExtractorsFactory

@UnstableApi
internal class ProgressiveExtractorsFactory : ExtractorsFactory {
    private val standard = FfmpegSubtitleExtractorsFactory()
    private val sequentialMatroska = FfmpegSubtitleExtractorsFactory(
        matroskaFlags = MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES,
    )

    override fun createExtractors() = standard.createExtractors()

    override fun createExtractors(
        uri: Uri,
        responseHeaders: Map<String, List<String>>,
    ): Array<Extractor> {
        val scheme = uri.scheme?.lowercase()
        val rangesDisabled = (scheme == "http" || scheme == "https") &&
            responseHeaders.any { (name, values) ->
                name.lowercase() == "accept-ranges" &&
                    values.any { it.trim().lowercase() == "none" }
            }

        // Seeking to the Matroska index can read the whole file on a sequential HTTP response.
        val factory = if (rangesDisabled) sequentialMatroska else standard
        return factory.createExtractors(
            uri,
            responseHeaders,
        )
    }

    override fun setSubtitleParserFactory(factory: SubtitleParser.Factory) = apply {
        standard.setSubtitleParserFactory(factory)
        sequentialMatroska.setSubtitleParserFactory(factory)
    }

    override fun setParseHagcMetadata(parseHagcMetadata: Boolean) = apply {
        standard.setParseHagcMetadata(parseHagcMetadata)
        sequentialMatroska.setParseHagcMetadata(parseHagcMetadata)
    }

    @Suppress(
        "DEPRECATION",
        "OVERRIDE_DEPRECATION",
    )
    override fun experimentalSetTextTrackTranscodingEnabled(enabled: Boolean) = apply {
        standard.experimentalSetTextTrackTranscodingEnabled(enabled)
        sequentialMatroska.experimentalSetTextTrackTranscodingEnabled(enabled)
    }
}
