package dev.anilbeesetti.nextplayer.feature.more.screens.more

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.requestFocusUntilLanded
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing

internal enum class MoreTab(@StringRes val label: Int) {
    Overview(R.string.more_overview),
    History(R.string.history),
    Trash(R.string.trash),
}

@Composable
internal fun MoreTabs(selectedTab: MoreTab, showTrash: Boolean, onSelect: (MoreTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val locale = LocalLocale.current.platformLocale
    val context = LocalContext.current
    val isTv = remember(context) { context.isTelevision }
    val selectedTabFocus = remember { FocusRequester() }
    LaunchedEffect(
        isTv,
        selectedTab,
    ) {
        if (isTv && selectedTab != MoreTab.Overview) {
            selectedTabFocus.requestFocusUntilLanded()
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer)
            .testTag("more_tabs")
            .selectableGroup()
            .horizontalScroll(rememberScrollState())
            .padding(
                horizontal = 17.dp,
                vertical = 3.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (tab in MoreTab.entries) {
            if (tab == MoreTab.Trash && !showTrash) continue
            val selected = tab == selectedTab
            val focusModifier = if (isTv && selected) {
                Modifier.focusRequester(selectedTabFocus)
            } else {
                Modifier
            }
            Box(
                modifier = focusModifier
                    .defaultMinSize(
                        minWidth = 80.dp,
                        minHeight = 48.dp,
                    )
                    .tvFocusRing(
                        isTv = isTv,
                        color = if (selected) colors.onPrimary else colors.primary,
                    )
                    .clip(CircleShape)
                    .background(if (selected) colors.primary else colors.surface)
                    .selectable(
                        selected = selected,
                        role = Role.Tab,
                        onClick = { onSelect(tab) },
                    )
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(tab.label).uppercase(locale),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) colors.onPrimary else colors.onSurface.copy(alpha = 0.9f),
                    maxLines = 1,
                )
            }
        }
    }
}
