package dev.anilbeesetti.nextplayer.feature.player.service

import android.content.Intent
import android.os.Bundle
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionResult
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    manifest = Config.NONE,
    sdk = [28],
)
class StopPlayerSessionTest {
    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun grantDeliveryAfterStopDoesNotKeepAnIdleServiceStarted() {
        withSession(savePosition = { _, _ -> }) { _, _, _, service ->
            val result = service.onStartCommand(
                Intent(ACTION_RETAIN_PLAYBACK_GRANTS),
                0,
                7,
            )
            assertEquals(
                android.app.Service.START_REDELIVER_INTENT,
                result,
            )
            assertTrue(shadowOf(service).isStoppedBySelf)
        }
    }

    @Test
    fun grantDeliveryKeepsAnActiveQueueStarted() {
        withSession(savePosition = { _, _ -> }) { player, _, _, service ->
            player.setMediaItem(MediaItem.fromUri(VIDEO_URI))
            service.onStartCommand(
                Intent(ACTION_RETAIN_PLAYBACK_GRANTS),
                0,
                7,
            )
            assertFalse(shadowOf(service).isStoppedBySelf)
        }
    }

    @Test
    fun stoppingSessionSavesLatestPositionBeforeClearingMedia() {
        val saved = mutableListOf<Pair<String, Long>>()
        withSession(savePosition = { uri, position ->
            saved += uri to position
        }) { player, session, callback, _ ->
            // Closing PiP sends this command after playback has advanced from its last saved position.
            player.setMediaItem(MediaItem.Builder().setMediaId(VIDEO_URI).setUri(VIDEO_URI).build())
            player.seekTo(120_000)

            val result = callback.onCustomCommand(
                session,
                controllerInfo(),
                CustomCommands.STOP_PLAYER_SESSION.sessionCommand,
                Bundle.EMPTY,
            )
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(
                listOf(element = VIDEO_URI to 120_000L),
                saved,
            )
            assertEquals(
                0,
                player.mediaItemCount,
            )
            assertEquals(
                SessionResult.RESULT_SUCCESS,
                result.get().resultCode,
            )
        }
    }

