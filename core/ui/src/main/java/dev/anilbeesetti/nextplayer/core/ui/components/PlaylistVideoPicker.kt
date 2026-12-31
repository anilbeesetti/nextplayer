package dev.anilbeesetti.nextplayer.core.ui.components

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.common.Utils
import dev.anilbeesetti.nextplayer.core.model.M3UPlaylistItem
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListDescriptionStyle
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListTitleStyle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlaylistVideoPicker(
    videos: List<Video>,
    selectedUris: List<String>,
    onToggle: (String) -> Unit,
    searchState: TextFieldState,
    enabled: Boolean,
    error: String?,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier,
    searchTopPadding: Dp = 8.dp,
) {
    val query = searchState.text.toString().trim()
    val matches by produceState(
        initialValue = videos,
        videos,
        query,
    ) {
        value = searchPlaylistVideos(
            videos,
            query,
        )
    }
    val selected = remember(selectedUris) { selectedUris.toHashSet() }
    val listState = rememberLazyListState()
    val colors = MaterialTheme.colorScheme
    val itemColors = ListItemDefaults.segmentedColors(
        containerColor = colors.surfaceContainerLowest,
        selectedContainerColor = colors.secondaryContainer,
        selectedContentColor = colors.onSecondaryContainer,
    )
    val itemShapes = mediaListItemShapes()
    LaunchedEffect(query) { listState.requestScrollToItem(0) }
    Column(modifier = modifier) {
        NextSearchTextField(
            state = searchState,
            label = stringResource(R.string.playlist_search_videos),
            modifier = Modifier.fillMaxWidth().padding(
                start = 16.dp,
                top = searchTopPadding,
                end = 16.dp,
                bottom = 8.dp,
            ),
            showSearchIcon = true,
        )
        if (error != null) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        if (matches.isEmpty()) {
            NextEmptyState(
                icon = if (query.isEmpty()) NextIcons.Video else NextIcons.Search,
                title = stringResource(R.string.no_videos_found),
                description = if (query.isEmpty()) {
                    null
                } else {
                    stringResource(
                        R.string.no_results_hint,
                    )
                },
                modifier = Modifier.weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = bottomContentPadding),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                state = listState,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = 8.dp,
                    end = 16.dp,
                    bottom = bottomContentPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(MediaListItemSpacing),
            ) {
                itemsIndexed(
                    matches,
                    key = { _, video -> video.uriString },
                ) { index, video ->
                    val checked = video.uriString in selected
                    NextSegmentedListItem(
                        modifier = Modifier.fillMaxWidth().semantics {
                            role = Role.Checkbox
                            toggleableState = ToggleableState(checked)
                        },
                        selected = checked,
                        enabled = enabled,
                        isFirstItem = index == 0,
                        isLastItem = index == matches.lastIndex,
                        colors = itemColors,
                        shapes = itemShapes,
                        contentPadding = PaddingValues(8.dp),
                        onClick = { onToggle(video.uriString) },
                        leadingContent = {
                            PlaylistVideoThumbnail(
                                model = video.uriString,
                                selected = checked,
                            )
                        },
                        supportingContent = {
                            Text(
                                text = Utils.formatDurationMillis(video.duration),
                                style = mediaListDescriptionStyle,
                            )
                        },
                        content = {
                            VideoTitle(
                                text = video.displayName,
                                style = mediaListTitleStyle,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistVideoThumbnail(
    model: String?,
    selected: Boolean = false,
    contentScale: ContentScale = ContentScale.Crop,
) {
    Box(
        modifier = Modifier
            .size(
                width = 88.dp,
                height = 56.dp,
            )
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        PlaylistThumbnailImage(
            model = model,
            contentScale = contentScale,
        ) {
            Icon(
                imageVector = NextIcons.Video,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.matchParentSize(),
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(
                    MaterialTheme.colorScheme.scrim.copy(alpha = 0.48f),
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = NextIcons.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.animateEnterExit(
                        enter = scaleIn(initialScale = 0.7f),
                        exit = scaleOut(targetScale = 0.7f),
                    ),
                )
            }
        }
    }
}

@Composable
internal fun ImportedPlaylistPreview(
    items: List<M3UPlaylistItem>,
    error: String?,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val itemShapes = mediaListItemShapes()
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(MediaListItemSpacing),
        contentPadding = PaddingValues(
            start = 8.dp,
            top = 8.dp,
            end = 8.dp,
            bottom = bottomContentPadding,
        ),
    ) {
        if (error != null) {
            item {
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        itemsIndexed(items) { index, entry ->
            val uri = remember(entry.uri) { Uri.parse(entry.uri) }
            val title = entry.title ?: uri.lastPathSegment ?: uri.host.orEmpty()
            val duration = entry.duration.takeIf { it >= 0 }?.let {
                Utils.formatDurationMillis(it * 1_000L)
            }
            val details = listOfNotNull(
                entry.groupTitle,
                duration,
            ).joinToString(" · ")
            ListItem(
                shapes = groupedListItemShapes(
                    shapes = itemShapes,
                    isFirstItem = index == 0,
                    isLastItem = index == items.lastIndex,
                ),
                contentPadding = PaddingValues(
                    horizontal = 12.dp,
                    vertical = 8.dp,
                ),
                supportingContent = if (details.isNotEmpty()) {
                    {
                        Text(
                            text = details,
                            style = mediaListDescriptionStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    null
                },
                leadingContent = {
                    // shortcut: Use a placeholder for streams without artwork until bounded
                    // remote frame extraction is available.
                    val localVideo = uri.scheme == ContentResolver.SCHEME_CONTENT ||
                        uri.scheme == ContentResolver.SCHEME_FILE
                    PlaylistVideoThumbnail(
                        model = entry.tvgLogo ?: entry.uri.takeIf { localVideo },
                        contentScale = if (entry.tvgLogo != null) {
                            ContentScale.Fit
                        } else {
                            ContentScale.Crop
                        },
                    )
                },
            ) {
                VideoTitle(
                    text = title,
                    style = mediaListTitleStyle,
                )
            }
        }
    }
}
