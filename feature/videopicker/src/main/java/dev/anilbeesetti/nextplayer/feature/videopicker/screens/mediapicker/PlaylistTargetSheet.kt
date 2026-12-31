package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.MediaListItemSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.NextModalBottomSheet
import dev.anilbeesetti.nextplayer.core.ui.components.NextSearchTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistArtworkImage
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistEditorScreen
import dev.anilbeesetti.nextplayer.core.ui.components.bottomSheetHorizontalInsets
import dev.anilbeesetti.nextplayer.core.ui.components.mediaListItemShapes
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListDescriptionStyle
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListTitleStyle

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
internal fun PlaylistTargetSheet(
    playlists: List<PlaylistSummary>,
    state: AddToPlaylistState,
    onDismissRequest: () -> Unit,
    onPlaylistSelected: (Long) -> Unit,
    onSearch: (String) -> Unit,
    onOpenEditor: () -> Unit,
    onCloseEditor: () -> Unit,
    onCreatePlaylist: (String, PlaylistArtwork?, List<String>) -> Unit,
) {
    val pickerContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val searchState = rememberTextFieldState()
    val query = searchState.text.toString().trim()
    val listState = rememberLazyListState()
    LaunchedEffect(searchState) {
        snapshotFlow { searchState.text.toString() }.collect(onSearch)
    }
    LaunchedEffect(query) {
        listState.requestScrollToItem(0)
    }
    val isSaving by rememberUpdatedState(state.isSaving)
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        confirmValueChange = { it != SheetValue.Hidden || !isSaving },
        enabledValues = setOf(
            SheetValue.Hidden,
            SheetValue.Expanded,
        ),
    )
    NextModalBottomSheet(
        onDismissRequest = { if (!state.isSaving) onDismissRequest() },
        modifier = Modifier.statusBarsPadding(),
        sheetState = sheetState,
        sheetGesturesEnabled = !state.isSaving,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = !state.isSaving,
            shouldDismissOnClickOutside = !state.isSaving,
        ),
        contentWindowInsets = {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
                .union(bottomSheetHorizontalInsets())
                .union(WindowInsets.ime)
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 24.dp,
                    end = 16.dp,
                    bottom = 12.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.choose_playlist),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            val shape = RoundedCornerShape(26.dp)
            FilledTonalButton(
                onClick = onOpenEditor,
                enabled = !state.isSaving && state.hasVideos,
                modifier = Modifier
                    .heightIn(min = 42.dp)
                    .tvFocusRing(shape = shape),
                shape = shape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ),
                elevation = null,
                contentPadding = PaddingValues(
                    horizontal = 16.dp,
                    vertical = 10.dp,
                ),
            ) {
                Icon(
                    imageVector = NextIcons.PlaylistAdd,
                    contentDescription = stringResource(R.string.create_new_playlist),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.new_playlist_action),
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
        NextSearchTextField(
            state = searchState,
            label = stringResource(R.string.search_playlists),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = pickerContainerColor,
                unfocusedContainerColor = pickerContainerColor,
                disabledContainerColor = pickerContainerColor,
                focusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
        )
        state.errorRes?.let { errorRes ->
            Text(
                text = stringResource(errorRes),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
        if (state.isSaving) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .tvListFocus(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                bottom = 16.dp +
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(MediaListItemSpacing),
        ) {
            if (playlists.isEmpty() && !state.isSaving) {
                item {
                    if (query.isEmpty()) {
                        NextEmptyState(
                            modifier = Modifier.fillParentMaxHeight(),
                            icon = NextIcons.Playlist,
                            title = stringResource(R.string.no_playlists_title),
                            description = stringResource(R.string.playlist_picker_empty_hint),
                        )
                    } else {
                        NextEmptyState(
                            modifier = Modifier.fillParentMaxHeight(),
                            icon = NextIcons.Search,
                            title = stringResource(R.string.no_results_found),
                            description = stringResource(R.string.no_results_hint),
                        )
                    }
                }
            }
            itemsIndexed(
                items = playlists,
                key = { _, playlist -> playlist.id },
            ) { index, playlist ->
                NextSegmentedListItem(
                    shapes = mediaListItemShapes(),
                    enabled = !state.isSaving && state.hasVideos,
                    isFirstItem = index == 0,
                    isLastItem = index == playlists.lastIndex,
                    onClick = { onPlaylistSelected(playlist.id) },
                    colors = ListItemDefaults.segmentedColors(
                        containerColor = pickerContainerColor,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    leadingContent = {
                        PlaylistArtworkImage(
                            artwork = playlist.artwork,
                            collageVideoUris = playlist.collageVideoUris,
                            modifier = Modifier.size(24.dp).clip(MaterialTheme.shapes.extraSmall),
                        )
                    },
                    supportingContent = {
                        Text(
                            text = pluralStringResource(
                                R.plurals.playlist_video_count,
                                playlist.itemCount,
                                playlist.itemCount,
                            ),
                            style = mediaListDescriptionStyle,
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
        }
    }

    if (state.isEditing) {
        PlaylistEditorScreen(
            isSaving = state.isSaving,
            canCreate = state.hasVideos,
            error = state.errorRes?.let { stringResource(it) },
            onDismissRequest = onCloseEditor,
            onSubmit = onCreatePlaylist,
            videos = state.playlistVideos,
            initialVideoUris = state.initialVideoUris,
        )
    }
}
