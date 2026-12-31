package dev.anilbeesetti.nextplayer.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.database.dao.PlaylistDao
import dev.anilbeesetti.nextplayer.core.database.entities.PlaylistEntity
import dev.anilbeesetti.nextplayer.core.database.entities.PlaylistItemEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaylistDaoTest {
    private lateinit var database: MediaDatabase
    private lateinit var dao: PlaylistDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            MediaDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = database.playlistDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun summariesUseFirstFourLocalVideosForAutomaticArtwork() = runTest {
        val videos = (1..5).map { "content://videos/$it" }
        val playlistId = dao.createPlaylist(
            name = "Movies",
            uris = videos,
        )

        assertEquals(
            videos.take(4),
            dao.observeSummaries().first().single().collageVideoUris?.lines(),
        )
        dao.replaceOrder(
            playlistId = playlistId,
            orderedUris = videos.reversed(),
        )
        assertEquals(
            videos.reversed().take(4),
            dao.observeSummaries().first().single().collageVideoUris?.lines(),
        )
    }

    @Test
    fun linkedSummariesUseLogosAndLocalVideosForAutomaticArtwork() = runTest {
        dao.createM3UPlaylist(
            playlist = PlaylistEntity(
                name = "Channels",
                type = "M3U_URL",
            ),
            items = listOf(
                PlaylistItemEntity(
                    playlistId = 0,
                    position = 0,
                    uri = "https://example.com/live.m3u8",
                ),
                PlaylistItemEntity(
                    playlistId = 0,
                    position = 1,
                    uri = "https://example.com/news.m3u8",
                    tvgLogo = "https://example.com/news.png",
                ),
                PlaylistItemEntity(
                    playlistId = 0,
                    position = 2,
                    uri = "content://videos/three",
                ),
            ),
        )

        assertEquals(
            listOf(
                "https://example.com/news.png",
                "content://videos/three",
            ),
            dao.observeSummaries().first().single().collageVideoUris?.lines(),
        )
    }

    @Test
    fun createAllowsDuplicateNamesAndDeduplicatesVideos() = runTest {
        val firstId = dao.createPlaylist(
            name = "Movies",
            uris = listOf(
                "content://one",
                "content://one",
                "content://two",
            ),
        )
        dao.createPlaylist(
            name = "Movies",
            uris = emptyList(),
        )

        val summaries = dao.observeSummaries().first()

        assertEquals(
            listOf(
                "Movies",
                "Movies",
            ),
            summaries.map { it.name },
        )
        assertEquals(
            2,
            summaries.first { it.id == firstId }.itemCount,
        )
        assertEquals(
            listOf(
                "content://one",
                "content://two",
            ),
            dao.getItems(playlistId = firstId).map { it.uri },
        )
    }

    @Test
    fun addingToMultiplePlaylistsPreservesOrderAndIgnoresExistingVideos() = runTest {
        val first = dao.createPlaylist(
            "First",
            listOf("content://one"),
        )
        val second = dao.createPlaylist(
            "Second",
            emptyList(),
        )
        val ids = setOf(
            first,
            second,
        )
        val videos = listOf(
            "content://one",
            "content://two",
        )

        assertEquals(
            3,
            dao.addItemsToPlaylists(
                ids,
                videos,
            ),
        )
        assertEquals(
            0,
            dao.addItemsToPlaylists(
                ids,
                videos,
            ),
        )
        assertEquals(
            videos,
            dao.getItems(first).map { it.uri },
        )
        assertEquals(
            videos,
            dao.getItems(second).map { it.uri },
        )
    }

    @Test
    fun addingToMultiplePlaylistsRollsBackWhenATargetIsMissing() = runTest {
        val playlistId = dao.createPlaylist(
            "Movies",
            emptyList(),
        )
        val failure = runCatching {
            dao.addItemsToPlaylists(
                playlistIds = setOf(
                    playlistId,
                    playlistId + 1,
                ),
                uris = listOf("content://one"),
            )
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertTrue(dao.getItems(playlistId).isEmpty())
    }

    @Test
    fun renameRemoveAndReorderKeepContiguousPositions() = runTest {
        val playlistId = dao.createPlaylist(
            name = "Before",
            uris = listOf(
                "content://one",
                "content://two",
                "content://three",
            ),
        )

        dao.updatePlaylistDetails(
            playlistId = playlistId,
            name = "After",
            artwork = "cover",
        )
        dao.removeItems(
            playlistId = playlistId,
            uris = setOf("content://two"),
        )
        dao.replaceOrder(
            playlistId = playlistId,
            orderedUris = listOf(
                "content://three",
                "content://one",
            ),
        )

        val playlist = dao.observePlaylist(playlistId = playlistId).first()
        assertEquals(
            "After",
            playlist?.playlist?.name,
        )
        assertEquals(
            "cover",
            playlist?.playlist?.artwork,
        )
        assertEquals(
            listOf(
                "content://three",
                "content://one",
            ),
            dao.getItems(playlistId = playlistId).map { it.uri },
        )
        assertEquals(
            listOf(
                0,
                1,
            ),
            dao.getItems(playlistId = playlistId).map { it.position },
        )
    }

    @Test
    fun reorderingVisibleItemsKeepsUnavailableItemsInTheirSlots() = runTest {
        val videos = (1..3).map { "content://videos/$it" }
        val playlistId = dao.createPlaylist(
            name = "Movies",
            uris = videos,
        )
        dao.replaceOrder(
            playlistId = playlistId,
            orderedUris = listOf(
                videos.last(),
                videos.first(),
            ),
        )

        assertEquals(
            videos.reversed(),
            dao.getItems(playlistId = playlistId).map { it.uri },
        )
    }

    @Test
    fun cleanupRemovesMissingVideosAndDeleteCascades() = runTest {
        val firstId = dao.createPlaylist(
            name = "First",
            uris = listOf(
                "content://one",
                "content://missing",
            ),
        )
        val secondId = dao.createPlaylist(
            name = "Second",
            uris = listOf(
                "content://missing",
                "content://two",
            ),
        )

        dao.removeMissingLocalItems(
            existingUris = setOf(
                "content://one",
                "content://two",
            ),
        )

        assertEquals(
            listOf(element = "content://one"),
            dao.getItems(playlistId = firstId).map { it.uri },
        )
        assertEquals(
            listOf(element = "content://two"),
            dao.getItems(playlistId = secondId).map { it.uri },
        )
        assertEquals(
            listOf(element = 0),
            dao.getItems(playlistId = firstId).map { it.position },
        )
        assertEquals(
            listOf(element = 0),
            dao.getItems(playlistId = secondId).map { it.position },
        )

        dao.deletePlaylist(playlistId = firstId)
        assertEquals(
            emptyList<Any>(),
            dao.getItems(playlistId = firstId),
        )
    }

    @Test
    fun lastPlayedTimestampsRetainThePreviousItemAfterTheNewestIsRemoved() = runTest {
        val playlistId = dao.createPlaylist(
            name = "Movies",
            uris = listOf(
                "content://one",
                "content://two",
            ),
        )

        val (first, second) = dao.getItems(playlistId = playlistId)
        dao.markItemPlayed(
            playlistId = playlistId,
            itemId = first.id,
            playedAt = 100,
        )
        dao.markItemPlayed(
            playlistId = playlistId,
            itemId = second.id,
            playedAt = 200,
        )
        assertEquals(
            listOf(
                100L,
                200L,
            ),
            dao.getItems(playlistId = playlistId).map { it.lastPlayedAt },
        )

        dao.removeItems(
            playlistId = playlistId,
            uris = setOf("content://two"),
        )
        assertEquals(
            listOf(element = "content://one" to 100L),
            dao.getItems(playlistId = playlistId).map { it.uri to it.lastPlayedAt },
        )
    }

    @Test
    fun bulkRemovalKeepsSurvivorIdsAndCompactsSparsePositions() = runTest {
        val uris = (0..3).map { "content://video/$it" }
        val playlistId = dao.createPlaylist(
            name = "Movies",
            uris = uris,
        )
        val originalItems = dao.getItems(playlistId)
        dao.removeItems(
            playlistId = playlistId,
            uris = uris.subList(
                1,
                3,
            ).toSet(),
        )

        assertEquals(
            listOf(
                originalItems.first(),
                originalItems.last().copy(position = 1),
            ),
            dao.getItems(playlistId),
        )
    }

    @Test
    fun playlistItemTableStoresIdentityMetadataAndPlaybackTimestamp() {
        val columns = database.openHelper.readableDatabase
            .query(query = "PRAGMA table_info(`playlist_item`)")
            .use { cursor ->
                buildSet {
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }

        assertEquals(
            setOf(
                "id",
                "playlist_id",
                "uri",
                "position",
                "title",
                "tvg_logo",
                "duration",
                "group_title",
                "last_played_at",
            ),
            columns,
        )
    }

    @Test
    fun linkedRefreshPreservesRepeatedEntriesAndTheirOwnPlaybackHistory() = runTest {
        val first = PlaylistItemEntity(
            playlistId = 0,
            uri = "https://example.com/live.m3u8",
            position = 0,
            title = "Event 1",
        )
        val second = first.copy(
            position = 1,
            title = "Event 3",
        )
        val playlistId = dao.createM3UPlaylist(
            playlist = PlaylistEntity(
                name = "Events",
                type = "M3U_URL",
            ),
            items = listOf(
                first,
                second,
            ),
        )
        val imported = dao.getItems(playlistId)
        assertEquals(
            listOf(
                "Event 1",
                "Event 3",
            ),
            imported.map { it.title },
        )
        dao.markItemPlayed(
            playlistId,
            itemId = imported.last().id,
            playedAt = 123,
        )

        dao.replaceM3UItems(
            playlistId = playlistId,
            items = listOf(
                second.copy(position = 0),
                first.copy(position = 1),
            ),
            refreshedAt = 999,
        )

        val refreshed = dao.getItems(playlistId)
        assertEquals(
            imported.map { it.id }.reversed(),
            refreshed.map { it.id },
        )
        assertEquals(
            listOf(
                "Event 3",
                "Event 1",
            ),
            refreshed.map { it.title },
        )
        assertEquals(
            listOf(
                123L,
                null,
            ),
            refreshed.map { it.lastPlayedAt },
        )
    }

    @Test
    fun linkedRefreshReplacesMetadataAndPreservesMatchingPlaybackHistory() = runTest {
        val playlistId = dao.createM3UPlaylist(
            playlist = PlaylistEntity(
                name = "Channels",
                type = "M3U_URL",
                source = "https://example.com/list.m3u",
            ),
            items = listOf(
                PlaylistItemEntity(
                    playlistId = 0,
                    uri = "https://example.com/one",
                    position = 0,
                    title = "Before",
                ),
                PlaylistItemEntity(
                    playlistId = 0,
                    uri = "https://example.com/removed",
                    position = 1,
                ),
            ),
        )
        dao.markItemPlayed(
            playlistId = playlistId,
            itemId = dao.getItems(playlistId = playlistId).first().id,
            playedAt = 123,
        )

        dao.replaceM3UItems(
            playlistId = playlistId,
            items = listOf(
                PlaylistItemEntity(
                    playlistId = 0,
                    uri = "https://example.com/new",
                    position = 0,
                    title = "New",
                ),
                PlaylistItemEntity(
                    playlistId = 0,
                    uri = "https://example.com/one",
                    position = 1,
                    title = "After",
                    tvgLogo = "https://example.com/logo.png",
                    duration = 42,
                    groupTitle = "News",
                ),
            ),
            refreshedAt = 999,
        )

        val playlist = dao.getPlaylist(playlistId = playlistId)
        assertEquals(
            999L,
            playlist?.playlist?.lastRefreshedAt,
        )
        assertEquals(
            listOf(
                "https://example.com/new",
                "https://example.com/one",
            ),
            playlist?.items?.sortedBy { it.position }?.map { it.uri },
        )
        val retained = playlist?.items?.single { it.uri.endsWith(suffix = "/one") }
        assertEquals(
            "After",
            retained?.title,
        )
        assertEquals(
            "https://example.com/logo.png",
            retained?.tvgLogo,
        )
        assertEquals(
            42,
            retained?.duration,
        )
        assertEquals(
            "News",
            retained?.groupTitle,
        )
        assertEquals(
            123L,
            retained?.lastPlayedAt,
        )
    }

    @Test
    fun missingMediaCleanupIgnoresLinkedPlaylists() = runTest {
        val linkedId = dao.createM3UPlaylist(
            playlist = PlaylistEntity(
                name = "Channels",
                type = "M3U_URL",
                source = "https://example.com/list.m3u",
            ),
            items = listOf(
                element = PlaylistItemEntity(
                    playlistId = 0,
                    uri = "https://example.com/live",
                    position = 0,
                ),
            ),
        )

        dao.removeMissingLocalItems(existingUris = emptySet())

        assertEquals(
            listOf(element = "https://example.com/live"),
            dao.getItems(playlistId = linkedId).map { it.uri },
        )
    }

    @Test
    fun deletingPlaylistEntityCascadesThroughForeignKey() = runTest {
        val playlistId = dao.insertPlaylist(playlist = PlaylistEntity(name = "Movies"))
        dao.addItems(
            playlistId = playlistId,
            uris = listOf(element = "content://one"),
        )

        dao.deletePlaylist(playlistId = playlistId)

        assertEquals(
            emptyList<Any>(),
            dao.getItems(playlistId = playlistId),
        )
    }
}
