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
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.UnrecognizedInputFormatException
import dev.anilbeesetti.nextplayer.feature.player.dolbyvision.DolbyVisionExtractorsFactory
import dev.anilbeesetti.nextplayer.feature.player.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudio
import dev.anilbeesetti.nextplayer.feature.player.extensions.ffmpegExtraction
import dev.anilbeesetti.nextplayer.feature.player.extensions.videoDecoderMode
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.utils.apiHeaders
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegMediaSourceFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.SubtitleRenderingMode
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.withFfmpegSubtitles

/** Creates independent sources so headers follow an item, including manifests, segments and subtitles. */
@UnstableApi
internal class ApiMediaSourceFactory(
    private val context: Context,
    private val dataSourceFactory: DataSource.Factory,
    private val applyEmbeddedStyles: () -> Boolean,
    private val convertDolbyVision: () -> Boolean,
    private val probeDolbyVision: () -> Boolean,
    private val onNativeHdr10PlusDetected: () -> Unit,
) : MediaSource.Factory by DefaultMediaSourceFactory(
    context,
).setDataSourceFactory(dataSourceFactory) {
    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val config = mediaItem.localConfiguration
        val useFfmpegExtractor = mediaItem.usesFfmpegExtractor
        val rangeProbeUri = config?.takeIf {
            !useFfmpegExtractor && Util.inferContentType(
                it.uri,
                it.mimeType,
            ) == C.CONTENT_TYPE_OTHER
        }?.uri
        val sources = RequestHeadersDataSourceFactory(
            dataSourceFactory,
            mediaItem.apiHeaders,
            rangeProbeUri,
        )
        val useEmbeddedStyles = applyEmbeddedStyles()
        if (useFfmpegExtractor) {
            return FfmpegMediaSourceFactory(sources).createMediaSource(
                item = mediaItem,
                subtitleRenderingMode = if (useEmbeddedStyles) {
                    SubtitleRenderingMode.FFMPEG
                } else {
                    SubtitleRenderingMode.MEDIA3
                },
            )
        }
        val extractors = ProgressiveExtractorsFactory(sources::didProbeRanges)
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

@UnstableApi
internal class RequestHeadersDataSourceFactory(
    private val delegate: DataSource.Factory,
    private val headers: Map<String, String>,
    private val rangeProbeUri: Uri? = null,
) : DataSource.Factory {
    @Volatile
    private var rangeProbeSent = false

    fun didProbeRanges(uri: Uri): Boolean = uri == rangeProbeUri && rangeProbeSent

    override fun createDataSource(): DataSource {
        val source = delegate.createDataSource()
        return object : DataSource by source {
            // Kotlin delegation leaves the Java default implementation, which returns no headers.
            override fun getResponseHeaders(): Map<String, List<String>> = source.responseHeaders

            override fun open(dataSpec: DataSpec): Long {
                val scheme = dataSpec.uri.scheme?.lowercase()
                if (scheme != "http" && scheme != "https") return source.open(dataSpec)

                val requestHeaders = headers + dataSpec.httpRequestHeaders
                val probeRanges = dataSpec.uri == rangeProbeUri &&
                    dataSpec.httpMethod == DataSpec.HTTP_METHOD_GET &&
                    dataSpec.position == 0L && dataSpec.length == C.LENGTH_UNSET.toLong() &&
                    requestHeaders.keys.none { it.lowercase() == "range" }
                if (dataSpec.uri == rangeProbeUri) rangeProbeSent = probeRanges

                val httpHeaders = if (probeRanges) {
                    requestHeaders + ("Range" to "bytes=0-")
                } else {
                    requestHeaders
                }
                return source.open(dataSpec.buildUpon().setHttpRequestHeaders(httpHeaders).build())
            }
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

internal fun MediaItem.keepsStreamingMatroskaReader(containerMimeType: String?): Boolean {
    val scheme = localConfiguration?.uri?.scheme?.lowercase()
    return !usesFfmpegExtractor && containerMimeType == MimeTypes.VIDEO_MATROSKA &&
        (scheme == "http" || scheme == "https")
}
