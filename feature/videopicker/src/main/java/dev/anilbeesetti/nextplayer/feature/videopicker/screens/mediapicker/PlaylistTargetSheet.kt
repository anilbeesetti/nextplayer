package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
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
    var searchText by rememberSaveable { mutableStateOf("") }
    var showCreateDialog by rememberSaveable { mutableStateOf(value = false) }

    if (showCreateDialog) {
        var name by rememberSaveable { mutableStateOf(value = "") }
        val trimmedName = name.trim()
        NextDialog(
            onDismissRequest = {
                if (!state.isSaving) showCreateDialog = false
            },
            title = { Text(text = stringResource(R.string.create_new_playlist)) },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NextOutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(text = stringResource(R.string.playlist_name)) },
                        enabled = !state.isSaving,
                        singleLine = true,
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
                TextButton(
                    onClick = { onCreatePlaylist(trimmedName) },
                    enabled = !state.isSaving && state.hasVideos && trimmedName.isNotEmpty(),
                    modifier = Modifier.tvFocusRing(),
                ) { Text(text = stringResource(R.string.create)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!state.isSaving) showCreateDialog = false },
                    enabled = !state.isSaving,
                    modifier = Modifier.tvFocusRing(),
                ) { Text(text = stringResource(R.string.cancel)) }
            },
        )
        return
    }

    val query = searchText.trim()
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
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                .union(WindowInsets.ime)
        },
    ) {
        Text(
            text = stringResource(R.string.choose_playlist),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = 12.dp)
                .semantics { heading() },
        )
        NextOutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            label = { Text(text = stringResource(R.string.search_playlists)) },
            singleLine = true,
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp)
                .tvFocusRing(shape = CircleShape),
            trailingIcon = {
                if (searchText.isNotEmpty()) {
                    IconButton(onClick = { searchText = "" }) {
                        Icon(
                            imageVector = NextIcons.Close,
                            contentDescription = stringResource(R.string.clear_search),
                        )
                    }
                }
            },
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
                .weight(
                    weight = 1f,
                    fill = false,
                )
                .tvListFocus(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                bottom = 16.dp +
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item {
                FilledTonalButton(
                    onClick = { showCreateDialog = true },
                    enabled = !state.isSaving && state.hasVideos,
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .tvFocusRing(),
                ) {
                    Icon(
                        imageVector = NextIcons.Add,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(text = stringResource(R.string.create_new_playlist))
                }
            }
            if (matchingPlaylists.isEmpty() && !state.isSaving) {
                item {
                    PlaylistPickerEmptyState(hasPlaylists = playlists.isNotEmpty())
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
}

@Composable
private fun PlaylistPickerEmptyState(hasPlaylists: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 16.dp,
                vertical = 24.dp,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val waveColor = MaterialTheme.colorScheme.primaryContainer
        Canvas(
            modifier = Modifier
                .width(160.dp)
                .height(16.dp),
        ) {
            val halfWave = size.width / 8
            val wave = Path().apply {
                moveTo(
                    0f,
                    center.y,
                )
                repeat(8) { index ->
                    val controlY = if (index % 2 == 0) 0f else size.height
                    quadraticTo(
                        halfWave * (index + 0.5f),
                        controlY,
                        halfWave * (index + 1),
                        center.y,
                    )
                }
            }
            drawPath(
                path = wave,
                color = waveColor,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                ),
            )
        }
        Icon(
            imageVector = if (hasPlaylists) NextIcons.Search else NextIcons.Playlist,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Text(
            text = stringResource(
                if (hasPlaylists) R.string.no_results_found else R.string.no_playlists_title,
            ),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        if (!hasPlaylists) {
            Text(
                text = stringResource(R.string.playlist_picker_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
