package dev.anilbeesetti.nextplayer.core.media.extensions

import coil3.disk.DiskCache
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ThumbnailCacheTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun thumbnailOfChangedVideoIsNotReused() {
        val cache = DiskCache.Builder()
            .fileSystem(FileSystem.SYSTEM)
            .directory(folder.root.toOkioPath())
            .maxSizeBytes(1_000_000)
            .build()
        val editor = checkNotNull(cache.openEditor("video"))
        editor.metadata.toFile().writeText("100|1")
        editor.data.toFile().writeText("image")
        editor.commit()

        cache.openThumbnail(
            key = "video",
            videoVersion = "100|1",
        ).use { assertNotNull(it) }
        cache.openThumbnail(
            key = "video",
            videoVersion = null,
        ).use { assertNotNull(it) }
        cache.openThumbnail(
            key = "video",
            videoVersion = "200|2",
        ).use { assertNull(it) }

        cache.shutdown()
    }
}
