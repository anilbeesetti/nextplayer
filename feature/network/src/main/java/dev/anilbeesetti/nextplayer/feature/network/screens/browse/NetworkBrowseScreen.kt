package dev.anilbeesetti.nextplayer.feature.network.screens.browse

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.common.Utils
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.NetworkFile
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionBottomSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionFirstTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.MediaListItemSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.MediaQuickSettingsSheet
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.TopAppBarActionStyle
import dev.anilbeesetti.nextplayer.core.ui.components.VideoTitle
import dev.anilbeesetti.nextplayer.core.ui.components.mediaListItemShapes
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.components.rememberScrollToTopOnSort
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListDescriptionStyle
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListTitleStyle
import java.util.Date

@Composable
fun NetworkBrowseScreen(viewModel: NetworkBrowseViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    NetworkBrowseScreenContent(
        state = state,
        onAction = viewModel::onAction,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NetworkBrowseScreenContent(
    state: NetworkBrowseUiState,
    onAction: (NetworkBrowseAction) -> Unit,
) {
    var showQuickSettings by rememberSaveable { mutableStateOf(value = false) }
    val sort = Sort(
        state.preferences.networkSortBy,
        state.preferences.networkSortOrder,
    )
    val gridState = rememberLazyGridState()
    val scrollToTopOnSort = rememberScrollToTopOnSort(
        appliedSort = state.appliedSort,
        state = gridState,
    )
    val isGrid = state.preferences.networkMediaLayoutMode == MediaLayoutMode.GRID
    val context = LocalContext.current
    val isTv = remember { context.isTelevision }
    val canPlayAll = !state.isLoading && state.error == null &&
        state.files.any { !it.isDirectory }

    Scaffold(
        contentWindowInsets = playbackScreenInsets(),
        topBar = {
            NextTopAppBar(
                title = state.title,
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = {
                            onAction(NetworkBrowseAction.NavigateUp)
                        },
                        modifier = Modifier.tvFocusRing(),
                    ) {
                        Icon(
                            imageVector = NextIcons.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_up),
                        )
                    }
                },
                actions = {
                    NextTopAppBarAction(
                        onClick = { showQuickSettings = true },
                        style = if (canPlayAll) {
                            TopAppBarActionStyle.PLAIN
                        } else {
                            TopAppBarActionStyle.TONAL
                        },
                        modifier = Modifier.tvFocusRing(),
                    ) {
                        Icon(
                            NextIcons.Sort,
                            contentDescription = stringResource(R.string.quick_settings),
                        )
                    }

                    if (canPlayAll) {
                        NextTopAppBarAction(
                            onClick = { onAction(NetworkBrowseAction.PlayAll) },
                            style = TopAppBarActionStyle.TONAL,
                            modifier = Modifier.tvFocusRing(),
                        ) {
                            Icon(
                                NextIcons.Play,
                                contentDescription = stringResource(R.string.play_all),
                            )
                        }
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { scaffoldPadding ->
        when {
            state.isLoading -> {
                Box(
                    Modifier.fillMaxSize().padding(paddingValues = scaffoldPadding),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            }

            state.error != null -> {
                val error = state.error
                Column(
                    modifier = Modifier.fillMaxSize().padding(
                        paddingValues = scaffoldPadding,
                    ).padding(horizontal = 32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.failed_to_load_folder),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = if (error.hostKeyMismatch != null) {
                            stringResource(R.string.host_key_mismatch)
                        } else {
                            error.message ?: stringResource(R.string.connection_failed)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    error.hostKeyMismatch?.let { mismatch ->
                        Spacer(Modifier.size(4.dp))
                        SelectionContainer {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.ssh_host_key_trusted_fingerprint,
                                        mismatch.trustedFingerprint,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.ssh_host_key_presented_fingerprint,
                                        mismatch.presentedFingerprint,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.size(16.dp))
                    Button(onClick = {
                        onAction(NetworkBrowseAction.Retry)
                    }) { Text(text = stringResource(R.string.retry)) }
                }
            }

            else -> {
                val containerModifier = Modifier
                    .fillMaxSize()
                    .padding(scaffoldPadding.copy(bottom = 0.dp))
                    .clip(NextListBackgroundShape)
                    .background(MaterialTheme.colorScheme.background)

                BoxWithConstraints(modifier = containerModifier) {
                    val horizontalPadding = 8.dp
                    val gridSpacing = 2.dp
                    val itemSpacing = if (isGrid) gridSpacing else MediaListItemSpacing
                    val headerBottomPadding = ListSectionBottomSpacing + gridSpacing - itemSpacing
                    val availableWidth = maxWidth - horizontalPadding * 2 - itemSpacing
                    val folderMinWidth = if (isTv) 160.dp else 90.dp
                    val videoMinWidth = if (isTv) 240.dp else 130.dp
                    val folderColumns = if (isGrid) {
                        (availableWidth / folderMinWidth).toInt().coerceAtLeast(
                            minimumValue = 1,
                        )
                    } else {
                        1
                    }
                    val videoColumns = if (isGrid) {
                        (availableWidth / videoMinWidth).toInt().coerceAtLeast(
                            minimumValue = 1,
                        )
                    } else {
                        1
                    }
                    // A common column count lets folder and video tiles have different widths.
                    val columns = folderColumns * videoColumns
                    val (folders, videos) = state.files.partition { it.isDirectory }

                    if (state.files.isEmpty()) {
                        NextEmptyState(
                            icon = NextIcons.Folder,
                            title = stringResource(R.string.empty_folder),
                            modifier = Modifier.fillMaxSize()
                                .padding(bottom = scaffoldPadding.calculateBottomPadding()),
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(count = columns),
                            state = gridState,
                            modifier = Modifier
                                .fillMaxSize()
                                .tvListFocus(),
                            contentPadding = PaddingValues(
                                start = horizontalPadding,
                                end = horizontalPadding,
                                top = 8.dp,
                                bottom = scaffoldPadding.calculateBottomPadding() + 16.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(space = itemSpacing),
                            horizontalArrangement = Arrangement.spacedBy(space = itemSpacing),
                        ) {
                            listOf(
                                R.string.folders to folders,
                                R.string.videos to videos,
                            ).filter { (_, files) -> files.isNotEmpty() }
                                .forEachIndexed { sectionIndex, (title, files) ->
                                    item(span = { GridItemSpan(currentLineSpan = maxLineSpan) }) {
                                        ListSectionTitle(
                                            bottomPadding = headerBottomPadding,
                                            modifier = Modifier.padding(
                                                top = if (sectionIndex == 0) {
                                                    ListSectionFirstTopSpacing
                                                } else {
                                                    ListSectionTopSpacing - itemSpacing
                                                },
                                            ),
                                            text =
                                                stringResource(id = title) + " (${files.size})",
                                        )
                                    }
                                    itemsIndexed(
                                        items = files,
                                        key = { _, file -> file.path },
                                        span = { _, file ->
                                            GridItemSpan(
                                                currentLineSpan = if (file.isDirectory) {
                                                    videoColumns
                                                } else {
                                                    folderColumns
                                                },
                                            )
                                        },
                                    ) { index, file ->
                                        val recentPath = state.recentlyPlayedPath
                                        val folderPath = "${file.path.trimEnd('/')}/"
                                        val isRecentlyPlayed = recentPath == file.path ||
                                            (
                                                file.isDirectory &&
                                                    recentPath?.startsWith(prefix = folderPath) ==
                                                    true
                                                )
                                        val history = state.playbackHistory[file.path]
                                        NetworkFileItem(
                                            file = file,
                                            isGrid = isGrid,
                                            isFirstItem = index == 0,
                                            isLastItem = index == files.lastIndex,
                                            isRecentlyPlayed =
                                                state.preferences.markLastPlayedMedia &&
                                                    isRecentlyPlayed,
                                            playedPercentage =
                                                history?.playedPercentage
                                                    ?.takeIf {
                                                        state.preferences.showPlayedProgress
                                                    },
                                            onClick = {
                                                if (file.isDirectory) {
                                                    onAction(
                                                        NetworkBrowseAction.OpenFolder(file = file),
                                                    )
                                                } else {
                                                    onAction(
                                                        NetworkBrowseAction.PlayVideo(file = file),
                                                    )
                                                }
                                            },
                                        )
                                    }
                                }
                        }
                    }
                }
            }
        }
    }
    if (showQuickSettings) {
        MediaQuickSettingsSheet(
            layoutMode = state.preferences.networkMediaLayoutMode,
            sort = sort,
            onSortChange = scrollToTopOnSort,
            sortOptions = listOf(
                Sort.By.TITLE,
                Sort.By.DATE,
                Sort.By.SIZE,
            ),
            onDismiss = { showQuickSettings = false },
            onChange = { layout, sort ->
                onAction(
                    NetworkBrowseAction.UpdateQuickSettings(
                        layoutMode = layout,
                        sort = sort,
                    ),
                )
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NetworkFileItem(
    file: NetworkFile,
    isGrid: Boolean,
    isFirstItem: Boolean,
    isLastItem: Boolean,
    isRecentlyPlayed: Boolean,
    playedPercentage: Float?,
    onClick: () -> Unit,
) {
    NextSegmentedListItem(
        modifier = if (isGrid) Modifier.width(IntrinsicSize.Min) else Modifier,
        contentPadding = PaddingValues(8.dp),
        shapes = if (isGrid) ListItemDefaults.shapes() else mediaListItemShapes(),
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        onClick = onClick,
        colors = ListItemDefaults.segmentedColors(
            contentColor = if (isRecentlyPlayed) {
                MaterialTheme.colorScheme.primary
            } else {
                ListItemDefaults.segmentedColors().contentColor
            },
            supportingContentColor = if (isRecentlyPlayed) {
                MaterialTheme.colorScheme.primary
            } else {
                ListItemDefaults.segmentedColors().supportingContentColor
            },
        ),
        leadingContent = if (isGrid) {
            null
        } else {
            {
                NetworkFileThumbnail(
                    file = file,
                    playedPercentage = playedPercentage,
                    isGrid = false,
                )
            }
        },
        content = {
            if (isGrid) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    NetworkFileThumbnail(
                        file = file,
                        playedPercentage = playedPercentage,
                        isGrid = true,
                    )
                    VideoTitle(
                        text = file.name,
                        style = mediaListTitleStyle.copy(
                            lineBreak = LineBreak.Heading,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
            } else {
                VideoTitle(
                    text = file.name,
                    style = mediaListTitleStyle,
                )
            }
        },
        // Secondary line: size for videos, last-modified date for folders.
        supportingContent = when {
            isGrid -> null

            !file.isDirectory && file.size > 0 -> {
                { SupportingText(Utils.formatFileSize(file.size)) }
            }

            file.isDirectory && file.modified != null -> {
                val modified = file.modified!!
                { SupportingText(text = formatModifiedDate(millis = modified)) }
            }

            else -> null
        },
    )
}

@Composable
private fun NetworkFileThumbnail(file: NetworkFile, playedPercentage: Float?, isGrid: Boolean) {
    if (file.isDirectory) {
        Box(
            modifier = if (isGrid) Modifier else Modifier.padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(id = R.drawable.folder_thumb),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .width(
                        width = if (isGrid) {
                            min(
                                90.dp,
                                b = LocalConfiguration.current.screenWidthDp.dp * 0.3f,
                            )
                        } else {
                            72.dp
                        },
                    )
                    .aspectRatio(ratio = 20 / 17f),
            )
        }
    } else {
        Box(
            modifier = Modifier
                .then(other = if (isGrid) Modifier.fillMaxWidth() else Modifier.width(86.dp))
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp))
                .aspectRatio(ratio = 16f / 10f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NextIcons.Video,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.surfaceColorAtElevation(100.dp),
                modifier = Modifier.fillMaxSize(fraction = 0.5f),
            )
            if (playedPercentage != null) {
                if (isGrid) {
                    Box(
                        modifier = Modifier.height(
                            4.dp,
                        ).fillMaxWidth().align(Alignment.BottomCenter),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize().background(
                                MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(
                                    playedPercentage.coerceIn(
                                        minimumValue = 0f,
                                        maximumValue = 1f,
                                    ),
                                )
                                .fillMaxHeight()
                                .clip(shape = CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                } else {
                    LinearProgressIndicator(
                        progress = {
                            playedPercentage.coerceIn(
                                minimumValue = 0f,
                                maximumValue = 1f,
                            )
                        },
                        modifier = Modifier.align(
                            Alignment.BottomCenter,
                        ).fillMaxWidth().height(4.dp),
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportingText(text: String) {
    Text(
        text = text,
        style = mediaListDescriptionStyle,
    )
}

@Composable
private fun formatModifiedDate(millis: Long): String {
    val context = LocalContext.current
    return remember(millis) { DateFormat.getMediumDateFormat(context).format(Date(millis)) }
}
