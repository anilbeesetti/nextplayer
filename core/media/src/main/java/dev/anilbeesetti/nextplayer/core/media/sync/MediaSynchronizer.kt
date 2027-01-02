package dev.anilbeesetti.nextplayer.core.media.sync

interface MediaSynchronizer {
    suspend fun refresh(path: String? = null): Boolean
    fun startSync()
    fun stopSync()

    /** Scans the videos whose size on disk differs from the indexed one, once. */
    fun scanOutdatedFiles()
}
