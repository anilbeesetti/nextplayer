package dev.anilbeesetti.nextplayer.feature.player.cast

import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dev.anilbeesetti.cast.CastIdleReason
import dev.anilbeesetti.cast.CastMedia
import dev.anilbeesetti.cast.CastMediaStatus
import dev.anilbeesetti.cast.CastPlaybackState
import dev.anilbeesetti.cast.CastReceiverVolume
import dev.anilbeesetti.cast.CastSession
import dev.anilbeesetti.cast.CastTrack
import dev.anilbeesetti.cast.CastTrackType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@UnstableApi
internal class DirectCastPlayer(
    private val mediaItem: MediaItem,
    fallbackDuration: Long,
    startPosition: Long,
    private val channel: CastSession,
    private val scope: CoroutineScope,
    startPlaying: Boolean,
    private val castMedia: CastMedia? = null,
    private val localAudioTracks: List<MatroskaTracks.Track> = emptyList(),
    private val audioUrl: (Long) -> String = { error("No local audio tracks") },
    initialChoices: CastTrackChoices? = null,
    private val onFailure: (Exception) -> Unit,
) : SimpleBasePlayer(Looper.getMainLooper()) {
    private val uid = Any()
    private var playbackState = Player.STATE_BUFFERING
    private var playing = startPlaying
    private var position = startPosition
    private var updatedAt = SystemClock.elapsedRealtime()
    private var duration = fallbackDuration
    private var replayPosition: Long? = null
    private var released = false
    private var receiverVolume = channel.receiverVolume
    private val commandDispatcher = Dispatchers.IO.limitedParallelism(1)

    private var receiverTracks = emptyList<CastTrack>()
    private var activeIds = castMedia?.activeSubtitleIds.orEmpty()
    private var requestedIds: Set<Long>? = null
    private var trackRequestTime = 0L
    private var selectedAudio = localAudioTracks.firstOrNull {
        it.number ==
            initialChoices?.audioNumber
    }
    private var pendingAudio: MatroskaTracks.Track? = null
    private var choicesAfterLoad = initialChoices?.nativeTracks.orEmpty()
    private var choicesToRestore = emptyMap<CastTrackType, List<CastTrack>>()

    private val useLocalAudio: Boolean
        get() = localAudioTracks.size > 1 && (
            selectedAudio != null || receiverTracks.count { it.type == CastTrackType.AUDIO } <
                localAudioTracks.size
            )

    fun updateReceiverVolume(volume: CastReceiverVolume?) {
        if (released || receiverVolume == volume) return
        receiverVolume = volume
        invalidateState()
    }

    fun update(status: CastMediaStatus) {
        if (status.loadedMediaUrl != null) {
            if (pendingAudio?.let { audioUrl(it.number) } == status.loadedMediaUrl) {
                selectedAudio = pendingAudio
                pendingAudio = null
            }
            choicesToRestore = choicesAfterLoad
            choicesAfterLoad = emptyMap()
            receiverTracks = emptyList()
            requestedIds = null
            activeIds = castMedia?.activeSubtitleIds.orEmpty()
        }
        status.tracks?.let { receiverTracks = it }
        status.activeTrackIds?.let {
            activeIds = it
            if (it == requestedIds) requestedIds = null
        }
        status.positionMs?.let { position = it }
        status.durationMs?.let { duration = it }
        if (status.idleReason == CastIdleReason.FINISHED) {
            if (playbackState != Player.STATE_ENDED) replayPosition = null
            if (duration >= 0) position = replayPosition ?: duration
        }
        updatedAt = SystemClock.elapsedRealtime()
        playing =
            status.state == CastPlaybackState.PLAYING ||
            (
                status.state in setOf(
                    CastPlaybackState.BUFFERING,
                    CastPlaybackState.LOADING,
                ) &&
                    playing
                )
        playbackState = when (status.state) {
            CastPlaybackState.BUFFERING, CastPlaybackState.LOADING -> Player.STATE_BUFFERING

            CastPlaybackState.IDLE -> if (status.idleReason ==
                CastIdleReason.FINISHED
            ) {
                Player.STATE_ENDED
            } else {
                Player.STATE_IDLE
            }

            else -> Player.STATE_READY
        }
        if (status.idleReason == CastIdleReason.ERROR) {
            onFailure(java.io.IOException("The receiver rejected the video"))
            return
        }
        if (status.tracks != null && playbackState != Player.STATE_ENDED) restoreTrackChoices()
        invalidateState()
    }

    override fun getState(): State {
        val base = position
        val time = updatedAt
        val advancing = playing && playbackState == Player.STATE_READY
        val bound = duration.takeIf { it >= 0 } ?: Long.MAX_VALUE
        val tracks = castTracks()
        val commands = if (pendingAudio != null) {
            LOADING_COMMANDS
        } else if (tracks.groups.isNotEmpty() &&
            playbackState in setOf(
                Player.STATE_BUFFERING,
                Player.STATE_READY,
            )
        ) {
            TRACK_COMMANDS
        } else {
            COMMANDS
        }
        val volume = receiverVolume
        val availableCommands = if (volume == null) {
            commands
        } else {
            commands.buildUpon().addAll(VOLUME_COMMANDS).build()
        }
        return State.Builder()
            .setAvailableCommands(availableCommands)
            .setDeviceInfo(if (volume == null) DEVICE else VOLUME_DEVICE)
            .setDeviceVolume(volume?.level ?: 0)
            .setIsDeviceMuted(volume?.muted ?: false)
            .setPlaylist(
                listOf(
                    MediaItemData.Builder(uid).setMediaItem(mediaItem).setIsSeekable(true)
                        .setTracks(tracks)
                        .setDurationUs(
                            if (duration >=
                                0
                            ) {
                                duration * 1000
                            } else {
                                C.TIME_UNSET
                            },
                        ).build(),
                ),
            )
            .setCurrentMediaItemIndex(0)
            .setContentPositionMs {
                (
                    base +
                        if (advancing) SystemClock.elapsedRealtime() - time else 0
                    ).coerceAtMost(bound)
            }
            .setPlaybackState(playbackState)
            .setPlayWhenReady(
                playing,
                Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE,
            )
            .build()
    }

    override fun handleSetDeviceVolume(deviceVolume: Int, flags: Int): ListenableFuture<*> =
        send { setReceiverVolume(deviceVolume) }

    override fun handleIncreaseDeviceVolume(flags: Int): ListenableFuture<*> =
        send { adjustReceiverVolume(VOLUME_STEP) }

    override fun handleDecreaseDeviceVolume(flags: Int): ListenableFuture<*> =
        send { adjustReceiverVolume(-VOLUME_STEP) }

    override fun handleSetDeviceMuted(muted: Boolean, flags: Int): ListenableFuture<*> =
        send { setReceiverMuted(muted) }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady && playbackState == Player.STATE_ENDED) {
            val requestedPosition = replayPosition ?: 0L
            playing = true
            val media = loadedCastMedia()
            choicesAfterLoad = trackChoices().nativeTracks
            return send {
                if (media == null) {
                    replay(requestedPosition)
                } else {
                    replaceMedia(
                        media,
                        requestedPosition,
                        autoplay = true,
                    )
                }
            }
        }
        position = currentPosition
        updatedAt = SystemClock.elapsedRealtime()
        playing = playWhenReady
        return send { if (playWhenReady) play() else pause() }
    }

    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int,
    ): ListenableFuture<*> {
        position = positionMs.coerceAtLeast(0)
        updatedAt = SystemClock.elapsedRealtime()
        val requestedPosition = position
        if (playbackState == Player.STATE_ENDED) {
            replayPosition = requestedPosition
            invalidateState()
            return Futures.immediateVoidFuture()
        }
        return send { seekTo(requestedPosition) }
    }

    private fun castTracks(): Tracks {
        val sidecars = castMedia?.subtitles.orEmpty().filter { sidecar ->
            receiverTracks.none { it.id == sidecar.id }
        }.map {
            CastTrack(
                it.id,
                CastTrackType.TEXT,
                it.name,
                it.language,
            )
        }
        val remote = (receiverTracks + sidecars).mapNotNull { track ->
            if (track.type == CastTrackType.VIDEO ||
                (track.type == CastTrackType.AUDIO && useLocalAudio)
            ) {
                return@mapNotNull null
            }
            trackGroup(
                id = track.id.toString(),
                name = track.name,
                language = track.language,
                mime = if (track.type ==
                    CastTrackType.TEXT
                ) {
                    MimeTypes.TEXT_VTT
                } else {
                    MimeTypes.AUDIO_UNKNOWN
                },
                selected = track.id in activeIds,
            )
        }
        val local = if (useLocalAudio) {
            val selected = selectedAudio ?: localAudioTracks.first()
            localAudioTracks.map {
                trackGroup(
                    "local:${it.number}",
                    it.name,
                    it.language,
                    MimeTypes.AUDIO_UNKNOWN,
                    it == selected,
                )
            }
        } else {
            emptyList()
        }
        return Tracks(remote + local)
    }

    private fun trackGroup(
        id: String,
        name: String?,
        language: String?,
        mime: String,
        selected: Boolean,
    ): Tracks.Group = Tracks.Group(
        TrackGroup(
            id,
            Format.Builder().setLabel(name).setLanguage(language).setSampleMimeType(mime).build(),
        ),
        false,
        intArrayOf(C.FORMAT_HANDLED),
        booleanArrayOf(selected),
    )

    override fun handleSetTrackSelectionParameters(
        parameters: TrackSelectionParameters,
    ): ListenableFuture<*> {
        val groups = currentTracks.groups
        val previous = desiredTrackIds()
        val next = previous.toMutableSet()
        val audio = parameters.overrides.values.firstOrNull { it.type == C.TRACK_TYPE_AUDIO }
        val local = localAudioTracks.firstOrNull {
            "local:${it.number}" ==
                audio?.mediaTrackGroup?.id
        }
        for (type in listOf(
            C.TRACK_TYPE_AUDIO,
            C.TRACK_TYPE_TEXT,
        )) {
            val group = parameters.overrides.values.firstOrNull { it.type == type }
            val tracks = groups.filter { it.type == type }
            val id = group?.mediaTrackGroup?.id?.toLongOrNull()
            if (type in parameters.disabledTrackTypes ||
                (id != null && tracks.any { it.mediaTrackGroup == group.mediaTrackGroup })
            ) {
                val nativeType = if (type ==
                    C.TRACK_TYPE_TEXT
                ) {
                    CastTrackType.TEXT
                } else {
                    CastTrackType.AUDIO
                }
                choicesToRestore = choicesToRestore - nativeType
                next.removeAll(tracks.mapNotNull { it.mediaTrackGroup.id.toLongOrNull() }.toSet())
                if (id != null && type !in parameters.disabledTrackTypes &&
                    group.trackIndices.isNotEmpty()
                ) {
                    next.add(id)
                }
            }
        }
        val shouldSelectAudio = C.TRACK_TYPE_AUDIO !in parameters.disabledTrackTypes &&
            audio?.trackIndices?.isNotEmpty() == true
        if (useLocalAudio && local != null && shouldSelectAudio &&
            local != (selectedAudio ?: localAudioTracks.firstOrNull())
        ) {
            val media = loadedCastMedia(
                local,
                next,
            ) ?: return Futures.immediateVoidFuture()
            val position = currentPosition
            val autoplay = playWhenReady
            pendingAudio = local
            choicesAfterLoad = trackChoices(next).nativeTracks - CastTrackType.AUDIO
            invalidateState()
            return send {
                replaceMedia(
                    media,
                    position,
                    autoplay,
                    onRejected = {
                        scope.launch {
                            if (!released) {
                                pendingAudio = null
                                choicesAfterLoad = emptyMap()
                                invalidateState()
                            }
                        }
                    },
                )
            }
        }
        return sendTrackChoices(next)
    }

    fun trackChoices(): CastTrackChoices = trackChoices(desiredTrackIds())

    private fun trackChoices(ids: Set<Long>): CastTrackChoices {
        val sidecars = castMedia?.subtitles.orEmpty().map { it.id }.toSet()
        val selectedSidecars = ids.intersect(sidecars)
        val native = receiverTracks.filter { it.id !in sidecars }.groupBy(CastTrack::type)
        val selectedNative = native.mapValues { (_, tracks) -> tracks.filter { it.id in ids } }
            .filter { (type, tracks) ->
                when (type) {
                    CastTrackType.AUDIO -> !useLocalAudio && tracks.isNotEmpty()
                    CastTrackType.TEXT -> selectedSidecars.isEmpty()
                    CastTrackType.VIDEO -> false
                }
            }
        return CastTrackChoices(
            selectedAudio?.number,
            selectedSidecars,
            selectedNative,
        )
    }

    private fun restoreTrackChoices() {
        if (choicesToRestore.isEmpty()) return
        val next = desiredTrackIds().toMutableSet()
        val available = receiverTracks.groupBy(CastTrack::type)
        val restored = mutableSetOf<CastTrackType>()
        for ((type, choices) in choicesToRestore) {
            val tracks = available[type] ?: continue
            val matches = choices.mapNotNull { choice ->
                val candidates = tracks.filter {
                    it.name == choice.name && it.language == choice.language
                }
                candidates.firstOrNull { it.id == choice.id } ?: candidates.singleOrNull()
            }
            if (matches.size == choices.size) {
                next.removeAll(tracks.map(CastTrack::id).toSet())
                next.addAll(matches.map(CastTrack::id))
                restored.add(type)
            }
        }
        choicesToRestore = choicesToRestore - restored
        sendTrackChoices(next)
    }

    private fun sendTrackChoices(ids: Set<Long>): ListenableFuture<*> {
        if (ids == desiredTrackIds()) return Futures.immediateVoidFuture()
        requestedIds = ids
        trackRequestTime = SystemClock.elapsedRealtime()
        return send {
            setActiveTracks(ids) {
                scope.launch {
                    if (requestedIds === ids) requestedIds = null
                }
            }
        }
    }

    private fun desiredTrackIds(): Set<Long> =
        requestedIds?.takeIf { SystemClock.elapsedRealtime() - trackRequestTime < 5_000 }
            ?: activeIds

    private fun loadedCastMedia(
        audio: MatroskaTracks.Track? = selectedAudio,
        activeTracks: Set<Long> = desiredTrackIds(),
    ): CastMedia? = castMedia?.let { media ->
        media.copy(
            url = audio?.let { audioUrl(it.number) } ?: media.url,
            activeSubtitleIds = media.subtitles.map { it.id }.filter { it in activeTracks }.toSet(),
        )
    }

    override fun handleStop(): ListenableFuture<*> = send { stop() }

    override fun handleRelease(): ListenableFuture<*> {
        released = true
        return Futures.immediateVoidFuture()
    }

    private fun send(command: CastSession.() -> Unit): ListenableFuture<*> {
        scope.launch {
            try {
                if (!released) {
                    withContext(commandDispatcher) { command(channel) }
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (!released) onFailure(error)
            }
        }
        return Futures.immediateVoidFuture()
    }

    companion object {
        private const val VOLUME_STEP = 5
        private val VOLUME_COMMANDS = Player.Commands.Builder().addAll(
            Player.COMMAND_GET_DEVICE_VOLUME,
            Player.COMMAND_SET_DEVICE_VOLUME_WITH_FLAGS,
            Player.COMMAND_ADJUST_DEVICE_VOLUME_WITH_FLAGS,
        ).build()
        private val VOLUME_DEVICE = DeviceInfo.Builder(DeviceInfo.PLAYBACK_TYPE_REMOTE)
            .setMaxVolume(100)
            .build()
        private val DEVICE = DeviceInfo.Builder(DeviceInfo.PLAYBACK_TYPE_REMOTE).build()
        private val COMMANDS = Player.Commands.Builder().addAll(
            Player.COMMAND_PLAY_PAUSE,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_TIMELINE,
            Player.COMMAND_GET_METADATA,
            Player.COMMAND_GET_TRACKS,
            Player.COMMAND_STOP,
            Player.COMMAND_RELEASE,
        ).build()
        private val LOADING_COMMANDS = Player.Commands.Builder().addAll(COMMANDS)
            .remove(Player.COMMAND_PLAY_PAUSE)
            .remove(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
            .build()
        private val TRACK_COMMANDS = Player.Commands.Builder().addAll(COMMANDS)
            .add(Player.COMMAND_SET_TRACK_SELECTION_PARAMETERS).build()
    }
}

internal data class CastTrackChoices(
    val audioNumber: Long?,
    val subtitleIds: Set<Long>,
    val nativeTracks: Map<CastTrackType, List<CastTrack>>,
)
