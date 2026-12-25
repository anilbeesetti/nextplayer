package dev.anilbeesetti.nextplayer.feature.player.cast

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.PowerManager
import androidx.core.content.getSystemService
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceInputStream
import androidx.media3.datasource.DataSpec
import com.google.common.io.ByteStreams
import dev.anilbeesetti.cast.CastSubtitle
import fi.iki.elonen.NanoHTTPD
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.UUID

/** Serves one media item at an unguessable URL for the duration of a Cast transfer. */
@UnstableApi
internal class LocalCastServer(
    context: Context,
    private val uri: Uri,
    private val mimeType: String,
    private val dataSourceFactory: DataSource.Factory,
) : NanoHTTPD(0) {
    private val wakeLock = context.getSystemService<PowerManager>()
        ?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "NextPlayer:LocalCast",
        )
        ?.apply { setReferenceCounted(false) }

    @Suppress("DEPRECATION")
    private val wifiLock = context.applicationContext.getSystemService<WifiManager>()
        ?.createWifiLock(
            WifiManager.WIFI_MODE_FULL_HIGH_PERF,
            "NextPlayer:LocalCast",
        )
        ?.apply { setReferenceCounted(false) }
    private val path = "/${UUID.randomUUID()}"
    private val subtitles = mutableMapOf<Long, ByteArray>()

    @Volatile
    private var matroskaTracks: MatroskaTracks? = null

    fun inspectAudioTracks(): List<MatroskaTracks.Track> {
        if (uri.scheme !in setOf(
                "file",
                "content",
            ) ||
            mimeType !in setOf(
                "video/x-matroska",
                "video/matroska",
                "video/webm",
            )
        ) {
            return emptyList()
        }
        val tracks = runCatching {
            readPrefix(
                uri,
                MatroskaTracks.MAX_HEADER_BYTES,
            ).let(MatroskaTracks::parse)
        }.getOrNull()
        matroskaTracks = tracks
        return tracks?.audioTracks.orEmpty()
    }

    fun audioUrl(mediaUrl: String, number: Long): String = "$mediaUrl/audio/$number"

    fun addSubtitle(
        mediaUrl: String,
        id: Long,
        subtitle: MediaItem.SubtitleConfiguration,
    ): CastSubtitle? {
        val mime = subtitle.mimeType ?: return null
        val data = runCatching {
            val bytes = readPrefix(
                subtitle.uri,
                MAX_SUBTITLE_BYTES + 1,
            )
            require(bytes.size <= MAX_SUBTITLE_BYTES)
            if (mime == MimeTypes.TEXT_VTT) {
                bytes
            } else {
                castWebVtt(
                    bytes,
                    mime,
                )
            }
        }.getOrNull() ?: return null
        synchronized(subtitles) { subtitles[id] = data }
        return CastSubtitle(
            id,
            "$mediaUrl/subtitle/$id.vtt",
            subtitle.label,
            subtitle.language,
        )
    }

    private fun readPrefix(uri: Uri, limit: Int): ByteArray = DataSourceInputStream(
        dataSourceFactory.createDataSource(),
        DataSpec(uri),
    ).use {
        ByteStreams.limit(
            it,
            limit.toLong(),
        ).readBytes()
    }

    init {
        setAsyncRunner(object : DefaultAsyncRunner() {
            override fun exec(code: ClientHandler) {
                if (running.size >= 8) code.close() else super.exec(code)
            }
        })
    }

    @Synchronized
    fun startServing(host: String): String {
        try {
            start(
                SOCKET_READ_TIMEOUT,
                true,
            )
            setPlaybackActive(true)
        } catch (error: Exception) {
            stop()
            throw error
        }
        return "http://$host:$listeningPort$path"
    }

    @Synchronized
    fun setPlaybackActive(active: Boolean) {
        if (active) {
            if (wakeLock?.isHeld == false) wakeLock.acquire()
            if (wifiLock?.isHeld == false) wifiLock.acquire()
        } else {
            if (wifiLock?.isHeld == true) wifiLock.release()
            if (wakeLock?.isHeld == true) wakeLock.release()
        }
    }

    @Synchronized
    override fun stop() {
        try {
            super.stop()
        } finally {
            setPlaybackActive(false)
        }
    }

    private val lengthLock = Any()
    private var cachedLength: Long? = null

    private fun resourceLength(): Long = synchronized(lengthLock) {
        cachedLength ?: dataSourceFactory.createDataSource().let { source ->
            try {
                source.open(DataSpec(uri)).also { cachedLength = it }
            } finally {
                source.close()
            }
        }
    }

    override fun serve(session: IHTTPSession): Response {
        val route = session.uri
        val audio = matroskaTracks
        val audioNumber = route.takeIf {
            it.startsWith("$path/audio/")
        }?.substringAfterLast('/')?.toLongOrNull()
        val subtitleId = route.takeIf { it.startsWith("$path/subtitle/") && it.endsWith(".vtt") }
            ?.substringAfterLast('/').orEmpty().removeSuffix(".vtt").toLongOrNull()
        val subtitle = subtitleId?.let { synchronized(subtitles) { subtitles[it] } }
        val isAlternateAudio = audioNumber != null && audio?.audioTracks?.any {
            it.number == audioNumber
        } == true
        if (route != path && !isAlternateAudio && subtitle == null) {
            return error(Response.Status.NOT_FOUND)
        }
        if (session.method != Method.GET && session.method != Method.HEAD) {
            return error(Response.Status.METHOD_NOT_ALLOWED).apply {
                addHeader(
                    "Allow",
                    "GET, HEAD",
                )
            }
        }
        if (subtitle != null) {
            val body = if (session.method == Method.HEAD) byteArrayOf() else subtitle
            return newFixedLengthResponse(
                Response.Status.OK,
                "text/vtt; charset=utf-8",
                ByteArrayInputStream(body),
                subtitle.size.toLong(),
            ).apply {
                addHeader(
                    "Access-Control-Allow-Origin",
                    "*",
                )
                addHeader(
                    "Cache-Control",
                    "no-store",
                )
            }
        }
        var input: DataSourceInputStream? = null
        return try {
            val total = resourceLength()
            val rangeHeader = session.headers["range"]
            val range = if (rangeHeader == null || total == C.LENGTH_UNSET.toLong()) {
                null
            } else {
                byteRange(
                    rangeHeader,
                    total,
                )
                    ?: return error(Response.Status.RANGE_NOT_SATISFIABLE).apply {
                        addHeader(
                            "Content-Range",
                            "bytes */${if (total >= 0) total else "*"}",
                        )
                    }
            }
            val start = range?.first ?: 0
            val length = range?.let { it.last - it.first + 1 } ?: total
            val status = if (range != null) Response.Status.PARTIAL_CONTENT else Response.Status.OK
            val stream = if (session.method == Method.HEAD) {
                java.io.ByteArrayInputStream(byteArrayOf())
            } else {
                DataSourceInputStream(
                    dataSourceFactory.createDataSource(),
                    DataSpec.Builder().setUri(uri).setPosition(start).build(),
                ).also {
                    input = it
                    it.open()
                }
            }
            val servedStream = if (isAlternateAudio && session.method == Method.GET) {
                checkNotNull(audio).selectAudio(checkNotNull(audioNumber)).wrap(
                    stream,
                    start,
                )
            } else {
                stream
            }
            val response = if (length == C.LENGTH_UNSET.toLong()) {
                newChunkedResponse(
                    status,
                    mimeType,
                    servedStream,
                )
            } else {
                newFixedLengthResponse(
                    status,
                    mimeType,
                    servedStream,
                    length,
                )
            }
            response.apply {
                addHeader(
                    "Accept-Ranges",
                    if (total >= 0) "bytes" else "none",
                )
                addHeader(
                    "Access-Control-Allow-Origin",
                    "*",
                )
                addHeader(
                    "Cache-Control",
                    "no-store",
                )
                if (range !=
                    null
                ) {
                    addHeader(
                        "Content-Range",
                        "bytes ${range.first}-${range.last}/$total",
                    )
                }
            }
        } catch (_: IOException) {
            input?.close()
            error(Response.Status.NOT_FOUND)
        } catch (_: SecurityException) {
            input?.close()
            error(Response.Status.FORBIDDEN)
        } catch (_: IllegalArgumentException) {
            input?.close()
            error(Response.Status.BAD_REQUEST)
        }
    }

    private companion object {
        const val MAX_SUBTITLE_BYTES = 4 * 1024 * 1024
    }

    private fun error(status: Response.Status): Response = newFixedLengthResponse(
        status,
        MIME_PLAINTEXT,
        "",
    )
}

/** RFC 9110 single byte ranges, including open-ended and suffix ranges. */
private fun byteRange(header: String, size: Long): LongRange? {
    if (size <= 0 || !header.startsWith("bytes=")) return null
    val parts = header.removePrefix("bytes=").split('-')
    if (parts.size != 2 || parts.any { part -> part.any { it !in '0'..'9' } }) return null
    if (parts[0].isEmpty()) {
        val suffix = parts[1].toLongOrNull()?.takeIf { it > 0 } ?: return null
        return (size - suffix.coerceAtMost(size))..(size - 1)
    }
    val start = parts[0].toLongOrNull()?.takeIf { it in 0 until size } ?: return null
    val end = if (parts[1].isEmpty()) size - 1 else parts[1].toLongOrNull() ?: return null
    if (end < start) return null
    return start..end.coerceAtMost(size - 1)
}
