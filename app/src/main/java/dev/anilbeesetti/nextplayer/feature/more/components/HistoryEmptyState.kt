package dev.anilbeesetti.nextplayer.feature.more.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@Composable
internal fun HistoryEmptyState(isHistoryOff: Boolean, modifier: Modifier = Modifier) {
    NextEmptyState(
        icon = NextIcons.History,
        title = stringResource(
            if (isHistoryOff) R.string.watch_history_turned_off else R.string.no_watch_history,
        ),
        description = stringResource(
            if (isHistoryOff) R.string.history_paused_hint else R.string.history_empty_hint,
        ),
        modifier = modifier,
    )
}
