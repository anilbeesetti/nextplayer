package dev.anilbeesetti.nextplayer.feature.player.service

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.ParserException
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceInputStream
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.UnrecognizedInputFormatException
import dev.anilbeesetti.nextplayer.core.common.extensions.subtitleToUtf8
import dev.anilbeesetti.nextplayer.feature.player.dolbyvision.DolbyVisionExtractorsFactory
import dev.anilbeesetti.nextplayer.feature.player.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudio
import dev.anilbeesetti.nextplayer.feature.player.extensions.ffmpegExtraction
import dev.anilbeesetti.nextplayer.feature.player.extensions.videoDecoderMode
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.utils.apiHeaders
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegMediaSourceFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegSubtitleExtractorsFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.SubtitleRenderingMode
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.withFfmpegSubtitles
import java.nio.charset.Charset

/** Creates independent sources so headers follow an item, including manifests, segments and subtitles. */
@UnstableApi
internal class ApiMediaSourceFactory(
    private val context: Context,
    private val dataSourceFactory: DataSource.Factory,
    private val applyEmbeddedStyles: () -> Boolean,
    private val subtitleTextEncoding: () -> String,
    private val convertDolbyVision: () -> Boolean,
    private val probeDolbyVision: () -> Boolean,
    private val onNativeHdr10PlusDetected: () -> Unit,
) : MediaSource.Factory by DefaultMediaSourceFactory(
    context,
).setDataSourceFactory(dataSourceFactory) {
    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val requestSources = RequestHeadersDataSourceFactory(
            dataSourceFactory,
            mediaItem.apiHeaders,
        )
        val configuration = mediaItem.localConfiguration
        val remoteSubRipUris = configuration?.subtitleConfigurations.orEmpty()
            .filter {
                it.mimeType == MimeTypes.APPLICATION_SUBRIP && it.uri.isHttp &&
                    it.uri != configuration?.uri
            }
            .mapTo(mutableSetOf()) { it.uri }
        val sources = if (remoteSubRipUris.isEmpty()) {
            requestSources
        } else {
            RemoteSubRipDataSourceFactory(
                requestSources,
                remoteSubRipUris,
                subtitleTextEncoding().takeIf {
                    it.isNotEmpty() && Charset.isSupported(it)
                }?.let(Charset::forName),
            )
        }
        val useEmbeddedStyles = applyEmbeddedStyles()
        if (mediaItem.usesFfmpegExtractor) {
            return FfmpegMediaSourceFactory(sources).createMediaSource(
                item = mediaItem,
                subtitleRenderingMode = if (useEmbeddedStyles) {
                    SubtitleRenderingMode.FFMPEG
                } else {
                    SubtitleRenderingMode.MEDIA3
                },
            )
        }
        val extractors = FfmpegSubtitleExtractorsFactory()
        val factory = DefaultMediaSourceFactory(
            context,
            if (mediaItem.supportsDolbyVisionConversion) {
                DolbyVisionExtractorsFactory(
                    extractors,
                    convertDolbyVision,
                    probeDolbyVision,
                    onNativeHdr10PlusDetected,
                )
            } else {
                extractors
            },
        ).setDataSourceFactory(sources)
        val subtitleFactory = if (useEmbeddedStyles) {
            factory.withFfmpegSubtitles(sources)
        } else {
            factory
        }
        return subtitleFactory.createMediaSource(mediaItem)
    }
}

