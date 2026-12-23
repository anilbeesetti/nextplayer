package dev.anilbeesetti.nextplayer.core.media.services

import android.Manifest
import android.content.ContentProvider
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.core.net.toUri
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [28, 29],
    manifest = Config.NONE,
)
class MediaDeletionTest {
    @Test
    fun `deletes the video after write permission is granted`() {
        verifyDeletion(grantWritePermission = true)
    }

    @Test
    fun `keeps the video when write permission is denied`() {
        verifyDeletion(grantWritePermission = false)
    }

    private fun verifyDeletion(grantWritePermission: Boolean) = runBlocking {
        Robolectric.buildActivity(ComponentActivity::class.java).create().use { controller ->
            val activity = controller.get()
            val application = shadowOf(activity.application)
            application.grantPermissions(Manifest.permission.READ_EXTERNAL_STORAGE)
            application.denyPermissions(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            val service = LocalMediaOperationsService(activity.applicationContext)
            service.initialize(activity)
            controller.start().resume()
            val uri = "content://media/external/video/media/1".toUri()
            val provider = mock(ContentProvider::class.java)
            ShadowContentResolver.registerProviderInternal(
                "media",
                provider,
            )
            `when`(
                provider.delete(
                    uri,
                    null,
                    null,
                ),
            ).thenAnswer {
                if (activity.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    throw SecurityException("Write access required")
                }
                1
            }

            val deletion = async { service.deleteMedia(listOf(uri)) }
            withTimeout(5_000) {
                while (!deletion.isCompleted) {
                    ShadowLooper.idleMainLooper()
                    val request = shadowOf(activity).lastRequestedPermission
                    if (request != null) {
                        assertEquals(
                            listOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                            request.requestedPermissions.toList(),
                        )
                        if (grantWritePermission) {
                            application.grantPermissions(
                                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                            )
                        }
                        activity.activityResultRegistry.dispatchResult(
                            request.requestCode,
                            grantWritePermission,
                        )
                        break
                    }
                    delay(10)
                }
                assertEquals(
                    grantWritePermission,
                    deletion.await(),
                )
            }
            verify(
                provider,
                times(if (grantWritePermission) 1 else 0),
            ).delete(
                uri,
                null,
                null,
            )
        }
    }
}
