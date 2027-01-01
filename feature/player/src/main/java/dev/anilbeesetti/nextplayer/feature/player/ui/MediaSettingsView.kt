package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.state.SubtitleOptionsEvent

@OptIn(UnstableApi::class)
@Composable
internal fun BoxScope.MediaSettingsView(
    show: Boolean,
    player: Player,
    onSelectAudioClick: () -> Unit,
    onSelectSubtitleClick: () -> Unit,
    onSubtitleOptionEvent: (SubtitleOptionsEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember(show) {
        mutableStateOf(0)
    }

    OverlayView(
        show = show,
        title = stringResource(R.string.media_settings),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(stringResource(R.string.quality))
                    },
                )

                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(stringResource(R.string.audio))
                    },
                )

                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        Text(stringResource(R.string.media_settings_subtitles))
                    },
                )
            }

            when (selectedTab) {
                0 -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Quality selection coming soon",
                        )
                    }
                }

                1 -> AudioTrackSelectorContent(
                    player = player,
                    onSelectAudioClick = onSelectAudioClick,
                    onDismiss = onDismiss,
                )

                2 -> SubtitleTrackSelectorContent(
                    player = player,
                    onSelectSubtitleClick = onSelectSubtitleClick,
                    onEvent = onSubtitleOptionEvent,
                    onDismiss = onDismiss,
                )
            }
        }
    }
}
