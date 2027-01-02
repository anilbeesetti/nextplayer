package dev.anilbeesetti.nextplayer.feature.player

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.core.util.Consumer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dev.anilbeesetti.nextplayer.core.common.extensions.getFilenameFromContentUri
import dev.anilbeesetti.nextplayer.core.common.extensions.getInitialDirectoryUri
import dev.anilbeesetti.nextplayer.core.common.extensions.getMediaContentUri
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.common.navigation.ColorOsPredictiveBack
import dev.anilbeesetti.nextplayer.core.common.service.registerForSuspendActivityResult
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.domain.GetSavedPlaylistPlaybackUseCase
import dev.anilbeesetti.nextplayer.core.media.services.LocalMediaOperationsService
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import dev.anilbeesetti.nextplayer.core.ui.components.RenameDialog
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.extensions.OpenDocumentAtInitialUri
import dev.anilbeesetti.nextplayer.feature.player.extensions.setIsScrubbingModeEnabled
import dev.anilbeesetti.nextplayer.feature.player.extensions.uriToSubtitleConfiguration
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.EXTRA_WATCH_VIDEO
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackPresentation
import dev.anilbeesetti.nextplayer.feature.player.service.PlayerService
import dev.anilbeesetti.nextplayer.feature.player.service.addAudioTrack
import dev.anilbeesetti.nextplayer.feature.player.service.addSubtitleTrack
import dev.anilbeesetti.nextplayer.feature.player.service.decoderServiceState
import dev.anilbeesetti.nextplayer.feature.player.service.expandedPlaybackIntent
import dev.anilbeesetti.nextplayer.feature.player.service.resolveResumePrompt
import dev.anilbeesetti.nextplayer.feature.player.service.resumePrompt
import dev.anilbeesetti.nextplayer.feature.player.service.retainPlaybackUriPermissions
import dev.anilbeesetti.nextplayer.feature.player.service.setAudioDecoderMode
import dev.anilbeesetti.nextplayer.feature.player.service.setDolbyVisionConversion
import dev.anilbeesetti.nextplayer.feature.player.service.setHdrEnabled
import dev.anilbeesetti.nextplayer.feature.player.service.setPlaybackDisplay
import dev.anilbeesetti.nextplayer.feature.player.service.setVideoDecoderMode
import dev.anilbeesetti.nextplayer.feature.player.service.startBackgroundPlayback
import dev.anilbeesetti.nextplayer.feature.player.service.stopPlayerSession
import dev.anilbeesetti.nextplayer.feature.player.service.tryDecoderFallback
import dev.anilbeesetti.nextplayer.feature.player.state.rememberMediaController
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaybackDisplay
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.LocalPlayerLayoutEditorPreferences
import dev.anilbeesetti.nextplayer.feature.player.utils.PlayerApi
import dev.anilbeesetti.nextplayer.feature.player.utils.PlaylistPlaybackContract
import dev.anilbeesetti.nextplayer.feature.player.utils.VideoRename
import dev.anilbeesetti.nextplayer.feature.player.utils.isMediaStoreVideo
import dev.anilbeesetti.nextplayer.feature.player.utils.toMediaQueue
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf

internal fun shouldResumeExistingPlayback(
    returningFromBackground: Boolean,
    isRequestedUriCurrent: Boolean,
    hasExplicitPlaylist: Boolean,
    hasNextMediaItem: Boolean,
): Boolean = returningFromBackground ||
    (isRequestedUriCurrent && !hasExplicitPlaylist && hasNextMediaItem)

@SuppressLint("UnsafeOptInUsageError")
class PlayerActivity : AppCompatActivity() {

    private val getSavedPlaylistPlayback: GetSavedPlaylistPlaybackUseCase by inject()
    private val preferencesRepository: PreferencesRepository by inject()
    private val mediaOperations by lazy { LocalMediaOperationsService(applicationContext) }

    private val viewModel: PlayerViewModel by viewModel { parametersOf(playerOutput()) }
    val playerPreferences get() = viewModel.state.value.playerPreferences

    private val onWindowAttributesChangedListener =
        CopyOnWriteArrayList<Consumer<WindowManager.LayoutParams?>>()

