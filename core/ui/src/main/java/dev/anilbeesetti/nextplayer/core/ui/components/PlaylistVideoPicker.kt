package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.anilbeesetti.nextplayer.core.common.Utils
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@Composable
internal fun PlaylistVideoPicker(
    videos: List<Video>,
    selectedUris: List<String>,
    onToggle: (String) -> Unit,
    searchState: TextFieldState,
    enabled: Boolean,
    error: String?,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val query = searchState.text.toString().trim()
    val matches = remember(
        videos,
        query,
    ) {
        videos.filter {
            it.nameWithExtension.contains(
                query,
                ignoreCase = true,
            )
        }
    }
    val selected = remember(selectedUris) { selectedUris.toHashSet() }
    val listState = rememberLazyListState()
    LaunchedEffect(query) { listState.requestScrollToItem(0) }
    Column(modifier = modifier) {
        NextSearchTextField(
            state = searchState,
            label = stringResource(R.string.playlist_search_videos),
            modifier = Modifier.fillMaxWidth().padding(
                horizontal = 16.dp,
                vertical = 8.dp,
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
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.no_videos_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(
                    matches,
                    key = Video::uriString,
                ) { video ->
                    val checked = video.uriString in selected
                    val shape = MaterialTheme.shapes.small
                    val colors = MaterialTheme.colorScheme
                    val background by animateColorAsState(
                        targetValue = if (checked) {
                            colors.tertiaryContainer
                        } else {
                            colors.surfaceContainerLowest
                        },
                        label = "Video selection background",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusRing(shape = shape)
                            .clip(shape)
                            .background(background)
                            .toggleable(
                                value = checked,
                                enabled = enabled,
                                role = Role.Checkbox,
                                onValueChange = { onToggle(video.uriString) },
                            )
                            .padding(
                                horizontal = 12.dp,
                                vertical = 8.dp,
                            ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlaylistVideoThumbnail(
                            uri = video.uriString,
                            selected = checked,
                        )
                        Column {
                            Text(
                                text = video.displayName,
                                color = if (checked) {
                                    colors.onTertiaryContainer
                                } else {
                                    colors.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = Utils.formatDurationMillis(video.duration),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (checked) {
                                    colors.onTertiaryContainer
                                } else {
                                    colors.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistVideoThumbnail(uri: String, selected: Boolean) {
    Box(
        modifier = Modifier
            .size(
                width = 64.dp,
                height = 40.dp,
            )
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = NextIcons.Video,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(20.dp),
        )
        AsyncImage(
            model = uri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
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
