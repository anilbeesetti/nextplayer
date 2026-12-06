package dev.anilbeesetti.nextplayer

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary

internal object PlaylistShortcut {
    private const val ACTION_OPEN_PLAYLIST = "dev.anilbeesetti.nextplayer.action.OPEN_PLAYLIST"
    private const val EXTRA_PLAYLIST_ID = "playlist_id"
    private const val ID_PREFIX = "playlist_"

    fun isSupported(context: Context): Boolean =
        ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    fun pinnedPlaylistIds(context: Context): Set<Long> {
        val shortcuts = try {
            ShortcutManagerCompat.getShortcuts(
                context,
                ShortcutManagerCompat.FLAG_MATCH_PINNED,
            )
        } catch (_: IllegalStateException) {
            // ShortcutManager is unavailable while the user profile is locked.
            return emptySet()
        }
        return shortcuts.mapNotNullTo(mutableSetOf()) { shortcut ->
            shortcut.id.takeIf {
                it.startsWith(ID_PREFIX)
            }?.removePrefix(ID_PREFIX)?.toLongOrNull()
        }
    }

    fun updatePinned(context: Context, playlist: PlaylistSummary, artwork: Bitmap?): Boolean {
        val shortcut = create(
            context,
            playlist,
            artwork,
            useDefaultIcon = false,
        )
        return try {
            ShortcutManagerCompat.updateShortcuts(
                context,
                listOf(shortcut),
            )
        } catch (_: IllegalStateException) {
            false
        }
    }

    fun requestPin(context: Context, playlist: PlaylistSummary, artwork: Bitmap? = null): Boolean =
        ShortcutManagerCompat.requestPinShortcut(
            context,
            create(
                context = context,
                playlist = playlist,
                artwork = artwork,
            ),
            null,
        )

    fun create(
        context: Context,
        playlist: PlaylistSummary,
        artwork: Bitmap? = null,
        useDefaultIcon: Boolean = true,
    ): ShortcutInfoCompat = ShortcutInfoCompat.Builder(
        context,
        shortcutId(playlist.id),
    )
        .setShortLabel(playlist.name)
        .setLongLabel(playlist.name)
        .setIcon(
            artwork?.let(IconCompat::createWithBitmap)
                ?: if (useDefaultIcon) {
                    IconCompat.createWithResource(
                        context,
                        R.mipmap.ic_launcher,
                    )
                } else {
                    null
                },
        )
        .setIntent(
            Intent(
                context,
                MainActivity::class.java,
            ).apply {
                action = ACTION_OPEN_PLAYLIST
                putExtra(
                    EXTRA_PLAYLIST_ID,
                    playlist.id,
                )
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
        )
        .build()

    private fun shortcutId(playlistId: Long): String = "$ID_PREFIX$playlistId"

    fun playlistId(intent: Intent): Long? = if (intent.action == ACTION_OPEN_PLAYLIST) {
        intent.getLongExtra(
            EXTRA_PLAYLIST_ID,
            -1,
        ).takeIf { it > 0 }
    } else {
        null
    }
}
