package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListDescriptionStyle
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListTitleStyle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlaylistTargetRow(
    playlist: PlaylistSummary,
    checked: Boolean,
    enabled: Boolean,
    isFirstItem: Boolean,
    isLastItem: Boolean,
    onToggle: () -> Unit,
    showVideoCount: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val shapes = groupedListItemShapes(
        shapes = mediaListItemShapes(),
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
    )
    SegmentedListItem(
        modifier = Modifier.fillMaxWidth().tvFocusRing(
            shape = shapes.shape,
            width = 2.dp,
        ),
        checked = checked,
        onCheckedChange = { onToggle() },
        enabled = enabled,
        shapes = shapes.copy(selectedShape = shapes.shape),
        contentPadding = PaddingValues(16.dp),
        colors = ListItemDefaults.segmentedColors(
            containerColor = colors.surfaceContainerHigh,
            contentColor = colors.onSurface,
            leadingContentColor = colors.onSurfaceVariant,
            supportingContentColor = colors.onSurfaceVariant,
            selectedContainerColor = colors.surfaceContainerHigh,
            selectedContentColor = colors.onSurface,
            selectedLeadingContentColor = colors.onSurfaceVariant,
            selectedSupportingContentColor = colors.onSurfaceVariant,
        ),
        leadingContent = { PlaylistRowArtwork(playlist) },
        supportingContent = if (showVideoCount) {
            {
                Text(
                    text = pluralStringResource(
                        R.plurals.playlist_video_count,
                        playlist.itemCount,
                        playlist.itemCount,
                    ),
                    style = mediaListDescriptionStyle,
                )
            }
        } else {
            null
        },
        trailingContent = {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
        },
        content = {
            Text(
                text = playlist.name,
                style = mediaListTitleStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlaylistTargetList(
    doneEnabled: Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    topPadding: Dp = 0.dp,
    compact: Boolean = false,
    content: LazyListScope.() -> Unit,
) {
    val buttonHeight = 56.dp
    // The sheet already consumes the IME inset. Leave the navigation bar in the list viewport.
    val navigationBarPadding = WindowInsets.navigationBars.exclude(WindowInsets.ime)
        .asPaddingValues().calculateBottomPadding()
    val buttonBottomMargin = navigationBarPadding + if (compact) 0.dp else 18.dp
    val shapes = ButtonDefaults.shapesFor(buttonHeight)
    val density = LocalDensity.current
    var measuredButtonHeight by remember(density) { mutableStateOf(buttonHeight) }
    Box(
        modifier = modifier.fillMaxWidth(),
        propagateMinConstraints = true,
    ) {
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxWidth()
                .nestedScroll(PlaylistTargetScrollConnection)
                .tvListFocus(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = topPadding,
                end = 16.dp,
                bottom = measuredButtonHeight + buttonBottomMargin + 8.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(MediaListItemSpacing),
            content = content,
        )
        Box(
            modifier = Modifier.matchParentSize(),
            contentAlignment = Alignment.BottomEnd,
        ) {
            Button(
                onClick = onDone,
                enabled = doneEnabled,
                shapes = shapes,
                modifier = Modifier
                    .padding(
                        end = 8.dp,
                        bottom = buttonBottomMargin,
                    )
                    .heightIn(min = buttonHeight)
                    .onSizeChanged { measuredButtonHeight = with(density) { it.height.toDp() } }
                    .tvFocusRing(shape = shapes.shape),
            ) {
                Icon(
                    imageVector = NextIcons.Check,
                    contentDescription = null,
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(text = stringResource(R.string.done))
            }
        }
    }
}

// Downward scroll left over at the top of the list would otherwise drag the sheet.
private object PlaylistTargetScrollConnection : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = Offset(
        x = 0f,
        y = available.y.coerceAtLeast(0f),
    )

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = Velocity(
        x = 0f,
        y = available.y.coerceAtLeast(0f),
    )
}