/** Normalizes remote SubRip before either extractor parses it. The upstream source supplies the request headers. */
@UnstableApi
internal class RemoteSubRipDataSourceFactory(
    private val delegate: DataSource.Factory,
    private val subtitleUris: Set<Uri>,
    private val charset: Charset?,
) : DataSource.Factory {
    override fun createDataSource(): DataSource {
        val upstream = delegate.createDataSource()
        return object : DataSource by upstream {
            private var subtitle: ByteArrayDataSource? = null

            override fun open(dataSpec: DataSpec): Long {
                if (dataSpec.uri !in subtitleUris) return upstream.open(dataSpec)
                val fullRequest = dataSpec.buildUpon().setPosition(
                    0L,
                ).setLength(C.LENGTH_UNSET.toLong()).build()
                val source = ByteArrayDataSource {
                    DataSourceInputStream(
                        upstream,
                        fullRequest,
                    ).use {
                        it.readBytes().subtitleToUtf8(charset)
                    }
                }
                subtitle = source
                return source.open(dataSpec)
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                (subtitle ?: upstream).read(
                    buffer,
                    offset,
                    length,
                )

            override fun getUri(): Uri? = subtitle?.uri ?: upstream.uri

            override fun close() {
                val source = subtitle
                subtitle = null
                (source ?: upstream).close()
            }
        }
    }
}

private val Uri.isHttp: Boolean get() = scheme == "http" || scheme == "https"

@UnstableApi
internal class RequestHeadersDataSourceFactory(
    private val delegate: DataSource.Factory,
    private val headers: Map<String, String>,
) : DataSource.Factory {
    override fun createDataSource(): DataSource {
        val source = delegate.createDataSource()
        return object : DataSource by source {
            override fun open(dataSpec: DataSpec): Long = source.open(
                if (dataSpec.uri.isHttp) {
                    dataSpec.buildUpon().setHttpRequestHeaders(
                        headers + dataSpec.httpRequestHeaders,
                    ).build()
                } else {
                    dataSpec
                },
            )
        }
    }
}

@get:UnstableApi
internal val MediaItem.supportsDolbyVisionConversion: Boolean
    get() {
        val config = localConfiguration ?: return false
        return !usesFfmpegExtractor && mediaMetadata.videoDecoderMode != DecoderMode.FFMPEG &&
            config.drmConfiguration == null &&
            Util.inferContentType(
                config.uri,
                config.mimeType,
            ) == C.CONTENT_TYPE_OTHER
    }

@get:UnstableApi
internal val MediaItem.usesFfmpegExtractor: Boolean
    get() {
        val config = localConfiguration ?: return false
        return mediaMetadata.ffmpegExtraction && config.drmConfiguration == null &&
            Util.inferContentType(
                config.uri,
                config.mimeType,
            ) == C.CONTENT_TYPE_OTHER
    }

internal val MediaItem.videoDecoderBackend: DecoderMode
    get() = when {
        mediaMetadata.videoDecoderMode == DecoderMode.FFMPEG -> DecoderMode.FFMPEG
        usesFfmpegExtractor -> DecoderMode.HW_PLUS
        else -> DecoderMode.HARDWARE
    }

internal fun MediaItem.withVideoDecoder(
    mode: DecoderMode,
    useFfmpegForSoftware: Boolean,
    useFfmpegForAuto: Boolean = mediaMetadata.ffmpegExtraction,
): MediaItem = copy(
    videoDecoderMode = mode,
    ffmpegExtraction = when (mode) {
        DecoderMode.HW_PLUS -> true
        DecoderMode.FFMPEG -> useFfmpegForSoftware
        DecoderMode.HARDWARE -> false
        DecoderMode.AUTO -> useFfmpegForAuto
    },
)

internal fun MediaItem.hasPrimaryParserError(error: Throwable): Boolean {
    val config = localConfiguration ?: return false
    val parserError = generateSequence(error) {
        it.cause
    }.filterIsInstance<ParserException>().firstOrNull()
    return when (parserError) {
        null -> false
        is UnrecognizedInputFormatException -> parserError.uri == config.uri
        else -> mediaMetadata.externalAudio.isEmpty() && config.subtitleConfigurations.isEmpty()
    }
}

internal fun MediaItem.isMpegProgramStream(context: Context): Boolean =
    containerMimeType(context) in listOf(
        "video/mpeg",
        "video/mp2p",
    )

// The standard readers preserve embedded TX3G and WebVTT in software mode.
internal fun MediaItem.requiresStandardReaderForSoftware(context: Context): Boolean =
    containerMimeType(context) in listOf(
        "video/mp4",
        "video/webm",
    )

private fun MediaItem.containerMimeType(context: Context): String? {
    val config = localConfiguration ?: return null
    val extension = config.uri.lastPathSegment?.substringAfterLast('.')?.lowercase()
    return config.mimeType ?: if (config.uri.scheme == "content") {
        runCatching { context.contentResolver.getType(config.uri) }.getOrNull()
    } else if (extension == "vob") {
        "video/mpeg"
    } else {
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
    }
}
