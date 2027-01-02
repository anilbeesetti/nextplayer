package dev.anilbeesetti.nextplayer.core.media.extensions

import coil3.Extras
import coil3.disk.DiskCache

/**
 * Identifies the content of a video in a thumbnail request. A file that is still being copied
 * keeps its URI, so without this its thumbnail would never be made again.
 */
val VideoVersionKey = Extras.Key<String?>(default = null)

/** The cached thumbnail for [key], unless it was made from other content than [videoVersion]. */
fun DiskCache.openThumbnail(key: String, videoVersion: String?): DiskCache.Snapshot? {
    val snapshot = openSnapshot(key) ?: return null
    // Requests which do not know the version take whatever is there.
    if (videoVersion == null) return snapshot
    val cachedVersion = runCatching { snapshot.metadata.toFile().readText() }.getOrNull()
    if (cachedVersion == videoVersion) return snapshot
    snapshot.close()
    return null
}
