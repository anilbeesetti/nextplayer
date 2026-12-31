package dev.anilbeesetti.nextplayer.navigation

import androidx.compose.runtime.mutableIntStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import dev.anilbeesetti.nextplayer.feature.playlist.navigation.PlaylistDetailRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopLevelNavigationTest {

    @Test
    fun topLevelDestinationsAreInOrder() {
        assertEquals(
            listOf(
                TopLevelDestination.MEDIA,
                TopLevelDestination.PLAYLISTS,
                TopLevelDestination.NETWORK,
                TopLevelDestination.MORE,
            ),
            TopLevelDestination.entries,
        )
    }

    @Test
    fun switchingTabsPreservesPlaylistDetailStack() {
        val stacks = TopLevelDestination.entries.associate { destination ->
            destination.route to NavBackStack<NavKey>(destination.route)
        }
        val state = TopLevelNavState(
            destinations = TopLevelDestination.entries,
            backStacks = stacks,
            selectedIndexState = mutableIntStateOf(value = 0),
        )
        val playlistStack = stacks.getValue(TopLevelDestination.PLAYLISTS.route)

        state.switchTo(TopLevelDestination.PLAYLISTS.route)
        playlistStack += PlaylistDetailRoute(playlistId = 7)
        state.switchTo(TopLevelDestination.MEDIA.route)
        state.switchTo(TopLevelDestination.PLAYLISTS.route)

        assertEquals(
            listOf(
                TopLevelDestination.PLAYLISTS.route,
                PlaylistDetailRoute(playlistId = 7),
            ),
            state.currentStack,
        )
    }

    @Test
    fun inAppBackEndsAtTheVideosRoot() {
        val stacks = TopLevelDestination.entries.associate { destination ->
            destination.route to NavBackStack<NavKey>(destination.route)
        }
        val state = TopLevelNavState(
            destinations = TopLevelDestination.entries,
            backStacks = stacks,
            selectedIndexState = mutableIntStateOf(value = 0),
        )

        assertFalse(state.hasInAppBackDestination)

        state.currentStack += PlaylistDetailRoute(playlistId = 7)
        assertTrue(state.hasInAppBackDestination)
        state.goBack()
        assertFalse(state.hasInAppBackDestination)

        state.switchTo(TopLevelDestination.PLAYLISTS.route)
        assertTrue(state.hasInAppBackDestination)
        state.goBack()
        assertFalse(state.hasInAppBackDestination)
    }

    @Test
    fun shortcutSelectsPlaylistAndReplacesPreviousPlaylistStack() {
        val stacks = TopLevelDestination.entries.associate { destination ->
            destination.route to NavBackStack<NavKey>(destination.route)
        }
        val state = TopLevelNavState(
            destinations = TopLevelDestination.entries,
            backStacks = stacks,
            selectedIndexState = mutableIntStateOf(value = 0),
        )
        stacks.getValue(
            TopLevelDestination.PLAYLISTS.route,
        ).add(element = PlaylistDetailRoute(playlistId = 7))
        state.switchTo(TopLevelDestination.NETWORK.route)

        state.openPlaylist(playlistId = 42)
        state.openPlaylist(playlistId = 42)

        assertEquals(
            TopLevelDestination.PLAYLISTS.route,
            state.topLevelRoute,
        )
        assertEquals(
            listOf(
                TopLevelDestination.PLAYLISTS.route,
                PlaylistDetailRoute(playlistId = 42),
            ),
            state.currentStack,
        )
        state.goBack()
        assertEquals(
            listOf(TopLevelDestination.PLAYLISTS.route),
            state.currentStack,
        )
        state.goBack()
        assertEquals(
            TopLevelDestination.MEDIA.route,
            state.topLevelRoute,
        )
    }

    @Test
    fun topLevelContentKeysContainsDestinations() {
        val stacks = TopLevelDestination.entries.associate { destination ->
            destination.route to NavBackStack<NavKey>(destination.route)
        }
        val state = TopLevelNavState(
            destinations = TopLevelDestination.entries,
            backStacks = stacks,
            selectedIndexState = mutableIntStateOf(value = 0),
        )
        val provider = entryProvider<NavKey> {
            TopLevelDestination.entries.forEach { destination ->
                entry(key = destination.route) {}
            }
        }
        for (dest in TopLevelDestination.entries) {
            assertTrue(state.topLevelContentKeys.contains(dest.route))
            assertTrue(state.topLevelContentKeys.contains(provider(dest.route).contentKey))
        }
    }
}
