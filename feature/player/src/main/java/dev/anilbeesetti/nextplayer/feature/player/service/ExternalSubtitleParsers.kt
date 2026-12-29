package dev.anilbeesetti.nextplayer.feature.player.service

import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.Subtitle
import androidx.media3.extractor.text.SubtitleParser
import dev.anilbeesetti.nextplayer.core.common.extensions.detectSubtitleCharset
import dev.anilbeesetti.nextplayer.core.common.extensions.normalizeSubtitleToUtf8
import java.nio.charset.Charset
import java.util.function.Consumer

internal fun String.toSubtitleCharset(): Charset? =
    takeIf { it.isNotEmpty() }?.let { runCatching { Charset.forName(it) }.getOrNull() }

@UnstableApi
internal class ExternalSubtitleParsers(private val charset: Charset?) : SubtitleParser.Factory {
    private val delegate = DefaultSubtitleParserFactory { data, offset, length ->
        charset ?: detectSubtitleCharset(
            data,
            offset,
            length,
        )
    }

    override fun supportsFormat(format: Format): Boolean = delegate.supportsFormat(format)

    override fun getCueReplacementBehavior(format: Format): Int =
        delegate.getCueReplacementBehavior(format)

    override fun create(format: Format): SubtitleParser {
        val parser = delegate.create(format)
        return when (format.sampleMimeType) {
            MimeTypes.TEXT_SSA, MimeTypes.TEXT_VTT -> Utf8SubtitleParser(
                parser,
                charset,
                isXml = false,
            )

            MimeTypes.APPLICATION_TTML -> Utf8SubtitleParser(
                parser,
                charset,
                isXml = true,
            )

            else -> parser
        }
    }

    fun normalizeAss(data: ByteArray): ByteArray = normalizeSubtitleToUtf8(
        data,
        0,
        data.size,
        preferredCharset = charset,
    ) ?: data
}

@UnstableApi
private class Utf8SubtitleParser(
    private val delegate: SubtitleParser,
    private val charset: Charset?,
    private val isXml: Boolean,
) : SubtitleParser by delegate {
    override fun parse(
        data: ByteArray,
        outputOptions: SubtitleParser.OutputOptions,
        output: Consumer<CuesWithTiming>,
    ) = parse(
        data,
        0,
        data.size,
        outputOptions,
        output,
    )

    override fun parse(
        data: ByteArray,
        offset: Int,
        length: Int,
        outputOptions: SubtitleParser.OutputOptions,
        output: Consumer<CuesWithTiming>,
    ) = withUtf8(
        data,
        offset,
        length,
    ) { bytes, start, size ->
        delegate.parse(
            bytes,
            start,
            size,
            outputOptions,
            output,
        )
    }

    override fun parseToLegacySubtitle(data: ByteArray, offset: Int, length: Int): Subtitle =
        withUtf8(
            data,
            offset,
            length,
            delegate::parseToLegacySubtitle,
        )

    private inline fun <T> withUtf8(
        data: ByteArray,
        offset: Int,
        length: Int,
        parse: (ByteArray, Int, Int) -> T,
    ): T {
        val normalized = normalizeSubtitleToUtf8(
            data,
            offset,
            length,
            charset,
            isXml,
        )
        return if (normalized == null) {
            parse(
                data,
                offset,
                length,
            )
        } else {
            parse(
                normalized,
                0,
                normalized.size,
            )
        }
    }
}
