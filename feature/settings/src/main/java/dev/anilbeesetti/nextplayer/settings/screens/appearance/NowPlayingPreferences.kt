package dev.anilbeesetti.nextplayer.settings.screens.appearance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.MiniPlayerProgressStyle
import dev.anilbeesetti.nextplayer.core.model.SeekbarStyle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.seekbarStyleLabel
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.settings.composables.SingleChoicePreference

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NowPlayingPreferences(
    preferences: ApplicationPreferences,
    onAction: (AppearancePreferencesEvent) -> Unit,
) {
    ListSectionTitle(
        modifier = Modifier.padding(top = ListSectionTopSpacing),
        text = stringResource(R.string.now_playing),
    )
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SingleChoicePreference(
            title = stringResource(R.string.mini_player_progress),
            description = stringResource(R.string.mini_player_progress_description),
            icon = NextIcons.Timelapse,
            isFirstItem = true,
            options = MiniPlayerProgressStyle.entries,
            selectedOption = preferences.miniPlayerProgressStyle,
            onSelect = {
                onAction(AppearancePreferencesEvent.UpdateMiniPlayerProgressStyle(it))
            },
            label = {
                stringResource(
                    when (it) {
                        MiniPlayerProgressStyle.RING -> R.string.mini_player_progress_ring
                        MiniPlayerProgressStyle.FILL -> R.string.mini_player_progress_fill
                        MiniPlayerProgressStyle.LINE -> R.string.mini_player_progress_line
                        MiniPlayerProgressStyle.OFF -> R.string.off
                    },
                )
            },
        )
        SingleChoicePreference(
            title = stringResource(R.string.now_playing_seekbar_style),
            description = stringResource(R.string.now_playing_seekbar_style_description),
            icon = NextIcons.GraphicEq,
            isLastItem = true,
            options = SeekbarStyle.entries,
            selectedOption = preferences.nowPlayingSeekbarStyle,
            onSelect = {
                onAction(AppearancePreferencesEvent.UpdateNowPlayingSeekbarStyle(it))
            },
            label = { stringResource(it.seekbarStyleLabel) },
        )
    }
}
