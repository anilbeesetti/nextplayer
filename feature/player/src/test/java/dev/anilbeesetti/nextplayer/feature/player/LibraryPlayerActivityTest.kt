package dev.anilbeesetti.nextplayer.feature.player

import android.content.ComponentName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    application = android.app.Application::class,
)
class LibraryPlayerActivityTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun playerSharesTheLibraryTaskOnlyWithoutBackgroundPlay() {
        fun affinity(autoBackgroundPlay: Boolean) = context.packageManager.getActivityInfo(
            ComponentName(
                context,
                PlayerActivity.libraryActivityClass(autoBackgroundPlay),
            ),
            0,
        ).taskAffinity

        assertEquals(
            context.applicationInfo.taskAffinity,
            affinity(autoBackgroundPlay = false),
        )
        assertNotEquals(
            context.applicationInfo.taskAffinity,
            affinity(autoBackgroundPlay = true),
        )
    }
}
