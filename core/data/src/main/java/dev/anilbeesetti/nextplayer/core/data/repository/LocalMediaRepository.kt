package dev.anilbeesetti.nextplayer.core.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import dev.anilbeesetti.nextplayer.core.common.Utils
import dev.anilbeesetti.nextplayer.core.common.extensions.mapAsync
import dev.anilbeesetti.nextplayer.core.data.mappers.toAudioStreamInfo
import dev.anilbeesetti.nextplayer.core.data.mappers.toFolder
import dev.anilbeesetti.nextplayer.core.data.mappers.toSubtitleStreamInfo
import dev.anilbeesetti.nextplayer.core.data.mappers.toVideo
import dev.anilbeesetti.nextplayer.core.data.mappers.toVideoState
import dev.anilbeesetti.nextplayer.core.data.mappers.toVideoStreamInfo
import dev.anilbeesetti.nextplayer.core.data.models.VideoState
import dev.anilbeesetti.nextplayer.core.database.converter.UriListConverter
import dev.anilbeesetti.nextplayer.core.database.dao.MediumStateDao
import dev.anilbeesetti.nextplayer.core.database.entities.MediumStateEntity
import dev.anilbeesetti.nextplayer.core.datastore.datasource.AppPreferencesDataSource
import dev.anilbeesetti.nextplayer.core.media.network.NetworkUri
import dev.anilbeesetti.nextplayer.core.media.services.MediaService
import dev.anilbeesetti.nextplayer.core.media.services.MediaVideo
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaInfo
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.VideoDecoderPreference
import io.github.anilbeesetti.nextlib.mediainfo.MediaInfoBuilder
import java.util.Date
import kotlin.math.absoluteValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory

