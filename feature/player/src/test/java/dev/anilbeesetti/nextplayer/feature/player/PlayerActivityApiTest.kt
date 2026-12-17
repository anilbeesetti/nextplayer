package dev.anilbeesetti.nextplayer.feature.player

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class PlayerActivityApiTest {
    @Test
    fun oldQueueEventsDoNotOverrideOrFinishPendingLaunch() {
        val controller = Robolectric.buildActivity(PlayerActivity::class.java)
        val activity = controller.get()
        controller.newIntent(
            request("new").putExtra(
                "return_result",
                true,
            ).putExtra(
                "suppress_error_message",
                true,
            ),
        )
        val listener = PlayerActivity::class.java
            .getDeclaredField("playbackStateListener")
            .apply { isAccessible = true }
            .get(activity) as Player.Listener

        listener.onMediaItemTransition(
            MediaItem.fromUri("https://host/previous-queue.mp4"),
            Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
        )

        listener.onPlaybackStateChanged(Player.STATE_READY)
        listener.onPlaybackStateChanged(Player.STATE_ENDED)
        listener.onPlayerError(
            PlaybackException(
                "Old queue failed",
                null,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            ),
        )

        assertFalse(activity.isFinishing)
        assertEquals(
            Uri.parse("https://host/new.mp4"),
            activity.intent.data,
        )

        activity.finish()
        val result = shadowOf(activity)
        assertEquals(
            Uri.parse("https://host/new.mp4"),
            result.resultIntent.data,
        )
        // A stale READY or error must not turn an unstarted request into success or failure.
        assertEquals(
            Activity.RESULT_CANCELED,
            result.resultCode,
        )
    }

    @Test
    fun newIntentReplacesResultPreferenceAndMediaUri() {
        val controller = Robolectric.buildActivity(PlayerActivity::class.java)
        val activity = controller.get()
        controller.newIntent(
            request("one").putExtra(
                "return_result",
                false,
            ),
        )
        controller.newIntent(
            request("two").putExtra(
                "return_result",
                true,
            ),
        )
        activity.finish()
        assertEquals(
            Uri.parse("https://host/two.mp4"),
            shadowOf(activity).resultIntent.data,
        )
        assertEquals(
            Activity.RESULT_CANCELED,
            shadowOf(activity).resultCode,
        )
    }

    @Test
    fun laterRequestDoesNotInheritResultOptIn() {
        val controller = Robolectric.buildActivity(PlayerActivity::class.java)
        val activity = controller.get()
        controller.newIntent(
            request("one").putExtra(
                "return_result",
                true,
            ),
        )
        controller.newIntent(request("two"))
        activity.finish()
        assertNull(shadowOf(activity).resultIntent)
    }

    @Test
    fun backgroundLaunchWithoutMediaReturnsErrorWithoutCreatingPlayerUi() {
        val intent = Intent().putExtra(
            "background",
            true,
        ).putExtra(
            "return_result",
            true,
        )
        val controller = Robolectric.buildActivity(
            PlayerActivity::class.java,
            intent,
        ).create()
        try {
            val activity = controller.get()
            assertTrue(activity.isFinishing)
            assertEquals(
                Activity.RESULT_FIRST_USER,
                shadowOf(activity).resultCode,
            )
            assertNull(shadowOf(activity).resultIntent.data)
            activity.obtainStyledAttributes(intArrayOf(android.R.attr.windowIsTranslucent)).use {
                assertTrue(
                    it.getBoolean(
                        0,
                        false,
                    ),
                )
            }
        } finally {
            controller.destroy()
        }
    }

    private fun request(name: String) = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("https://host/$name.mp4"),
    )
}
