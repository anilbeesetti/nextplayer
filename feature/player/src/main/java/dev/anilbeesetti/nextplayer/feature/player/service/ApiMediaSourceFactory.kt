package dev.anilbeesetti.nextplayer.feature.player.service

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.media3.common.C
import androidx.media3.common.FileTypes
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.ParserException
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.HttpUtil
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.UnrecognizedInputFormatException
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import dev.anilbeesetti.nextplayer.core.media.network.NetworkUri
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.VideoDecoderPreference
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
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.withSeekableSubtitles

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
        val useFfmpegExtractor = mediaItem.usesFfmpegExtractor
        val rangeProbeUri = mediaItem.rangeProbeUri()
        val sources = RequestHeadersDataSourceFactory(
            dataSourceFactory,
            mediaItem.apiHeaders,
            rangeProbeUri,
        )
        val preferredCharset = subtitleTextEncoding().toSubtitleCharset()
        val sidecarParsers = ExternalSubtitleParsers(preferredCharset)
        val useEmbeddedStyles = applyEmbeddedStyles()
        if (useFfmpegExtractor) {
            return FfmpegMediaSourceFactory(sources).createMediaSource(
                item = mediaItem,
                subtitleRenderingMode = if (useEmbeddedStyles) {
                    SubtitleRenderingMode.FFMPEG
                } else {
                    SubtitleRenderingMode.MEDIA3
                },
                sidecarSubtitleParserFactory = sidecarParsers,
                transformAssSidecar = sidecarParsers::normalizeAss,
            )
        }
        val sidecarTracks = mediaItem.localConfiguration?.subtitleConfigurations.orEmpty()
            .mapTo(mutableSetOf()) { it.mimeType to it.id }
        val defaultParsers = DefaultSubtitleParserFactory()
        val parsers = object : SubtitleParser.Factory by defaultParsers {
            override fun create(format: Format): SubtitleParser =
                if (format.containerMimeType == null &&
                    (format.sampleMimeType to format.id) in sidecarTracks
                ) {
                    sidecarParsers.create(format)
                } else {
                    defaultParsers.create(format)
                }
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
            factory.withFfmpegSubtitles(
                sources,
                parsers,
                sidecarParsers::normalizeAss,
            )
        } else {
            factory.withSeekableSubtitles(sources).setSubtitleParserFactory(parsers)
        }
        return subtitleFactory.createMediaSource(mediaItem)
    }
}

private val Uri.isHttp: Boolean
    get() {
        val normalizedScheme = scheme?.lowercase()
        return normalizedScheme == "http" || normalizedScheme == "https"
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
                if (!dataSpec.uri.isHttp) return source.open(dataSpec)

                val requestHeaders = headers + dataSpec.httpRequestHeaders
                val probeRanges = dataSpec.uri == rangeProbeUri &&
                    dataSpec.httpMethod == DataSpec.HTTP_METHOD_GET &&
                    dataSpec.position == 0L && dataSpec.length == C.LENGTH_UNSET.toLong() &&
                    requestHeaders.keys.none { it.lowercase() == "range" }
                if (dataSpec.uri == rangeProbeUri) rangeProbeSent = probeRanges

                val request = dataSpec.buildUpon().setHttpRequestHeaders(requestHeaders).build()
                if (!probeRanges) return source.open(request)

                val length = try {
                    source.open(
                        request.buildUpon()
                            .setHttpRequestHeaders(requestHeaders + ("Range" to "bytes=0-"))
                            .build(),
                    )
                } catch (error: HttpDataSource.InvalidResponseCodeException) {
                    if (error.responseCode != 416 && error.responseCode != 400) throw error
                    rangeProbeSent = false
                    source.close()
                    return source.open(request)
                }
                val contentRange = source.responseHeaders.entries
                    .firstOrNull { it.key.lowercase() == "content-range" }
                    ?.value?.firstOrNull()
                val documentSize = HttpUtil.getDocumentSize(contentRange)
                // A rejected probe or a capped 206 should not replace the normal full response.
                if (length >= 0 && documentSize > length) {
                    rangeProbeSent = false
                    source.close()
                    return source.open(request)
                }
                return length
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

internal fun MediaItem.withPreferredVideoDecoder(
    context: Context,
    preferences: PlayerPreferences,
    savedDecoder: VideoDecoderPreference? = null,
): MediaItem {
    if (mediaMetadata.videoDecoderMode != null) return this
    val mode = savedDecoder?.decoderMode ?: preferences.defaultVideoDecoderFor(this)
    // MPEG program streams marked by the service still need the compatibility reader for DVD audio.
    if (savedDecoder == null &&
        mode == DecoderMode.HARDWARE &&
        mediaMetadata.ffmpegExtraction &&
        isMpegProgramStream(context)
    ) {
        return this
    }
    return withVideoDecoder(
        mode,
        useFfmpegForSoftware =
            mode == DecoderMode.FFMPEG && !requiresStandardReaderForSoftware(context),
    )
}

internal fun PlayerPreferences.defaultVideoDecoderFor(item: MediaItem?): DecoderMode {
    val preference = if (item?.isNetworkMediaItem() == true) {
        networkVideoDecoder
    } else {
        localVideoDecoder
    }
    return preference.decoderMode
}

private val VideoDecoderPreference.decoderMode: DecoderMode
    get() = when (this) {
        VideoDecoderPreference.HARDWARE -> DecoderMode.HARDWARE
        VideoDecoderPreference.HW_PLUS -> DecoderMode.HW_PLUS
        VideoDecoderPreference.SOFTWARE -> DecoderMode.FFMPEG
    }

internal fun MediaItem.isNetworkMediaItem(): Boolean {
    val uri = localConfiguration?.uri ?: return false
    return uri.scheme?.lowercase() in REMOTE_SCHEMES || NetworkUri.isNetworkUri(uri)
}

/** Schemes Media3 streams directly. Other supported network schemes are handled by NetworkUri. */
private val REMOTE_SCHEMES = setOf(
    "http",
    "https",
    "rtsp",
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

internal fun MediaItem.containerMimeType(context: Context): String? {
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

internal fun MediaItem.keepsStreamingMatroskaReader(containerMimeType: String?): Boolean =
    (containerMimeType == MimeTypes.VIDEO_MATROSKA || containerMimeType == MimeTypes.VIDEO_WEBM) &&
        rangeProbeUri() != null

@UnstableApi
internal fun MediaItem.rangeProbeUri(): Uri? {
    val config = localConfiguration ?: return null
    if (!config.uri.isHttp || usesFfmpegExtractor ||
        Util.inferContentType(
            config.uri,
            config.mimeType,
        ) != C.CONTENT_TYPE_OTHER
    ) {
        return null
    }

    val mimeType = FileTypes.inferFileTypeFromMimeType(config.mimeType)
    val fileType = if (mimeType == FileTypes.UNKNOWN) {
        FileTypes.inferFileTypeFromUri(config.uri)
    } else {
        mimeType
    }
    return config.uri.takeIf { fileType == FileTypes.MATROSKA || fileType == FileTypes.UNKNOWN }
}