    private var isPlaybackFinished = false
    private var hasPlaybackStarted = false
    private var playbackFailed = false
    private var lastDuration = C.TIME_UNSET
    private var lastPosition = C.TIME_UNSET
    private var lastMediaUri: Uri? = null
    private var lastDecoder: DecoderMode? = null
    private var playInBackground: Boolean = false
    private var isIntentNew: Boolean = true
    private val notificationBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = navigateBack()
    }
    private var backgroundLaunchAccepted = false
    private var handedOff = false
    private var pendingControlsIntent: Intent? = null
    private var activityCreated = false
    private var backgroundControllerFuture: ListenableFuture<MediaController>? = null

    private var mediaController by mutableStateOf<MediaController?>(null)
    private var playerApi by mutableStateOf(PlayerApi(Intent()))
    private var isPlaybackRequestPending by mutableStateOf(false)
    private var playbackRequestJob: Job? = null
    private var renameJob: Job? = null
    private var videoToRename by mutableStateOf<VideoRename?>(null)
    private var pendingGrantItems: List<MediaItem> = emptyList()
    private val playbackStateListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            intent.data = mediaItem?.localConfiguration?.uri
            isPlaybackFinished = false
            playbackFailed = false
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateKeepScreenOnFlag()
        }

        override fun onPlayerError(error: PlaybackException) {
            playbackFailed = true
            if (playerApi.suppressErrorMessage) {
                val controller = mediaController ?: return
                if (controller.hasNextMediaItem()) {
                    controller.seekToNextMediaItem()
                    controller.prepare()
                } else {
                    finishAndStopPlayerSession()
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                hasPlaybackStarted = true
                if (pendingGrantItems.isNotEmpty()) {
                    runCatching {
                        retainPlaybackUriPermissions(
                            intent,
                            pendingGrantItems,
                        )
                    }
                        .onSuccess { pendingGrantItems = emptyList() }
                        .onFailure {
                            Log.w(
                                "PlayerActivity",
                                "Unable to retain playback URI permissions",
                                it,
                            )
                        }
                }
            }
            if (playbackState == Player.STATE_ENDED &&
                mediaController?.deviceInfo?.playbackType != DeviceInfo.PLAYBACK_TYPE_REMOTE
            ) {
                isPlaybackFinished = mediaController?.playbackState == Player.STATE_ENDED
                finishAndStopPlayerSession()
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                mediaController?.repeatMode == Player.REPEAT_MODE_OFF
            ) {
                isPlaybackFinished = true
                finishAndStopPlayerSession()
            }
        }
    }

    private val audioFileSuspendLauncher =
        registerForSuspendActivityResult(contract = OpenDocumentAtInitialUri())

    private val subtitleFileSuspendLauncher =
        registerForSuspendActivityResult(contract = OpenDocumentAtInitialUri())

    private val colorOsPredictiveBack = ColorOsPredictiveBack(this)

    internal var isLayoutStudioOpen = false
        set(value) {
            if (field == value) return
            field = value
            colorOsPredictiveBack.setInAppBackDestination(value)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        val request = PlayerApi(intent)
        if (request.launchInBackground) setTheme(R.style.NextPlayer_Background)
        super.onCreate(savedInstanceState)
        activityCreated = true
        playerApi = request
        if (request.launchInBackground && intent.data == null) {
            playbackFailed = true
            finish()
            return
        }
        isIntentNew = savedInstanceState?.getBoolean(
            "isIntentNew",
            true,
        ) ?: true
        isPlaybackRequestPending = isIntentNew && intent.data != null
        val openedFromNotification = savedInstanceState?.getBoolean("openedFromNotification")
            ?: intent.isNotificationLaunch()
        notificationBackCallback.isEnabled = openedFromNotification && callingActivity == null
        // Handle Back while the controls are still waiting for the media controller.
        onBackPressedDispatcher.addCallback(
            this,
            notificationBackCallback,
        )
        if (savedInstanceState == null && intent.data != null) finishPinnedPlayback()
        activePlayers.add(this)
        hasPlaybackStarted = savedInstanceState?.getBoolean("hasPlaybackStarted") ?: false
        playbackFailed = savedInstanceState?.getBoolean("playbackFailed") ?: false
        lastDuration = savedInstanceState?.getLong(
            "lastDuration",
            C.TIME_UNSET,
        ) ?: C.TIME_UNSET
        lastPosition = savedInstanceState?.getLong(
            "lastPosition",
            C.TIME_UNSET,
        ) ?: C.TIME_UNSET
        lastMediaUri = savedInstanceState?.getString("lastMediaUri")?.let(Uri::parse)
        lastDecoder = savedInstanceState?.getString("lastDecoder")?.let { name ->
            DecoderMode.entries.find { it.name == name }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        viewModel.output = playerOutput()
        playerApi = PlayerApi(intent)
        if (playerApi.launchInBackground) {
            connectBackgroundController()
            return
        }
        mediaOperations.initialize(activity = this)
        setContent {
            val playbackDisplay = rememberPlaybackDisplay()
            var sessionExtras by remember { mutableStateOf(Bundle.EMPTY) }
            val player = rememberMediaController(
                onBeforeRelease = ::onControllerStopped,
                onExtrasChanged = { extras ->
                    sessionExtras = extras
                    updateSessionExtras(extras)
                    if (PlaybackPresentation.from(extras).connection ==
                        PlaybackConnection.CONNECTING
                    ) {
                        openExpandedPlayback()
                    }
                },
            )
            LaunchedEffect(
                player,
                playbackDisplay,
            ) {
                if (player?.isConnected == true) player.setPlaybackDisplay(playbackDisplay.id)
            }
            LaunchedEffect(key1 = player) {
                if (player == null || !player.isConnected) return@LaunchedEffect
                mediaController = player
                sessionExtras = player.sessionExtras
                updateSessionExtras(sessionExtras)
                if (!playerApi.launchInBackground) player.addListener(playbackStateListener)
                updateKeepScreenOnFlag()
                startPlayback()
            }

            if (!playerApi.launchInBackground) {
                val preferences by preferencesRepository.applicationPreferences
                    .collectAsStateWithLifecycle()
                NextPlayerTheme(
                    darkTheme = true,
                    dynamicColor = preferences.useDynamicColors,
                    typographyStyle = preferences.typographyStyle,
                ) {
                    CompositionLocalProvider(
                        LocalPlayerLayoutEditorPreferences provides preferences,
                    ) {
                        MediaPlayerScreen(
                            viewModel = viewModel,
                            player = player,
                            api = playerApi,
                            isPlaybackRequestPending = isPlaybackRequestPending,
                            sessionExtras = sessionExtras,
                        )
                    }
                    videoToRename?.let { video ->
                        RenameDialog(
                            name = video.baseName,
                            onDismiss = { videoToRename = null },
                            onDone = { name ->
                                videoToRename = null
                                renameVideo(
                                    video,
                                    name,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    private fun connectBackgroundController() {
        val future = MediaController.Builder(
            applicationContext,
            SessionToken(
                applicationContext,
                ComponentName(
                    applicationContext,
                    PlayerService::class.java,
                ),
            ),
        ).buildAsync()
        backgroundControllerFuture = future
        lifecycleScope.launch {
            try {
                mediaController = future.await()
                startPlayback()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                playbackFailed = true
                finish()
            }
        }
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(
            isInMultiWindowMode,
            newConfig,
        )
        colorOsPredictiveBack.update()
    }

    override fun onDestroy() {
        backgroundControllerFuture?.let {
            MediaController.releaseFuture(it)
            mediaController = null
        }
        backgroundControllerFuture = null
        activePlayers.remove(this)
        super.onDestroy()
        // Finish first so an external caller receives its result before controls take focus.
        pendingControlsIntent?.let(applicationContext::startActivity)
        pendingControlsIntent = null
    }

    private fun updateSessionExtras(extras: Bundle) {
        viewModel.onAction(PlayerAction.UpdateDecoderServiceState(extras.decoderServiceState()))
        viewModel.onAction(PlayerAction.UpdateResumePrompt(extras.resumePrompt()))
    }

    private fun playerOutput() = PlayerViewModel.Output(
        navigateUp = ::navigateBack,
        selectSubtitle = ::selectSubtitle,
        selectAudio = ::selectAudio,
        playInBackground = {
            playInBackground = true
            finish()
        },
        setVideoDecoderMode = { mode ->
            lifecycleScope.launch { mediaController?.setVideoDecoderMode(mode = mode) }
        },
        setHdrEnabled = { enabled -> mediaController?.setHdrEnabled(enabled) },
        setDolbyVisionConversion = { enabled ->
            mediaController?.setDolbyVisionConversion(enabled)
        },
        setAudioDecoderMode = { mode ->
            lifecycleScope.launch { mediaController?.setAudioDecoderMode(mode = mode) }
        },
        tryDecoderFallback = { lifecycleScope.launch { mediaController?.tryDecoderFallback() } },
        requestRename = ::requestVideoRename,
        resolveResumePrompt = { id, startOver ->
            mediaController?.resolveResumePrompt(
                id,
                startOver,
            )
        },
    )

    private fun requestVideoRename() {
        if (renameJob?.isActive == true || videoToRename != null) return
        val uri = mediaController?.currentMediaItem?.localConfiguration?.uri
            ?.takeIf(Uri::isMediaStoreVideo) ?: return
        renameJob = lifecycleScope.launch {
            val fileName = withContext(Dispatchers.IO) { getFilenameFromContentUri(uri) }
            if (fileName.isNullOrBlank()) {
                showRenameError()
            } else {
                videoToRename = VideoRename(
                    uri,
                    fileName,
                )
            }
        }
    }

    private fun renameVideo(video: VideoRename, name: String) {
        val newName = video.withBaseName(name)
        if (newName == video.fileName) return
        renameJob = lifecycleScope.launch {
            val renamed = try {
                mediaOperations.renameMedia(
                    uri = video.uri,
                    to = newName,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            if (!renamed) {
                showRenameError()
                return@launch
            }
            val title = withContext(Dispatchers.IO) {
                getFilenameFromContentUri(video.uri)
            } ?: newName
            viewModel.onVideoRenamed(
                video.uri,
                title,
            )
        }
    }

    private fun showRenameError() {
        Toast.makeText(
            this,
            coreUiR.string.error_renaming_video,
            Toast.LENGTH_SHORT,
        ).show()
    }

    private suspend fun currentMediaDirectory(): Uri? {
        val uri = mediaController?.currentMediaItem?.localConfiguration?.uri ?: return null
        return withContext(Dispatchers.IO) { getInitialDirectoryUri(fileUri = uri) }
    }

    private fun selectSubtitle() {
        lifecycleScope.launch {
            val uri = subtitleFileSuspendLauncher.launch(
                OpenDocumentAtInitialUri.Input(
                    mimeTypes = arrayOf(
                        MimeTypes.APPLICATION_SUBRIP,
                        MimeTypes.APPLICATION_TTML,
                        MimeTypes.TEXT_VTT,
                        MimeTypes.TEXT_SSA,
                        MimeTypes.BASE_TYPE_APPLICATION + "/octet-stream",
                        MimeTypes.BASE_TYPE_TEXT + "/*",
                    ),
                    initialUri = currentMediaDirectory(),
                ),
            ) ?: return@launch
            val added = try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
                snapshotFlow { mediaController }.filterNotNull().first().addSubtitleTrack(uri = uri)
            } catch (_: SecurityException) {
                false
            }
            if (!added) {
                Toast.makeText(
                    this@PlayerActivity,
                    coreUiR.string.error_opening_subtitle,
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private fun selectAudio() {
        lifecycleScope.launch {
            val uri = audioFileSuspendLauncher.launch(
                OpenDocumentAtInitialUri.Input(
                    mimeTypes = arrayOf(
                        "audio/*",
                        "application/ogg",
                    ),
                    initialUri = currentMediaDirectory(),
                ),
            ) ?: return@launch
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
                val controller = snapshotFlow { mediaController }.filterNotNull().first()
                if (!controller.addAudioTrack(uri = uri)) {
                    Toast.makeText(
                        this@PlayerActivity,
                        coreUiR.string.error_opening_audio,
                        Toast.LENGTH_LONG,
                    ).show()
                }
            } catch (_: SecurityException) {
                Toast.makeText(
                    this@PlayerActivity,
                    coreUiR.string.error_opening_audio,
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private fun onControllerStopped() {
        playbackRequestJob?.cancel()
        mediaController?.run {
            lastDuration = duration
            lastPosition = currentPosition
            lastMediaUri = currentMediaItem?.localConfiguration?.uri
            lastDecoder = sessionExtras.decoderServiceState().videoMode
            viewModel.onAction(PlayerAction.UpdatePlayWhenReady(playWhenReady))
            removeListener(playbackStateListener)
            val shouldPlayInBackground =
                deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE ||
                    playInBackground || (playerApi.sticky ?: playerPreferences.autoBackgroundPlay)
            if (subtitleFileSuspendLauncher.isAwaitingResult ||
                audioFileSuspendLauncher.isAwaitingResult ||
                (
                    !shouldPlayInBackground &&
                        deviceInfo.playbackType != DeviceInfo.PLAYBACK_TYPE_REMOTE
                    )
            ) {
                pause()
            }
            if (isInPictureInPictureMode) {
                finish()
                if (!shouldPlayInBackground &&
                    deviceInfo.playbackType != DeviceInfo.PLAYBACK_TYPE_REMOTE
                ) {
                    stopPlayerSession()
                }
            }
        }
        mediaController = null
        updateKeepScreenOnFlag()
    }

    private fun startPlayback() {
        val controller = mediaController ?: return
        if (intent.getBooleanExtra(
                EXTRA_WATCH_VIDEO,
                false,
            )
        ) {
            if (!isIntentNew &&
                controller.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_LOCAL
            ) {
                if (controller.currentMediaItem == null ||
                    controller.playbackState == Player.STATE_ENDED
                ) {
                    finishAndStopPlayerSession()
                    return
                }
                controller.playWhenReady = viewModel.state.value.playWhenReady
            }
            isIntentNew = false
            intent.data = controller.currentMediaItem?.localConfiguration?.uri
            return
        }
        if (!isIntentNew &&
            controller.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE
        ) {
            return
        }
        if (!isIntentNew &&
            (controller.currentMediaItem == null || controller.playbackState == Player.STATE_ENDED)
        ) {
            // Completion can happen while the activity's playback listener is detached.
            isPlaybackFinished = true
            finishAndStopPlayerSession()
            return
        }
        val uri = intent.data ?: return

        val returningFromBackground = !isIntentNew
        val currentUri = controller.currentMediaItem?.localConfiguration?.uri
        val hasExplicitPlaylist =
            playerApi.isApiAccess || intent.hasExtra(PlayerApi.API_PLAYLIST) ||
                intent.hasExtra(PlaylistPlaybackContract.EXTRA_PLAYLIST_ID)
        if (shouldResumeExistingPlayback(
                returningFromBackground = returningFromBackground,
                isRequestedUriCurrent = currentUri.toString() == uri.toString(),
                hasExplicitPlaylist = hasExplicitPlaylist,
                hasNextMediaItem = controller.hasNextMediaItem(),
            )
        ) {
            controller.prepare()
            controller.playWhenReady = viewModel.state.value.playWhenReady
            isIntentNew = false
            isPlaybackRequestPending = false
            return
        }

        playbackRequestJob?.cancel()
        playbackRequestJob = lifecycleScope.launch {
            playVideo(
                uri = uri,
                intent = intent,
            )
        }
    }

    private suspend fun playVideo(uri: Uri, intent: Intent) = withContext(Dispatchers.Default) {
        val request = playerApi
        val playlistId = intent.playlistIdOrNull()
        val itemId = intent.getLongExtra(
            PlaylistPlaybackContract.EXTRA_PLAYLIST_ITEM_ID,
            0,
        ).takeIf { it > 0 }
        val savedQueue = playlistId
            ?.let { getSavedPlaylistPlayback(it) }
            ?.toMediaQueue(
                selectedUri = uri.toString(),
                itemId = itemId,
                selectedItemIds = intent.getLongArrayExtra(
                    PlaylistPlaybackContract.EXTRA_SELECTED_ITEM_IDS,
                ),
            )

        if (playlistId != null) {
            val mediaItems = savedQueue?.mediaItems ?: listOf(
                MediaItem.Builder()
                    .setUri(uri)
                    .setMediaId(uri.toString())
                    .build(),
            )
            val startIndex = savedQueue?.startIndex ?: 0
            ensureActive()
            withContext(Dispatchers.Main) {
                startQueue(
                    request,
                    mediaItems,
                    startIndex,
                    C.TIME_UNSET,
                    shuffle = intent.getBooleanExtra(
                        PlaylistPlaybackContract.EXTRA_SHUFFLED,
                        false,
                    ),
                )
            }
            return@withContext
        }

        val mediaContentUri = if (request.isApiAccess) null else getMediaContentUri(uri)
        val explicitPlaylist = request.getPlaylist()
        val playlist = explicitPlaylist.takeIf { it.isNotEmpty() }
            ?: mediaContentUri?.let { mediaUri ->
                viewModel.getPlaylistFromUri(uri = mediaUri)
                    .map { it.uriString }
                    .toMutableList()
                    .apply {
                        if (!contains(mediaUri.toString())) {
                            add(
                                index = 0,
                                element = mediaUri.toString(),
                            )
                        }
                    }
            } ?: listOf(uri.toString())

        val mediaItemIndexToPlay = playlist.indexOfFirst {
            it == (mediaContentUri ?: uri).toString()
        }.takeIf { it >= 0 } ?: 0

        val apiSubs = request.getSubs().map { subtitle ->
            uriToSubtitleConfiguration(
                uri = subtitle.uri,
                isSelected = subtitle.isSelected,
                label = subtitle.name,
                filename = subtitle.filename,
            )
        }
        val mediaItems = request.createMediaItems(
            playlist,
            mediaItemIndexToPlay,
            apiSubs,
        )
        ensureActive()

        withContext(Dispatchers.Main) {
            startQueue(
                request,
                mediaItems,
                mediaItemIndexToPlay,
                request.position?.toLong() ?: C.TIME_UNSET,
            )
        }
    }

    private suspend fun startQueue(
        request: PlayerApi,
        items: List<MediaItem>,
        index: Int,
        position: Long,
        shuffle: Boolean? = null,
    ) {
        val controller = mediaController ?: return
        if (shuffle != null && controller.isCommandAvailable(Player.COMMAND_SET_SHUFFLE_MODE)) {
            controller.shuffleModeEnabled = shuffle
        }
        if (!request.launchInBackground) {
            if (controller.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) {
                val result = controller.sendCustomCommand(
                    CustomCommands.PLAY_ON_PHONE.sessionCommand,
                    Bundle().apply {
                        putBoolean(
                            CustomCommands.REPLACE_CAST_QUEUE_KEY,
                            true,
                        )
                    },
                ).await()
                if (result.resultCode != SessionResult.RESULT_SUCCESS) return
            }
            // Wait until the service has accepted the queue before handing it the grants.
            pendingGrantItems = items
            controller.setMediaItems(
                items,
                index,
                position,
            )
            request.applyPlaybackSpeed(controller)
            controller.playWhenReady = viewModel.state.value.playWhenReady
            controller.prepare()
            isIntentNew = false
            isPlaybackRequestPending = false
            return
        }
        isIntentNew = false
        // This explicit background launch must survive activity release even when sticky=false.
        playInBackground = true
        try {
            val result = controller.startBackgroundPlayback(
                items,
                index,
                position,
                request.playbackSpeed,
            )
            currentCoroutineContext().ensureActive()
            if (request !== playerApi) return
            if (result.resultCode == SessionResult.RESULT_SUCCESS) {
                try {
                    retainPlaybackUriPermissions(
                        intent,
                        items,
                    )
                } catch (error: Exception) {
                    controller.stopPlayerSession()
                    throw error
                }
                backgroundLaunchAccepted = true
                playbackFailed = false
                lastMediaUri = result.extras.getString(
                    CustomCommands.BACKGROUND_MEDIA_URI_KEY,
                )?.let(Uri::parse)
                lastPosition = result.extras.getLong(
                    CustomCommands.BACKGROUND_POSITION_KEY,
                    C.TIME_UNSET,
                )
                lastDuration = result.extras.getLong(
                    CustomCommands.BACKGROUND_DURATION_KEY,
                    C.TIME_UNSET,
                )
            } else {
                playbackFailed = true
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            playbackFailed = true
        }
        finish()
    }

    private fun Intent.playlistIdOrNull(): Long? = getLongExtra(
        PlaylistPlaybackContract.EXTRA_PLAYLIST_ID,
        Long.MIN_VALUE,
    ).takeUnless { it == Long.MIN_VALUE }

    override fun finish() {
        if (playerApi.shouldReturnResult) {
            val result = playerApi.getResult(
                isPlaybackFinished = isPlaybackFinished,
                duration = if (playerApi.launchInBackground || handedOff) {
                    lastDuration
                } else {
                    mediaController?.duration
                        ?: lastDuration
                },
                position = if (playerApi.launchInBackground || handedOff) {
                    lastPosition
                } else {
                    mediaController?.currentPosition
                        ?: lastPosition
                },
                uri = if (playerApi.launchInBackground || handedOff) {
                    lastMediaUri ?: intent.data
                } else {
                    mediaController?.currentMediaItem?.localConfiguration?.uri ?: lastMediaUri
                        ?: intent.data
                },
                usedDecoder =
                    if (playerApi.launchInBackground) {
                        null
                    } else {
                        mediaController?.sessionExtras?.decoderServiceState()?.videoMode
                            ?: lastDecoder
                    },
            )
            setResult(
                when {
                    playbackFailed -> RESULT_FIRST_USER
                    backgroundLaunchAccepted -> RESULT_OK
                    mediaController?.playerError != null -> RESULT_FIRST_USER
                    hasPlaybackStarted || isPlaybackFinished -> RESULT_OK
                    else -> RESULT_CANCELED
                },
                result,
            )
        }
        super.finish()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        notificationBackCallback.isEnabled =
            callingActivity == null && intent.isNotificationLaunch()
        if (intent.data != null) {
            val previousBackgroundMode = playerApi.launchInBackground
            playbackRequestJob?.cancel()
            setIntent(intent)
            playerApi = PlayerApi(intent)
            if (playerApi.launchInBackground) mediaController?.removeListener(playbackStateListener)
            isPlaybackFinished = false
            hasPlaybackStarted = false
            playbackFailed = false
            lastDuration = C.TIME_UNSET
            lastPosition = C.TIME_UNSET
            lastMediaUri = null
            lastDecoder = null
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            playInBackground = false
            backgroundLaunchAccepted = false
            handedOff = false
            isIntentNew = true
            isPlaybackRequestPending = true
            if (activityCreated) {
                viewModel.onAction(
                    PlayerAction.UpdatePlayWhenReady(playWhenReady = true),
                )
            }
            if (activityCreated && previousBackgroundMode != playerApi.launchInBackground) {
                recreate()
            } else {
                startPlayback()
            }
        }
    }

    private fun Intent.isNotificationLaunch(): Boolean =
        action == ACTION_OPEN_FROM_NOTIFICATION && data == null

    private fun finishForReplacementPlayback() {
        playbackRequestJob?.cancel()
        // Return the pinned video's result before the replacement updates the shared session.
        if (!isFinishing) finish()
        // Release the old controller before its lifecycle cleanup can affect the next video.
        mediaController?.run {
            removeListener(playbackStateListener)
            clearVideoSurface()
            setIsScrubbingModeEnabled(enabled = false)
            release()
        }
        mediaController = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(
            "openedFromNotification",
            notificationBackCallback.isEnabled,
        )
        outState.putBoolean(
            "isIntentNew",
            isIntentNew,
        )
        outState.putBoolean(
            "hasPlaybackStarted",
            hasPlaybackStarted,
        )
        outState.putBoolean(
            "playbackFailed",
            playbackFailed,
        )
        outState.putLong(
            "lastDuration",
            mediaController?.duration ?: lastDuration,
        )
        outState.putLong(
            "lastPosition",
            mediaController?.currentPosition ?: lastPosition,
        )
        outState.putString(
            "lastMediaUri",
            (
                mediaController?.currentMediaItem?.localConfiguration?.uri
                    ?: lastMediaUri
                )?.toString(),
        )
        outState.putString(
            "lastDecoder",
            (
                mediaController?.sessionExtras?.decoderServiceState()?.videoMode
                    ?: lastDecoder
                )?.name,
        )
        super.onSaveInstanceState(outState)
    }

    private fun updateKeepScreenOnFlag() {
        if (!playerApi.launchInBackground && mediaController?.isPlaying == true) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun openExpandedPlayback() {
        if (isFinishing) return
        val controller = mediaController ?: return
        try {
            val grants = pendingGrantItems + (0 until controller.mediaItemCount)
                .map(controller::getMediaItemAt)
            retainPlaybackUriPermissions(
                intent,
                grants.distinctBy { it.mediaId },
            )
        } catch (error: Exception) {
            Log.w(
                "PlayerActivity",
                "Unable to retain handoff grants",
                error,
            )
            controller.sendCustomCommand(
                CustomCommands.CANCEL_CAST.sessionCommand,
                Bundle.EMPTY,
            )
            return
        }
        playInBackground = true
        handedOff = true
        val retained = PlaybackPresentation.from(controller.sessionExtras)
        hasPlaybackStarted = hasPlaybackStarted || controller.currentMediaItem != null ||
            pendingGrantItems.isNotEmpty() || retained.mediaItem != null
        val handoffItem = retained.mediaItem.takeIf {
            retained.connection == PlaybackConnection.CONNECTING
        }
        lastPosition = if (handoffItem != null) retained.position else controller.currentPosition
        lastDuration = controller.duration.takeIf { it >= 0 }
            ?: handoffItem?.mediaMetadata?.durationMs ?: C.TIME_UNSET
        lastMediaUri = handoffItem?.localConfiguration?.uri
            ?: controller.currentMediaItem?.localConfiguration?.uri ?: lastMediaUri
        lastDecoder = controller.sessionExtras.decoderServiceState().videoMode
        pendingControlsIntent = expandedPlaybackIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        finish()
    }

    private fun navigateBack() {
        if (notificationBackCallback.isEnabled) {
            val libraryIntent = if (isTelevision) {
                packageManager.getLeanbackLaunchIntentForPackage(packageName)
                    ?: packageManager.getLaunchIntentForPackage(packageName)
            } else {
                packageManager.getLaunchIntentForPackage(packageName)
            }
            libraryIntent
                ?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                ?.let(::startActivity)
        }
        finishAndStopPlayerSession()
    }

    private fun finishAndStopPlayerSession() {
        finish()
        if (mediaController?.deviceInfo?.playbackType != DeviceInfo.PLAYBACK_TYPE_REMOTE) {
            mediaController?.stopPlayerSession()
        }
    }

    companion object {
        internal const val ACTION_OPEN_FROM_NOTIFICATION =
            "dev.anilbeesetti.nextplayer.action.OPEN_FROM_NOTIFICATION"

        private val activePlayers = java.util.Collections.newSetFromMap(
            java.util.WeakHashMap<PlayerActivity, Boolean>(),
        )

        fun resumeLayoutStudio() {
            val player = activePlayers.firstOrNull {
                it.isLayoutStudioOpen && !it.isFinishing && !it.isInPictureInPictureMode
            } ?: return
            val manager = player.getSystemService(ActivityManager::class.java) ?: return
            val task = manager.appTasks.firstOrNull { task ->
                val info = task.taskInfo ?: return@firstOrNull false

                @Suppress("DEPRECATION")
                val id = if (Build.VERSION.SDK_INT >=
                    Build.VERSION_CODES.Q
                ) {
                    info.taskId
                } else {
                    info.id
                }
                id == player.taskId
            } ?: return
            task.moveToFront()
        }

        fun finishPinnedPlayback() {
            activePlayers.firstOrNull { it.isInPictureInPictureMode && !it.isFinishing }
                ?.finishForReplacementPlayback()
        }

        /**
         * PiP moves the player into its own task, where a launch from elsewhere starts a second
         * player; relaunching from inside that task reuses it and expands PiP instead.
         * False when no player is in PiP.
         */
        fun expandPictureInPicture(): Boolean {
            val player = activePlayers.firstOrNull {
                it.isInPictureInPictureMode && !it.isFinishing
            } ?: return false
            player.startActivity(
                Intent(
                    player,
                    PlayerActivity::class.java,
                )
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
            return true
        }

        fun prepareForExpandedControls() {
            // MainActivity can cover an external player's task without destroying that activity.
            activePlayers.forEach { it.playInBackground = true }
        }
    }

    override fun onWindowAttributesChanged(params: WindowManager.LayoutParams?) {
        super.onWindowAttributesChanged(params)
        for (listener in onWindowAttributesChangedListener) {
            listener.accept(value = params)
        }
    }

    fun addOnWindowAttributesChangedListener(listener: Consumer<WindowManager.LayoutParams?>) {
        onWindowAttributesChangedListener.add(listener)
    }

    fun removeOnWindowAttributesChangedListener(listener: Consumer<WindowManager.LayoutParams?>) {
        onWindowAttributesChangedListener.remove(listener)
    }
}