@Factory
class LocalMediaRepository(
    private val mediumStateDao: MediumStateDao,
    private val mediaService: MediaService,
    private val appPreferencesDataSource: AppPreferencesDataSource,
    private val context: Context,
) : MediaRepository {

    override fun observeFolders(folderPath: String?): Flow<List<Folder>> =
        mediaService.observeFolders(folderPath = folderPath).map { mediaFolders ->
            mediaFolders.map { it.toFolder() }
        }

    override fun observeVideos(folderPath: String?): Flow<List<Video>> =
        observeVideoDetails(mediaService.observeVideos(folderPath))

    override fun observePickerVideos(folderPath: String?): Flow<List<Video>> =
        observeVideoDetails(mediaService.observePickerVideos(folderPath))

    private fun observeVideoDetails(videos: Flow<List<MediaVideo>>): Flow<List<Video>> = combine(
        videos,
        mediumStateDao.getAll(),
    ) {
            mediaVideos,
            mediumStates,
        ->
        val statesMap = mediumStates.associateBy { it.uriString }
        mediaVideos.map { mediaVideo ->
            val mediaState = statesMap[mediaVideo.uri.toString()]
            mediaVideo.toVideo(mediaState = mediaState)
        }
    }

    override suspend fun fetchFolders(folderPath: String?): List<Folder> =
        mediaService.fetchFolders(folderPath = folderPath).map { it.toFolder() }

    override suspend fun fetchVideos(folderPath: String?): List<Video> =
        mediaService.fetchVideos(folderPath = folderPath).mapAsync { mediaVideo ->
            val mediaState = mediumStateDao.get(mediaVideo.uri.toString())
            mediaVideo.toVideo(mediaState = mediaState)
        }

    override fun observePlaybackHistory(): Flow<List<Video>> = combine(
        mediaService.observeVideos(),
        mediumStateDao.getAll(),
        mediaService.observeTrashedVideoUris(),
    ) {
            mediaVideos,
            mediumStates,
            trashedUris,
        ->
        val videosByUri = mediaVideos.associateBy { it.uri.toString() }
        val trashedUriStrings = trashedUris.mapTo(
            hashSetOf(),
            Uri::toString,
        )
        mediumStates
            .filter {
                it.lastPlayedTime != null &&
                    it.uriString !in trashedUriStrings &&
                    !it.uriString.toUri().isVaultUri()
            }
            .sortedByDescending { it.lastPlayedTime }
            .map { state ->
                videosByUri[state.uriString]?.toVideo(mediaState = state)
                    ?: state.toHistoryVideo()
            }
    }.flowOn(Dispatchers.Default)

    override fun observeLikedVideos(): Flow<List<Video>> = combine(
        mediaService.observeVideos(),
        mediumStateDao.getLiked(),
    ) { videos, states ->
        val likedByUri = states.associateBy { it.uriString }
        videos.mapNotNull { video ->
            likedByUri[video.uri.toString()]?.let { video.toVideo(mediaState = it) }
        }
    }.flowOn(Dispatchers.Default)

    override fun observeLibraryVideoLikes(): Flow<Map<String, Boolean>> = combine(
        mediaService.observeVideoUris().catch {
            // A session opened through a picker can have access to a video but not the index.
            emit(emptySet())
        },
        mediumStateDao.getLiked().map { states ->
            states.mapTo(hashSetOf()) { it.uriString }
        }.distinctUntilChanged(),
    ) { uris, likedUris ->
        uris.associateWith { it in likedUris }
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    override fun observeVideoLiked(uri: String): Flow<Boolean> = mediumStateDao.getAsFlow(uri)
        .map { it?.likedAt != null }
        .distinctUntilChanged()

    override suspend fun setVideosLiked(uris: Set<String>, liked: Boolean) {
        mediumStateDao.setVideosLiked(
            uris = uris,
            likedAt = if (liked) System.currentTimeMillis() else null,
        )
    }

    override fun observeTrashVideos(): Flow<List<Video>> =
        mediaService.observeTrashVideos().map { videos -> videos.map { it.toVideo() } }

    override suspend fun getVideoByUri(uri: String): Video? = coroutineScope {
        val mediaVideoDeferred = async { mediaService.findVideo(uri.toUri()) }
        val mediaStateDeferred = async { mediumStateDao.get(uri = uri) }

        val mediaVideo = mediaVideoDeferred.await() ?: return@coroutineScope null
        val mediaState = mediaStateDeferred.await()

        return@coroutineScope mediaVideo.toVideo(mediaState = mediaState)
    }

    override suspend fun getVideoState(uri: String): VideoState? =
        mediumStateDao.get(uri = uri)?.toVideoState()

    override suspend fun getMediaInfo(uri: String): MediaInfo? = withContext(Dispatchers.IO) {
        val video = getVideoByUri(uri = uri) ?: return@withContext null
        val mediaInfo = runCatching {
            MediaInfoBuilder().from(
                context = context,
                uri = uri.toUri(),
            ).build()
        }.getOrNull()
        val result = MediaInfo(
            video = video.copy(format = mediaInfo?.format),
            videoStream = mediaInfo?.videoStream?.toVideoStreamInfo(),
            audioStreams = mediaInfo?.audioStreams?.map { it.toAudioStreamInfo() } ?: emptyList(),
            subtitleStreams =
                mediaInfo?.subtitleStreams?.map { it.toSubtitleStreamInfo() } ?: emptyList(),
        )
        mediaInfo?.release()
        return@withContext result
    }

    override suspend fun removeFromPlaybackHistory(uris: List<String>) {
        mediumStateDao.clearLastPlayedTimes(uris = uris)
    }

    override suspend fun clearPlaybackHistory() {
        mediumStateDao.clearPlaybackHistory()
    }

    override suspend fun updateMediumLastPlayedTime(
        uri: String,
        lastPlayedTime: Long,
        duration: Long?,
    ) {
        val preferences = appPreferencesDataSource.preferences.first()
        val mediaUri = uri.toUri()
        val recordHistory = !preferences.isHistoryPaused &&
            !mediaUri.isVaultUri() &&
            !mediaService.isTrashedMedia(mediaUri) &&
            (
                preferences.includeNetworkWatchHistory ||
                    !NetworkUri.isNetworkUri(uri = mediaUri) ||
                    NetworkUri.connectionIdOf(uri = mediaUri) == null
                )
        mediumStateDao.update(uri = uri) { state ->
            state.copy(
                lastPlayedTime = if (recordHistory) lastPlayedTime else state.lastPlayedTime,
                duration = duration ?: state.duration,
            )
        }
    }

    override suspend fun updateMediumPosition(uri: String, position: Long) {
        mediumStateDao.update(uri = uri) { it.copy(playbackPosition = position) }
    }

    override suspend fun updateMediumVideoDecoder(uri: String, decoder: VideoDecoderPreference?) {
        mediumStateDao.update(uri = uri) { it.copy(videoDecoder = decoder?.name) }
    }

    override suspend fun updateMediumAudioTrack(uri: String, audioTrackIndex: Int) {
        mediumStateDao.update(uri = uri) { it.copy(audioTrackIndex = audioTrackIndex) }
    }

    override suspend fun updateMediumSubtitleTrack(uri: String, subtitleTrackIndex: Int) {
        mediumStateDao.update(uri = uri) { it.copy(subtitleTrackIndex = subtitleTrackIndex) }
    }

    override suspend fun updateMediumZoom(uri: String, zoom: Float) {
        mediumStateDao.update(uri = uri) { it.copy(videoScale = zoom) }
    }

    override suspend fun addExternalAudioToMedium(uri: String, audioUri: Uri) {
        mediumStateDao.update(uri = uri) { state ->
            val audio = UriListConverter.fromStringToList(state.externalAudio)
            state.copy(
                externalAudio = UriListConverter.fromListToString(
                    (audio + audioUri).distinct(),
                ),
            )
        }
    }

    override suspend fun addExternalSubtitleToMedium(uri: String, subtitleUri: Uri) {
        mediumStateDao.update(uri = uri) { state ->
            val subtitles = UriListConverter.fromStringToList(state.externalSubs)
            state.copy(
                externalSubs = UriListConverter.fromListToString(
                    (subtitles + subtitleUri).distinct(),
                ),
            )
        }
    }

    override suspend fun updateSubtitleDelay(uri: String, delay: Long) {
        mediumStateDao.update(uri = uri) { it.copy(subtitleDelayMilliseconds = delay) }
    }

    override suspend fun updateSubtitleSpeed(uri: String, speed: Float) {
        mediumStateDao.update(uri = uri) { it.copy(subtitleSpeed = speed) }
    }

    private fun Uri.isVaultUri(): Boolean {
        if (scheme != "content" || authority != "${context.packageName}.fileprovider") return false
        val segments = pathSegments
        val root = segments.firstOrNull()
        return root == "vault" ||
            (
                segments.getOrNull(index = 1) == "vault" &&
                    (root == "external_files_path" || root == "files_path")
                )
    }
}

private fun MediumStateEntity.toHistoryVideo(): Video {
    val uri = uriString.toUri()
    val name = uri.lastPathSegment?.substringAfterLast(delimiter = '/')
        ?: uri.host
        ?: uriString
    return Video(
        id = uriString.hashCode().toLong().absoluteValue,
        path = uriString,
        uriString = uriString,
        nameWithExtension = name,
        duration = duration ?: 0,
        width = 0,
        height = 0,
        size = 0,
        formattedDuration = duration?.let(block = Utils::formatDurationMillis).orEmpty(),
        playbackPosition = playbackPosition,
        lastPlayedAt = lastPlayedTime?.let(block = ::Date),
    )
}