    @Test
    fun stoppingEndedSessionWritesCompletionOnceEvenWhenClearDispatchesRemoval() {
        val saved = mutableListOf<Pair<String, Long>>()
        withSession(
            savePosition = { uri, position -> saved += uri to position },
            wrapPlayer = { base ->
                object : ForwardingPlayer(base) {
                    override fun getPlaybackState(): Int = if (mediaItemCount > 0) {
                        Player.STATE_ENDED
                    } else {
                        super.getPlaybackState()
                    }
                }
            },
        ) { player, session, callback, service ->
            player.setMediaItem(MediaItem.Builder().setMediaId(VIDEO_URI).setUri(VIDEO_URI).build())
            player.seekTo(120_000)
            val listener = PlayerService::class.java.getDeclaredField("playbackStateListener")
                .apply { isAccessible = true }.get(service) as Player.Listener
            // Observe the real ExoPlayer clear callback without unrelated service listeners.
            var removals = 0
            player.addListener(object : Player.Listener {
                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int,
                ) {
                    if (reason != Player.DISCONTINUITY_REASON_REMOVE) return
                    removals++
                    listener.onPositionDiscontinuity(
                        oldPosition,
                        newPosition,
                        reason,
                    )
                }
            })

            val result = callback.onCustomCommand(
                session,
                controllerInfo(),
                CustomCommands.STOP_PLAYER_SESSION.sessionCommand,
                Bundle.EMPTY,
            )
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(
                1,
                removals,
            )
            assertEquals(
                listOf(VIDEO_URI to C.TIME_UNSET),
                saved,
            )
            assertEquals(
                0,
                player.mediaItemCount,
            )
            assertEquals(
                SessionResult.RESULT_SUCCESS,
                result.get().resultCode,
            )
        }
    }

    @Test
    fun stoppingSessionClearsPlaybackBeforeWaitingForPositionPersistence() {
        val saveStarted = CompletableDeferred<Unit>()
        val finishSave = CompletableDeferred<Unit>()
        val saved = mutableListOf<Pair<String, Long>>()
        withSession(savePosition = { uri, position ->
            saveStarted.complete(value = Unit)
            finishSave.await()
            saved += uri to position
        }) { player, session, callback, service ->
            player.setMediaItem(MediaItem.Builder().setMediaId(VIDEO_URI).setUri(VIDEO_URI).build())
            player.seekTo(120_000)

            val result = callback.onCustomCommand(
                session,
                controllerInfo(),
                CustomCommands.STOP_PLAYER_SESSION.sessionCommand,
                Bundle.EMPTY,
            )
            shadowOf(Looper.getMainLooper()).idle()

            assertTrue(saveStarted.isCompleted)
            assertFalse(result.isDone)
            assertFalse(shadowOf(service).isStoppedBySelf)
            assertEquals(
                0,
                player.mediaItemCount,
            )
            assertTrue(saved.isEmpty())

            finishSave.complete(value = Unit)
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(
                listOf(element = VIDEO_URI to 120_000L),
                saved,
            )
            assertEquals(
                0,
                player.mediaItemCount,
            )
            assertEquals(
                SessionResult.RESULT_SUCCESS,
                result.get().resultCode,
            )
            assertTrue(shadowOf(service).isStoppedBySelf)
        }
    }

    @Test
    fun delayedStopDoesNotClearANewerQueueOrStopItsService() {
        val finishSave = CompletableDeferred<Unit>()
        withSession(savePosition = { _, _ ->
            finishSave.await()
        }) { player, session, callback, service ->
            player.setMediaItem(MediaItem.fromUri(VIDEO_URI))
            val stopped = callback.onCustomCommand(
                session,
                controllerInfo(),
                CustomCommands.STOP_PLAYER_SESSION.sessionCommand,
                Bundle.EMPTY,
            )
            shadowOf(Looper.getMainLooper()).idle()
            assertFalse(stopped.isDone)

            callback.onSetMediaItems(
                session,
                controllerInfo(),
                emptyList(),
                0,
                0,
            )
            val next = MediaItem.fromUri("content://media/external/video/media/2")
            player.setMediaItem(next)
            player.play()
            finishSave.complete(Unit)
            shadowOf(Looper.getMainLooper()).idle()

            assertTrue(stopped.isDone)
            assertEquals(
                next,
                player.currentMediaItem,
            )
            assertTrue(player.playWhenReady)
            assertFalse(shadowOf(service).isStoppedBySelf)
        }
    }

    @Test
    fun stoppingEmptySessionDoesNotWritePosition() {
        withSession(savePosition = { _, _ ->
            throw AssertionError("An empty queue has no position to save")
        }) { player, session, callback, _ ->
            val result = callback.onCustomCommand(
                session,
                controllerInfo(),
                CustomCommands.STOP_PLAYER_SESSION.sessionCommand,
                Bundle.EMPTY,
            )
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(
                0,
                player.mediaItemCount,
            )
            assertEquals(
                SessionResult.RESULT_SUCCESS,
                result.get().resultCode,
            )
        }
    }

    @Test
    fun removingPausedPipTaskWaitsForPositionPersistence() {
        val finishSave = CompletableDeferred<Unit>()
        val saved = mutableListOf<Pair<String, Long>>()
        withSession(savePosition = { uri, position ->
            finishSave.await()
            saved += uri to position
        }) { player, _, _, service ->
            player.setMediaItem(MediaItem.Builder().setMediaId(VIDEO_URI).setUri(VIDEO_URI).build())
            player.seekTo(120_000)
            player.pause()

            service.onTaskRemoved(Intent())
            shadowOf(Looper.getMainLooper()).idle()

            assertFalse(shadowOf(service).isStoppedBySelf)
            assertEquals(
                0,
                player.mediaItemCount,
            )

            finishSave.complete(value = Unit)
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(
                listOf(element = VIDEO_URI to 120_000L),
                saved,
            )
            assertTrue(shadowOf(service).isStoppedBySelf)
        }
    }

    private fun withSession(
        savePosition: suspend (String, Long) -> Unit,
        wrapPlayer: (ExoPlayer) -> Player = { it },
        check: (ExoPlayer, MediaSession, MediaSession.Callback, PlayerService) -> Unit,
    ) {
        startKoin {
            modules(
                modules = module {
                    single<MediaRepository> {
                        object : MediaRepository by FakeMediaRepository() {
                            override suspend fun updateMediumPosition(uri: String, position: Long) =
                                savePosition(
                                    uri,
                                    position,
                                )
                        }
                    }
                },
            )
        }
        val player = ExoPlayer.Builder(RuntimeEnvironment.getApplication()).build()
        val session = MediaSession.Builder(
            RuntimeEnvironment.getApplication(),
            wrapPlayer(player),
        ).build()
        val service = PlayerService()
        PlayerService::class.java.getDeclaredField("mediaSession").apply {
            isAccessible = true
        }.set(
            service,
            session,
        )
        val callback = PlayerService::class.java.getDeclaredField("mediaSessionCallback")
            .apply { isAccessible = true }.get(service) as MediaSession.Callback
        try {
            check(
                player,
                session,
                callback,
                service,
            )
        } finally {
            session.release()
            player.release()
        }
    }

    private fun controllerInfo() = MediaSession.ControllerInfo.createTestOnlyControllerInfo(
        "test",
        0,
        0,
        0,
        0,
        true,
        Bundle.EMPTY,
        true,
    )

    private companion object {
        const val VIDEO_URI = "file:///video.mp4"
    }
}
