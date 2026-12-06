package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextFilledTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextSearchTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.PickerEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.bottomSheetHorizontalInsets
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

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
    onCreatePlaylist: (String) -> Unit,
) {
    val searchState = rememberTextFieldState()
    var showCreateDialog by rememberSaveable { mutableStateOf(value = false) }

    val query = searchState.text.toString().trim()
    val matchingPlaylists = remember(
        playlists,
        query,
    ) {
        playlists.filter {
            it.name.contains(
                query,
                ignoreCase = true,
            )
        }
    }
    val listState = rememberLazyListState()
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
    ModalBottomSheet(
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
                onClick = { showCreateDialog = true },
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
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            if (matchingPlaylists.isEmpty() && !state.isSaving) {
                item {
                    if (playlists.isEmpty()) {
                        PickerEmptyState(
                            icon = NextIcons.Playlist,
                            title = stringResource(R.string.no_playlists_title),
                            description = stringResource(R.string.playlist_picker_empty_hint),
                        )
                    } else {
                        PickerEmptyState(
                            icon = NextIcons.Search,
                            title = stringResource(R.string.no_results_found),
                        )
                    }
                }
            }
            itemsIndexed(
                items = matchingPlaylists,
                key = { _, playlist -> playlist.id },
            ) { index, playlist ->
                NextSegmentedListItem(
                    enabled = !state.isSaving && state.hasVideos,
                    isFirstItem = index == 0,
                    isLastItem = index == matchingPlaylists.lastIndex,
                    onClick = { onPlaylistSelected(playlist.id) },
                    leadingContent = {
                        Icon(
                            imageVector = NextIcons.Playlist,
                            contentDescription = null,
                        )
                    },
                    supportingContent = {
                        Text(
                            text = pluralStringResource(
                                R.plurals.playlist_video_count,
                                playlist.itemCount,
                                playlist.itemCount,
                            ),
                        )
                    },
                    content = {
                        Text(
                            text = playlist.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
    }

    if (showCreateDialog) {
        val name = rememberTextFieldState()
        val trimmedName = name.text.toString().trim()
        val actionShapes = ButtonDefaults.shapes()
        NextDialog(
            onDismissRequest = {
                if (!state.isSaving) showCreateDialog = false
            },
            title = {
                Text(
                    text = stringResource(R.string.create_new_playlist),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
            },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NextFilledTextField(
                        state = name,
                        label = stringResource(R.string.playlist_name),
                        enabled = !state.isSaving,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.errorRes?.let { errorRes ->
                        Text(
                            text = stringResource(id = errorRes),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onCreatePlaylist(trimmedName) },
                    enabled = !state.isSaving && state.hasVideos && trimmedName.isNotEmpty(),
                    shapes = actionShapes,
                    modifier = Modifier.tvFocusRing(shape = actionShapes.shape),
                ) { Text(text = stringResource(R.string.create)) }
            },
            dismissButton = {
                FilledTonalButton(
                    onClick = { if (!state.isSaving) showCreateDialog = false },
                    enabled = !state.isSaving,
                    shapes = actionShapes,
                    modifier = Modifier.tvFocusRing(shape = actionShapes.shape),
                ) { Text(text = stringResource(R.string.cancel)) }
            },
        )
    }
}
