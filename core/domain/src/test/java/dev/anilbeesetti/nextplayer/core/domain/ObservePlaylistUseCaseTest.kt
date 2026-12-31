package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.data.repository.PlaylistRepository
import dev.anilbeesetti.nextplayer.core.data.repository.fake.FakeMediaRepository
import dev.anilbeesetti.nextplayer.core.model.M3UPlaylist
import dev.anilbeesetti.nextplayer.core.model.M3UPlaylistItem
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistItemRecord
import dev.anilbeesetti.nextplayer.core.model.PlaylistRecord
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.model.Video
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ObservePlaylistUseCaseTest {

    @Test
    fun resolvesCurrentMetadataInPersistedPlaylistOrderAndOmitsMissingVideos() = runTest {
        val playlistRepository = FakePlaylistRepository(
            initialRecord = PlaylistRecord(
                id = 7,
                name = "Movies",
                type = PlaylistType.LOCAL,
                source = null,
                items = listOf(
                    PlaylistItemRecord(
                        id = 1,
                        position = 0,
                        uri = "content://two",
                        lastPlayedAt = 200,
                    ),
                    PlaylistItemRecord(
                        id = 2,
                        position = 1,
                        uri = "content://missing",
                        lastPlayedAt = 300,
                    ),
                    PlaylistItemRecord(
                        id = 3,
                        position = 2,
                        uri = "content://one",
                        lastPlayedAt = 100,
                    ),
                ),
                lastRefreshedAt = null,
            ),
        )
        val mediaRepository = FakeMediaRepository().apply {
            videos += video(
                uri = "content://one",
                name = "One.mp4",
                parentPath = "/Movies",
            )
            videos += video(
                uri = "content://two",
                name = "Two.mp4",
                parentPath = "/Downloads",
            )
        }

        val playlist = ObservePlaylistUseCase(
            playlistRepository = playlistRepository,
            mediaRepository = mediaRepository,
        )(7).first()

        assertEquals(
            listOf(
                "Two",
                "One",
            ),
            playlist?.items?.map { it.video?.displayName },
        )
        assertEquals(
            listOf(
                "/Downloads",
                "/Movies",
            ),
            playlist?.items?.map { it.video?.parentPath },
        )
        assertEquals(
            listOf(
                0,
                1,
            ),
            playlist?.items?.map { it.position },
        )
        assertEquals(
            listOf(
                200L,
                100L,
            ),
            playlist?.items?.map { it.lastPlayedAt },
        )
        assertEquals(
            "content://two",
            playlist?.lastPlayedItem?.uri,
        )
    }

    @Test
    fun aMediaStoreRenameAndPlaybackUpdateAreReflectedWithoutChangingPlaylistRows() = runTest {
        val playlistRepository = FakePlaylistRepository(
            initialRecord = PlaylistRecord(
                id = 7,
                name = "Movies",
                type = PlaylistType.LOCAL,
                source = null,
                items = listOf(
                    element = PlaylistItemRecord(
                        id = 1,
                        position = 0,
                        uri = "content://one",
                    ),
                ),
                lastRefreshedAt = null,
            ),
        )
        val mediaRepository = FakeMediaRepository().apply {
            videos += video(
                uri = "content://one",
                name = "Before.mp4",
                parentPath = "/Movies",
            )
        }
        val useCase = ObservePlaylistUseCase(
            playlistRepository = playlistRepository,
            mediaRepository = mediaRepository,
        )

        val before = useCase(7).first()
        mediaRepository.videos[0] = mediaRepository.videos[0].copy(
            nameWithExtension = "After.mp4",
            parentPath = "/Renamed",
            path = "/Renamed/After.mp4",
            playbackPosition = 500,
        )
        mediaRepository.notifyMediaChanged()
        val after = useCase(7).first()

        assertEquals(
            "Before",
            before?.items?.single()?.video?.displayName,
        )
        assertEquals(
            "After",
            after?.items?.single()?.video?.displayName,
        )
        assertEquals(
            "/Renamed",
            after?.items?.single()?.video?.parentPath,
        )
        assertEquals(
            500L,
            after?.items?.single()?.video?.playbackPosition,
        )
        assertEquals(
            listOf(element = "content://one"),
            playlistRepository.record.value?.items?.map { it.uri },
        )
    }
}

private class FakePlaylistRepository(initialRecord: PlaylistRecord?) : PlaylistRepository {
    val record = MutableStateFlow(value = initialRecord)

    override fun observePlaylists(): Flow<List<PlaylistSummary>> =
        MutableStateFlow(value = emptyList())

    override fun observePlaylist(playlistId: Long): Flow<PlaylistRecord?> = record
    override suspend fun getPlaylist(playlistId: Long): PlaylistRecord? = record.value
    override suspend fun create(
        name: String,
        videoUris: List<String>,
        artwork: PlaylistArtwork?,
    ): Long = error(message = "Not used")
    override suspend fun createM3U(
        type: PlaylistType,
        source: String,
        playlist: M3UPlaylist,
        artwork: PlaylistArtwork?,
    ): Long = error(message = "Not used")
    override suspend fun replaceM3UItems(playlistId: Long, items: List<M3UPlaylistItem>) =
        error(message = "Not used")
    override suspend fun updateDetails(playlistId: Long, name: String, artwork: PlaylistArtwork?) =
        error(message = "Not used")
    override suspend fun delete(playlistId: Long) = error(message = "Not used")
    override suspend fun addVideos(playlistId: Long, videoUris: List<String>): Int =
        error(message = "Not used")
    override suspend fun addVideosToPlaylists(
        playlistIds: Set<Long>,
        videoUris: List<String>,
    ): Int = error(message = "Not used")
    override suspend fun removeVideos(playlistId: Long, videoUris: Set<String>) =
        error(message = "Not used")
    override suspend fun replaceOrder(playlistId: Long, orderedUris: List<String>) =
        error(message = "Not used")
    override suspend fun markVideoPlayed(playlistId: Long, itemId: Long) =
        error(message = "Not used")
    override suspend fun countFilePlaylistsBySource(source: String): Int = 0
}

private fun video(uri: String, name: String, parentPath: String) = Video(
    id = uri.hashCode().toLong(),
    path = "$parentPath/$name",
    parentPath = parentPath,
    duration = 1_000,
    uriString = uri,
    nameWithExtension = name,
    width = 1920,
    height = 1080,
    size = 1_000,
)
