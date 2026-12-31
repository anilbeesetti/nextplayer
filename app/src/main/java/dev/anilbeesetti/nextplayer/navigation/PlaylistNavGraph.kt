package dev.anilbeesetti.nextplayer.navigation

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import dev.anilbeesetti.nextplayer.PlaylistShortcut
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.utils.PlaylistPlaybackContract
import dev.anilbeesetti.nextplayer.feature.playlist.navigation.PlaylistDetailRoute
import dev.anilbeesetti.nextplayer.feature.playlist.navigation.PlaylistListRoute
import dev.anilbeesetti.nextplayer.feature.playlist.navigation.navigateToPlaylistDetail
import dev.anilbeesetti.nextplayer.feature.playlist.navigation.playlistDetailEntry
import dev.anilbeesetti.nextplayer.feature.playlist.navigation.playlistListEntry
import dev.anilbeesetti.nextplayer.settings.navigation.navigateToSettings

fun EntryProviderScope<NavKey>.playlistNavGraph(
    context: Context,
    backStack: NavBackStack<NavKey>,
) {
    playlistListEntry(
        onPlaylistClick = backStack::navigateToPlaylistDetail,
        onSettingsClick = backStack::navigateToSettings,
    )

    playlistDetailEntry(
        onNavigateUp = { backStack.removeLastIfNotRoot() },
        onPlayPlaylist = { playlistId, startUri, itemId, shuffled ->
            context.startPlaylistPlayback(
                playlistId = playlistId,
                startUri = startUri,
                itemId = itemId,
                shuffled = shuffled,
            )
        },
        onPlaySelected = { playlistId, startUri, ids ->
            context.startPlaylistPlayback(
                playlistId = playlistId,
                startUri = startUri,
                itemId = ids.first(),
                selectedItemIds = ids,
            )
        },
        onAddToHomeScreen = if (PlaylistShortcut.isSupported(context = context)) {
            { playlist, artwork ->
                if (!PlaylistShortcut.requestPin(
                        context = context,
                        playlist = playlist,
                        artwork = artwork,
                    )
                ) {
                    Toast.makeText(
                        context,
                        R.string.playlist_shortcut_failed,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        } else {
            null
        },
    )
}

internal fun TopLevelNavState.openPlaylist(playlistId: Long) {
    val playlistStack = backStacks.getValue(key = PlaylistListRoute)
    playlistStack.clear()
    playlistStack.add(element = PlaylistListRoute)
    playlistStack.add(element = PlaylistDetailRoute(playlistId = playlistId))
    switchTo(route = PlaylistListRoute)
}

internal fun Context.startPlaylistPlayback(
    playlistId: Long,
    startUri: Uri,
    itemId: Long,
    shuffled: Boolean = false,
    selectedItemIds: LongArray? = null,
) {
    launchLibraryPlayback(
        playbackIntent(startUri).apply {
            selectedItemIds?.let {
                putExtra(
                    PlaylistPlaybackContract.EXTRA_SELECTED_ITEM_IDS,
                    it,
                )
            }
            if (shuffled) {
                putExtra(
                    PlaylistPlaybackContract.EXTRA_SHUFFLED,
                    true,
                )
            }
            putExtra(
                PlaylistPlaybackContract.EXTRA_PLAYLIST_ID,
                playlistId,
            )
            putExtra(
                PlaylistPlaybackContract.EXTRA_PLAYLIST_ITEM_ID,
                itemId,
            )
        },
    )
}
