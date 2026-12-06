package dev.anilbeesetti.nextplayer.feature.playlist.screens.list

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UUrlProgress
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.BindTopLevelFab
import dev.anilbeesetti.nextplayer.core.ui.components.CreatePlaylistScreen
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextMoreButton
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenu
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenuItem
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistArtworkImage
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistDialog
import dev.anilbeesetti.nextplayer.core.ui.components.TopLevelFabKey
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy

@Composable
fun PlaylistListScreen(
    viewModel: PlaylistListViewModel,
    onAddToHomeScreen: ((PlaylistSummary) -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(key1 = viewModel) { viewModel.onAction(action = PlaylistUiAction.Synchronize) }

    PlaylistListScreenContent(
        state = state,
        onAction = viewModel::onAction,
        onAddToHomeScreen = onAddToHomeScreen,
    )
}

@Composable
internal fun PlaylistListScreenContent(
    state: PlaylistListUiState,
    onAction: (PlaylistUiAction) -> Unit = {},
    onAddToHomeScreen: ((PlaylistSummary) -> Unit)? = null,
) {
    val openM3UFileLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { onAction(PlaylistUiAction.LoadM3UFile(uri = it)) }
        }
    BindTopLevelFab(
        key = TopLevelFabKey.PLAYLISTS,
        icon = NextIcons.Add,
        onClick = { onAction(PlaylistUiAction.ShowCreationChooser) },
    )

    val navigationBottomPadding = LocalNavigationBottomPadding.current

    Scaffold(
        topBar = {
            NextTopAppBar(
                title = stringResource(R.string.playlists),
                fontWeight = FontWeight.Bold,
                actions = {
                    IconButton(
                        onClick = { onAction(PlaylistUiAction.OnSettingsClick) },
                        modifier = Modifier.tvFocusRing(),
                    ) {
                        Icon(
                            imageVector = NextIcons.Settings,
                            contentDescription = stringResource(R.string.settings),
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { scaffoldPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding.copy(bottom = 0.dp))
                .clip(
                    shape = RoundedCornerShape(
                        topStart = 24.dp,
                        topEnd = 24.dp,
                    ),
                )
                .background(MaterialTheme.colorScheme.background),
        ) {
            when (state.playlistsDataState) {
                is DataState.Loading -> {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                }

                is DataState.Error -> {
                    PlaylistListEmptyState(Modifier.fillMaxSize())
                }

                is DataState.Success -> {
                    val playlistList = state.playlistsDataState.value

                    if (playlistList.isEmpty()) {
                        PlaylistListEmptyState(Modifier.fillMaxSize())
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .tvListFocus(),
                            contentPadding = PaddingValues(8.dp).copy(
                                bottom =
                                    scaffoldPadding.calculateBottomPadding() +
                                        navigationBottomPadding + 96.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            itemsIndexed(
                                items = state.playlistsDataState.value,
                                key = { _, playlist -> playlist.id },
                            ) { index, playlist ->
                                PlaylistRow(
                                    playlist = playlist,
                                    isFirstItem = index == 0,
                                    isLastItem = index == state.playlistsDataState.value.lastIndex,
                                    onClick = {
                                        onAction(
                                            PlaylistUiAction.OnPlaylistClick(playlist = playlist),
                                        )
                                    },
                                    onRename = {
                                        onAction(
                                            PlaylistUiAction.ShowRenameDialogFor(
                                                playlist = playlist,
                                            ),
                                        )
                                    },
                                    onDelete = {
                                        onAction(
                                            PlaylistUiAction.ShowDeleteDialogFor(
                                                playlist = playlist,
                                            ),
                                        )
                                    },
                                    onAddToHomeScreen = onAddToHomeScreen?.let { { it(playlist) } },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    when (state.creationDialog) {
        PlaylistCreationDialog.NONE -> Unit

        PlaylistCreationDialog.CHOOSER -> CreationChooserDialog(
            onDismissRequest = { onAction(PlaylistUiAction.DismissCreation) },
            onCreateLocal = { onAction(PlaylistUiAction.ChooseLocalPlaylist) },
            onCreateUrl = { onAction(PlaylistUiAction.ChooseM3UUrl) },
            onCreateFile = {
                onAction(PlaylistUiAction.DismissCreation)
                openM3UFileLauncher.launch(input = M3U_MIME_TYPES)
            },
        )

        PlaylistCreationDialog.LOCAL_NAME -> CreatePlaylistScreen(
            title = stringResource(R.string.create_local_playlist),
            isSaving = state.saveActionState.isRunning,
            error = state.saveActionState.errorMessage,
            onDismissRequest = { onAction(PlaylistUiAction.DismissCreation) },
            videos = state.playlistVideos,
            onCreate = { name, artwork, videoUris ->
                onAction(
                    PlaylistUiAction.CreateLocal(
                        name = name,
                        artwork = artwork,
                        videoUris = videoUris,
                    ),
                )
            },
        )

        PlaylistCreationDialog.M3U_FILE_LOADING -> PlaylistDialog(
            title = stringResource(R.string.playlist_loading_m3u),
            onDismissRequest = { onAction(PlaylistUiAction.DismissCreation) },
        ) {
            M3ULoadingStatus(text = stringResource(R.string.playlist_reading_m3u_file))
            FilledTonalButton(
                onClick = { onAction(PlaylistUiAction.DismissCreation) },
                modifier = Modifier.align(Alignment.End).tvFocusRing(),
            ) { Text(text = stringResource(R.string.cancel)) }
        }

        PlaylistCreationDialog.M3U_REVIEW -> state.importedM3U?.let { imported ->
            CreatePlaylistScreen(
                title = stringResource(R.string.create_playlist),
                initialName = imported.playlist.playlistName,
                importedItems = imported.playlist.items,
                videos = emptyList(),
                isSaving = state.saveActionState.isRunning,
                error = state.saveActionState.errorMessage,
                onDismissRequest = { onAction(PlaylistUiAction.DismissCreation) },
                onCreate = { name, artwork, _ ->
                    onAction(
                        PlaylistUiAction.CreateImportedM3U(
                            name = name,
                            artwork = artwork,
                        ),
                    )
                },
            )
        }

        PlaylistCreationDialog.M3U_URL -> M3UUrlDialog(
            isSaving = state.saveActionState.isRunning,
            progress = state.m3uUrlProgress,
            error = state.saveActionState.errorMessage,
            onDismissRequest = { onAction(PlaylistUiAction.DismissCreation) },
            onConfirm = { onAction(PlaylistUiAction.LoadM3UUrl(url = it)) },
        )
    }

    state.showRenameDialogFor?.let { playlist ->
        PlaylistNameDialog(
            title = stringResource(R.string.rename_playlist),
            confirmLabel = stringResource(R.string.save),
            initialName = playlist.name,
            isSaving = state.saveActionState.isRunning,
            error = state.saveActionState.errorMessage,
            onDismissRequest = { onAction(PlaylistUiAction.DismissRenameDialog) },
            onConfirm = {
                onAction(
                    PlaylistUiAction.Rename(
                        playlist.id,
                        name = it,
                    ),
                )
            },
        )
    }

    state.showDeleteDialogFor?.let { playlist ->
        NextDialog(
            title = { Text(text = stringResource(R.string.delete_playlist)) },
            content = {
                Text(
                    text = stringResource(
                        R.string.delete_playlist_confirmation,
                        playlist.name,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onAction(PlaylistUiAction.Delete(playlist.id)) },
                    modifier = Modifier.tvFocusRing(),
                ) { Text(text = stringResource(R.string.delete)) }
            },
            onDismissRequest = { onAction(PlaylistUiAction.DismissDeleteDialog) },
            dismissButton = {
                TextButton(
                    onClick = { onAction(PlaylistUiAction.DismissDeleteDialog) },
                    modifier = Modifier.tvFocusRing(),
                ) { Text(text = stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun CreationChooserDialog(
    onDismissRequest: () -> Unit,
    onCreateLocal: () -> Unit,
    onCreateUrl: () -> Unit,
    onCreateFile: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    PlaylistDialog(
        title = stringResource(R.string.choose_playlist_type),
        onDismissRequest = onDismissRequest,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CreationChoice(
                label = stringResource(R.string.create_local_playlist),
                icon = NextIcons.Add,
                containerColor = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
                onClick = onCreateLocal,
            )
            CreationChoice(
                label = stringResource(R.string.add_m3u_url_playlist),
                icon = NextIcons.Link,
                containerColor = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
                onClick = onCreateUrl,
            )
            CreationChoice(
                label = stringResource(R.string.add_m3u_file_playlist),
                icon = NextIcons.FileOpen,
                containerColor = colors.tertiaryContainer,
                contentColor = colors.onTertiaryContainer,
                onClick = onCreateFile,
            )
        }
        TextButton(
            onClick = onDismissRequest,
            modifier = Modifier.align(Alignment.End).tvFocusRing(),
        ) {
            Text(text = stringResource(R.string.cancel))
        }
    }
}

@Composable
private fun CreationChoice(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        modifier = Modifier.fillMaxWidth().tvFocusRing(shape = shape),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .background(contentColor.copy(alpha = 0.12f))
                    .padding(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun M3UUrlDialog(
    isSaving: Boolean,
    progress: M3UUrlProgress?,
    error: String?,
    onDismissRequest: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var url by rememberSaveable { mutableStateOf(value = "") }
    val trimmedUrl = url.trim()
    val isValid = remember(trimmedUrl) { trimmedUrl.isHttpUrl() }
    val fieldShape = MaterialTheme.shapes.large
    val actionShapes = ButtonDefaults.shapes()

    PlaylistDialog(
        title = stringResource(R.string.new_m3u_playlist),
        onDismissRequest = onDismissRequest,
    ) {
        if (isSaving) {
            M3UUrlLoadingStatus(progress)
        } else {
            NextOutlinedTextField(
                value = url,
                onValueChange = { url = it },
                modifier = Modifier.fillMaxWidth().tvFocusRing(shape = fieldShape),
                label = { Text(text = stringResource(R.string.playlist_url)) },
                singleLine = true,
                shape = fieldShape,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                isError = error != null || (trimmedUrl.isNotEmpty() && !isValid),
                supportingText = {
                    when {
                        error != null -> Text(text = error)
                        trimmedUrl.isEmpty() -> Text(text = stringResource(R.string.url_required))
                        !isValid -> Text(text = stringResource(R.string.invalid_url))
                    }
                },
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                space = 8.dp,
                alignment = Alignment.End,
            ),
        ) {
            FilledTonalButton(
                onClick = onDismissRequest,
                shapes = actionShapes,
                modifier = Modifier.tvFocusRing(shape = actionShapes.shape),
            ) { Text(text = stringResource(R.string.cancel)) }
            if (!isSaving) {
                Button(
                    onClick = { if (isValid) onConfirm(trimmedUrl) },
                    enabled = isValid,
                    shapes = actionShapes,
                    modifier = Modifier.tvFocusRing(shape = actionShapes.shape),
                ) { Text(text = stringResource(R.string.playlist_load)) }
            }
        }
    }
}

@Composable
private fun M3UUrlLoadingStatus(progress: M3UUrlProgress?) {
    val percent = (progress as? M3UUrlProgress.Downloading)?.percent
    val status = when (progress) {
        null, M3UUrlProgress.Connecting -> R.string.playlist_connecting_m3u_url
        is M3UUrlProgress.Downloading -> R.string.playlist_downloading_m3u_url
        M3UUrlProgress.ReadingEntries -> R.string.playlist_reading_m3u_url
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (percent != null) {
            LinearProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(status),
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (percent != null) {
                Text(
                    text = stringResource(
                        R.string.playlist_download_percent,
                        percent,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun M3ULoadingStatus(text: String) {
    Column(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LoadingIndicator()
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    confirmLabel: String,
    isSaving: Boolean,
    error: String?,
    onDismissRequest: () -> Unit,
    onConfirm: (String) -> Unit,
    initialName: String = "",
) {
    var name by rememberSaveable(initialName) { mutableStateOf(value = initialName) }
    val trimmedName = name.trim()

    NextDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = title) },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NextOutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(text = stringResource(R.string.playlist_name)) },
                    enabled = !isSaving,
                    singleLine = true,
                    isError = error != null && trimmedName.isEmpty(),
                    supportingText = {
                        when {
                            error != null -> Text(text = error)

                            trimmedName.isEmpty() ->
                                Text(text = stringResource(R.string.name_required))
                        }
                    },
                )
                if (isSaving) {
                    Text(
                        text = stringResource(R.string.saving_playlist),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (trimmedName.isNotEmpty()) onConfirm(trimmedName)
                },
                enabled = !isSaving && trimmedName.isNotEmpty(),
                modifier = Modifier.tvFocusRing(),
            ) { Text(text = confirmLabel) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismissRequest,
                enabled = !isSaving,
                modifier = Modifier.tvFocusRing(),
            ) { Text(text = stringResource(R.string.cancel)) }
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlaylistRow(
    playlist: PlaylistSummary,
    isFirstItem: Boolean,
    isLastItem: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onAddToHomeScreen: (() -> Unit)?,
) {
    var menuExpanded by rememberSaveable { mutableStateOf(value = false) }
    val videoCount = pluralStringResource(
        R.plurals.playlist_video_count,
        playlist.itemCount,
        playlist.itemCount,
    )

    NextSegmentedListItem(
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
        leadingContent = {
            PlaylistArtworkImage(
                artwork = playlist.artwork,
                collageVideoUris = playlist.collageVideoUris,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .size(24.dp)
                    .clip(MaterialTheme.shapes.extraSmall),
            )
        },
        content = {
            Text(
                text = playlist.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = "${playlist.type.label()} · $videoCount",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            Box {
                NextMoreButton(
                    contentDescription = stringResource(R.string.playlist_actions),
                    onClick = { menuExpanded = true },
                )
                NextOverflowMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    onAddToHomeScreen?.let { addShortcut ->
                        NextOverflowMenuItem(
                            label = stringResource(R.string.add_to_home_screen),
                            icon = NextIcons.Home,
                            onClick = {
                                menuExpanded = false
                                addShortcut()
                            },
                        )
                    }
                    NextOverflowMenuItem(
                        label = stringResource(R.string.rename_playlist),
                        icon = NextIcons.Edit,
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                    )
                    NextOverflowMenuItem(
                        label = stringResource(R.string.delete),
                        icon = NextIcons.Delete,
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        },
    )
}

@Composable
private fun PlaylistType.label(): String = stringResource(
    id = when (this) {
        PlaylistType.LOCAL -> R.string.local_playlist
        PlaylistType.M3U_URL -> R.string.m3u_url_playlist
        PlaylistType.M3U_FILE -> R.string.m3u_file_playlist
    },
)

private fun String.isHttpUrl(): Boolean = runCatching {
    val uri = Uri.parse(this)
    (
        uri.scheme.equals(
            other = "http",
            ignoreCase = true,
        ) ||
            uri.scheme.equals(
                other = "https",
                ignoreCase = true,
            )
        ) && !uri.host.isNullOrBlank()
}.getOrDefault(defaultValue = false)

private val M3U_MIME_TYPES = arrayOf(
    "application/vnd.apple.mpegurl",
    "application/x-mpegURL",
    "audio/mpegurl",
    "audio/x-mpegurl",
    "text/plain",
    "application/octet-stream",
)

@Composable
private fun PlaylistListEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = NextIcons.Playlist,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.size(16.dp))
        Text(
            text = stringResource(R.string.no_playlists_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = stringResource(R.string.no_playlists_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
