package dev.anilbeesetti.nextplayer.feature.network.screens.list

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.model.NetworkConnection
import dev.anilbeesetti.nextplayer.core.model.NetworkProtocol
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.reversedCompat
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.BindTopLevelFab
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextMoreButton
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenu
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenuItem
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.TopLevelFabKey
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import kotlinx.coroutines.flow.first

@Composable
fun NetworkScreen(viewModel: NetworkViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    NetworkScreenContent(
        state = state,
        onAction = viewModel::onAction,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NetworkScreenContent(state: NetworkUiState, onAction: (NetworkAction) -> Unit) {
    var connectionToDelete by remember { mutableStateOf<NetworkConnection?>(value = null) }
    var streamUrl by rememberSaveable { mutableStateOf(value = "") }
    var showStreamDialog by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }
    var sortBy by rememberSaveable { mutableStateOf(Sort.By.TITLE) }
    var sortOrder by rememberSaveable { mutableStateOf(Sort.Order.ASCENDING) }
    val connectionListState = rememberLazyListState()
    val connections = remember(
        state.connections,
        sortBy,
        sortOrder,
    ) {
        val ascendingComparator = if (sortBy == Sort.By.DATE) {
            compareBy<NetworkConnection> { it.createdAt }.thenBy { it.id }
        } else {
            compareBy<NetworkConnection, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenBy { it.id }
        }
        val comparator = if (sortOrder == Sort.Order.ASCENDING) {
            ascendingComparator
        } else {
            ascendingComparator.reversedCompat()
        }
        state.connections.sortedWith(comparator)
    }
    val trimmedStreamUrl = streamUrl.trim()
    val streamFocusRequester = remember { FocusRequester() }

    val showEmptyState = state.connections.isEmpty() && !state.isLoading
    BindTopLevelFab(
        key = TopLevelFabKey.NETWORK,
        icon = NextIcons.Add,
        upFocusRequester = streamFocusRequester,
        onClick = { onAction(NetworkAction.AddConnection) },
    )
    val navigationBottomPadding = LocalNavigationBottomPadding.current

    Scaffold(
        topBar = {
            NextTopAppBar(
                title = stringResource(R.string.network),
                actions = {
                    NextTopAppBarAction(
                        onClick = {
                            onAction(NetworkAction.OpenSettings)
                        },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding.copy(bottom = 0.dp))
                .clip(NextListBackgroundShape)
                .background(MaterialTheme.colorScheme.background)
                .tvListFocus(),
        ) {
            NetworkListActions(
                onNew = { onAction(NetworkAction.AddConnection) },
                onStream = { showStreamDialog = true },
                onSort = { showSortSheet = true },
                streamFocusRequester = streamFocusRequester,
            )
            LazyColumn(
                state = connectionListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = 8.dp,
                    end = 12.dp,
                    bottom = scaffoldPadding.calculateBottomPadding() + navigationBottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (showEmptyState) {
                    item { NetworkEmptyState() }
                } else {
                    itemsIndexed(
                        items = connections,
                        key = { _, connection -> connection.id },
                    ) { index, connection ->
                        ConnectionItem(
                            connection = connection,
                            isFirstItem = index == 0,
                            isLastItem = index == connections.lastIndex,
                            onClick = { onAction(NetworkAction.OpenConnection(connection.id)) },
                            onEdit = { onAction(NetworkAction.EditConnection(connection.id)) },
                            onDelete = { connectionToDelete = connection },
                        )
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        NetworkSortSheet(
            sort = Sort(
                by = sortBy,
                order = sortOrder,
            ),
            onSortByChange = {
                if (sortBy != it) connectionListState.requestScrollToItem(0)
                sortBy = it
            },
            onOrderChange = {
                connectionListState.requestScrollToItem(0)
                sortOrder = it
            },
            onDismiss = { showSortSheet = false },
        )
    }

    if (showStreamDialog) {
        val fieldShape = MaterialTheme.shapes.large
        val actionShapes = ButtonDefaults.shapes()
        ExpressiveDialog(
            title = stringResource(R.string.network_stream),
            onDismissRequest = { showStreamDialog = false },
        ) {
            val urlFocusRequester = remember { FocusRequester() }
            val keyboardController = LocalSoftwareKeyboardController.current
            val windowInfo = LocalWindowInfo.current
            val isTv = LocalContext.current.isTelevision
            LaunchedEffect(Unit) {
                snapshotFlow { windowInfo.isWindowFocused }.first { it }
                if (urlFocusRequester.requestFocus() && !isTv) {
                    keyboardController?.show()
                }
            }

            NextOutlinedTextField(
                value = streamUrl,
                onValueChange = { streamUrl = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(urlFocusRequester)
                    .tvFocusRing(shape = fieldShape),
                label = { Text(text = stringResource(R.string.enter_a_network_url)) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.example_url),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                singleLine = true,
                shape = fieldShape,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    space = 8.dp,
                    alignment = Alignment.End,
                ),
            ) {
                FilledTonalButton(
                    onClick = { showStreamDialog = false },
                    shapes = actionShapes,
                    modifier = Modifier.tvFocusRing(shape = actionShapes.shape),
                ) { Text(text = stringResource(R.string.cancel)) }
                Button(
                    onClick = {
                        showStreamDialog = false
                        onAction(NetworkAction.OpenStream(trimmedStreamUrl.toUri()))
                    },
                    enabled = trimmedStreamUrl.isNotEmpty(),
                    shapes = actionShapes,
                    modifier = Modifier.tvFocusRing(shape = actionShapes.shape),
                ) { Text(text = stringResource(R.string.open_network_stream)) }
            }
        }
    }

    connectionToDelete?.let { connection ->
        val colors = MaterialTheme.colorScheme
        val useErrorContainer = colors.surface.luminance() < 0.5f
        val deleteContainerColor = if (useErrorContainer) colors.errorContainer else colors.error
        val deleteContentColor = if (useErrorContainer) colors.onErrorContainer else colors.onError
        ExpressiveDialog(
            title = stringResource(R.string.delete_connection),
            onDismissRequest = { connectionToDelete = null },
        ) {
            Text(
                text = stringResource(
                    R.string.delete_connection_confirmation,
                    connection.name,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    space = 8.dp,
                    alignment = Alignment.End,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = { connectionToDelete = null },
                    modifier = Modifier.tvFocusRing(),
                ) { Text(text = stringResource(R.string.cancel)) }
                Button(
                    onClick = {
                        onAction(NetworkAction.DeleteConnection(connection.id))
                        connectionToDelete = null
                    },
                    modifier = Modifier.tvFocusRing(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = deleteContainerColor,
                        contentColor = deleteContentColor,
                    ),
                ) { Text(text = stringResource(R.string.delete)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NetworkListActions(
    onNew: () -> Unit,
    onStream: () -> Unit,
    onSort: () -> Unit,
    streamFocusRequester: FocusRequester,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 14.dp,
                top = 13.dp,
                end = 14.dp,
                bottom = 8.dp,
            )
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            SplitButtonLayout(
                spacing = 4.dp,
                leadingButton = {
                    SplitButtonDefaults.TonalLeadingButton(
                        onClick = onNew,
                        modifier = Modifier.tvFocusRing(
                            shape = SplitButtonDefaults.leadingButtonShapesFor(
                                SplitButtonDefaults.SmallContainerHeight,
                            ).shape,
                        ),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.tertiaryContainer,
                            contentColor = colors.onTertiaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(
                            imageVector = NextIcons.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.new_connection_action),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                trailingButton = {
                    SplitButtonDefaults.TrailingButton(
                        onClick = onStream,
                        modifier = Modifier.focusRequester(streamFocusRequester).tvFocusRing(
                            shape = SplitButtonDefaults.trailingButtonShapesFor(
                                SplitButtonDefaults.SmallContainerHeight,
                            ).shape,
                        ),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.secondaryContainer,
                            contentColor = colors.onSecondaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(
                            imageVector = NextIcons.Link,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.stream_action),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            )
        }
        FilledTonalIconButton(
            onClick = onSort,
            modifier = Modifier.tvFocusRing().size(42.dp),
        ) {
            Icon(
                imageVector = NextIcons.Sort,
                contentDescription = stringResource(R.string.sort_by),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConnectionItem(
    connection: NetworkConnection,
    isFirstItem: Boolean,
    isLastItem: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by rememberSaveable { mutableStateOf(value = false) }

    val colors = MaterialTheme.colorScheme
    val protocolName = if (connection.protocol == NetworkProtocol.WEBDAV) {
        "WebDAV"
    } else {
        connection.protocol.name
    }

    NextSegmentedListItem(
        contentPadding = PaddingValues(12.dp),
        colors = ListItemDefaults.segmentedColors(containerColor = colors.surfaceContainerLow),
        shapes = ListItemDefaults.shapes(shape = MaterialTheme.shapes.small),
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        onClick = onClick,
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        color = colors.secondaryContainer,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = connection.protocol.icon(),
                    contentDescription = null,
                    tint = colors.onSecondaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        content = {
            Text(
                text = connection.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = "$protocolName · ${connection.host}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            Box {
                NextMoreButton(
                    contentDescription = stringResource(R.string.more),
                    onClick = { menuExpanded = true },
                )
                NextOverflowMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    NextOverflowMenuItem(
                        label = stringResource(R.string.edit),
                        icon = NextIcons.Edit,
                        onClick = {
                            menuExpanded = false
                            onEdit()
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
private fun NetworkEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(
            horizontal = 32.dp,
            vertical = 48.dp,
        ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = NextIcons.Network,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.size(16.dp))
        Text(
            text = stringResource(R.string.no_connections_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = stringResource(R.string.no_connections_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

internal fun NetworkProtocol.icon(): ImageVector = when (this) {
    NetworkProtocol.SMB -> NextIcons.FolderShared
    NetworkProtocol.FTP -> NextIcons.Transfer
    NetworkProtocol.SFTP -> NextIcons.Lock
    NetworkProtocol.WEBDAV -> NextIcons.Globe
}

@PreviewLightDark
@Composable
private fun NetworkScreenPreview() {
    NextPlayerTheme {
        NetworkScreenContent(
            state = NetworkUiState(
                connections = listOf(NetworkConnection.sample),
                isLoading = false,
            ),
            onAction = {},
        )
    }
}
