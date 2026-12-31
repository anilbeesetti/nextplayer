package dev.anilbeesetti.nextplayer.feature.network.screens.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.model.NetworkConnection
import dev.anilbeesetti.nextplayer.core.model.NetworkProtocol
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.BindTopLevelFab
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.TopLevelFabKey
import dev.anilbeesetti.nextplayer.core.ui.components.thenIf
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme

@Composable
fun NetworkScreen(viewModel: NetworkViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    NetworkScreenContent(
        state = state,
        onAction = viewModel::onAction,
    )
}

@Composable
internal fun NetworkScreenContent(state: NetworkUiState, onAction: (NetworkAction) -> Unit) {
    var connectionToDelete by remember { mutableStateOf<NetworkConnection?>(value = null) }
    var streamUrl by rememberSaveable { mutableStateOf(value = "") }
    var streamName by rememberSaveable { mutableStateOf(value = "") }
    var userAgent by rememberSaveable { mutableStateOf(value = "") }
    var cookies by rememberSaveable { mutableStateOf(value = "") }
    var referer by rememberSaveable { mutableStateOf(value = "") }
    var customHeaders by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    var showAddHeaderDialog by rememberSaveable { mutableStateOf(value = false) }
    val trimmedStreamUrl = streamUrl.trim()
    val fabUpFocusRequester = remember { FocusRequester() }

    val showEmptyState = state.connections.isEmpty() && !state.isLoading
    BindTopLevelFab(
        key = TopLevelFabKey.NETWORK,
        icon = NextIcons.Add,
        upFocusRequester = fabUpFocusRequester,
        onClick = { onAction(NetworkAction.AddConnection) },
    )
    val navigationBottomPadding = LocalNavigationBottomPadding.current

    Scaffold(
        topBar = {
            NextTopAppBar(
                title = stringResource(R.string.network),
                fontWeight = FontWeight.Bold,
                actions = {
                    IconButton(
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .tvListFocus(),
                contentPadding = PaddingValues(8.dp).copy(
                    bottom = scaffoldPadding.calculateBottomPadding() + navigationBottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item {
                    NetworkStreamCard(
                        url = streamUrl,
                        onUrlChange = { streamUrl = it },
                        name = streamName,
                        onNameChange = { streamName = it },
                        userAgent = userAgent,
                        onUserAgentChange = { userAgent = it },
                        cookies = cookies,
                        onCookiesChange = { cookies = it },
                        referer = referer,
                        onRefererChange = { referer = it },
                        customHeaders = customHeaders,
                        onAddHeaderClick = { showAddHeaderDialog = true },
                        onHeaderChange = { index, key, value ->
                            customHeaders = customHeaders.toMutableList().also {
                                it[index] = key to value
                            }
                        },
                        onRemoveHeader = { index ->
                            customHeaders = customHeaders.filterIndexed { i, _ -> i != index }
                        },
                        onOpenStream = {
                            val headers = buildStreamHeaders(
                                userAgent = userAgent,
                                cookies = cookies,
                                referer = referer,
                                customHeaders = customHeaders,
                            )

                            onAction(
                                NetworkAction.OpenStream(
                                    request = NetworkStreamRequest(
                                        uri = trimmedStreamUrl.toUri(),
                                        title = streamName.trim().takeIf { it.isNotEmpty() },
                                        headers = headers,
                                    ),
                                ),
                            )
                        },
                        enabled = trimmedStreamUrl.isNotEmpty(),
                        fabUpFocusRequester = fabUpFocusRequester,
                    )
                }

                if (showEmptyState) {
                    item { NetworkEmptyState() }
                } else {
                    itemsIndexed(
                        items = state.connections,
                        key = { _, connection -> connection.id },
                    ) { index, connection ->
                        ConnectionItem(
                            connection = connection,
                            isFirstItem = index == 0,
                            isLastItem = index == state.connections.lastIndex,
                            onClick = { onAction(NetworkAction.OpenConnection(connection.id)) },
                            onEdit = { onAction(NetworkAction.EditConnection(connection.id)) },
                            onDelete = { connectionToDelete = connection },
                        )
                    }
                }
            }
        }
    }

    connectionToDelete?.let { connection ->
        NextDialog(
            onDismissRequest = { connectionToDelete = null },
            title = { Text(text = stringResource(R.string.delete_connection)) },
            content = {
                Text(
                    text = stringResource(
                        R.string.delete_connection_confirmation,
                        connection.name,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAction(NetworkAction.DeleteConnection(connection.id))
                        connectionToDelete = null
                    },
                ) { Text(text = stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { connectionToDelete = null }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showAddHeaderDialog) {
        var headerKey by remember { mutableStateOf(value = "") }
        var headerValue by remember { mutableStateOf(value = "") }

        NextDialog(
            onDismissRequest = { showAddHeaderDialog = false },
            title = { Text(text = stringResource(R.string.add_custom_header)) },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NextOutlinedTextField(
                        value = headerKey,
                        onValueChange = { headerKey = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(text = stringResource(R.string.header_key)) },
                        singleLine = true,
                    )
                    NextOutlinedTextField(
                        value = headerValue,
                        onValueChange = { headerValue = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(text = stringResource(R.string.header_value)) },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val key = headerKey.trim()
                        val value = headerValue.trim()
                        if (key.isNotEmpty()) {
                            customHeaders = customHeaders + (key to value)
                            showAddHeaderDialog = false
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.add))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddHeaderDialog = false }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun NetworkStreamCard(
    modifier: Modifier = Modifier,
    url: String,
    onUrlChange: (String) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    userAgent: String,
    onUserAgentChange: (String) -> Unit,
    cookies: String,
    onCookiesChange: (String) -> Unit,
    referer: String,
    onRefererChange: (String) -> Unit,
    customHeaders: List<Pair<String, String>>,
    onAddHeaderClick: () -> Unit,
    onHeaderChange: (index: Int, key: String, value: String) -> Unit,
    onRemoveHeader: (index: Int) -> Unit,
    onOpenStream: () -> Unit,
    enabled: Boolean,
    fabUpFocusRequester: FocusRequester,
) {
    Column(
        modifier = modifier
            .clip(shape = RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.network_stream),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )

        // URL
        NetworkTextField(
            value = url,
            onValueChange = onUrlChange,
            modifier = Modifier
                .fillMaxWidth()
                .thenIf(condition = !enabled) {
                    focusRequester(focusRequester = fabUpFocusRequester)
                },
            label = { Text(text = stringResource(R.string.enter_media_url)) },
            singleLine = true,
        )

        Text(
            text = stringResource(R.string.example_url),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Name (optional)
        NetworkTextField(
            value = name,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = stringResource(R.string.stream_name_optional)) },
            singleLine = true,
        )

        // User-Agent (optional)
        NetworkTextField(
            value = userAgent,
            onValueChange = onUserAgentChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = stringResource(R.string.user_agent_optional)) },
            singleLine = true,
        )

        // Cookies (optional)
        NetworkTextField(
            value = cookies,
            onValueChange = onCookiesChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = stringResource(R.string.cookies_optional)) },
            singleLine = true,
        )

        // Referer (optional)
        NetworkTextField(
            value = referer,
            onValueChange = onRefererChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = stringResource(R.string.referer_optional)) },
            singleLine = true,
        )

        // Custom headers (optional)
        if (customHeaders.isNotEmpty()) {
            Text(
                text = stringResource(R.string.custom_headers),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            customHeaders.forEachIndexed { index, (key, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NetworkTextField(
                        value = key,
                        onValueChange = {
                            onHeaderChange(
                                index,
                                it,
                                value,
                            )
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text(text = stringResource(R.string.header_key)) },
                        singleLine = true,
                    )
                    NetworkTextField(
                        value = value,
                        onValueChange = {
                            onHeaderChange(
                                index,
                                key,
                                it,
                            )
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text(text = stringResource(R.string.header_value)) },
                        singleLine = true,
                    )
                    IconButton(onClick = { onRemoveHeader(index) }) {
                        Icon(
                            imageVector = NextIcons.Delete,
                            contentDescription = stringResource(R.string.delete),
                        )
                    }
                }
            }
        }

        TextButton(
            onClick = onAddHeaderClick,
            modifier = Modifier.align(Alignment.Start),
        ) {
            Icon(
                imageVector = NextIcons.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(text = stringResource(R.string.add_custom_header))
        }

        Button(
            onClick = onOpenStream,
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.End)
                .thenIf(condition = enabled) {
                    focusRequester(focusRequester = fabUpFocusRequester)
                },
        ) {
            Text(text = stringResource(R.string.open_network_stream))
        }
    }
}

@Composable
private fun NetworkTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
) {
    NextOutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        singleLine = singleLine,
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = { onValueChange("") },
                ) {
                    Icon(
                        imageVector = NextIcons.Close,
                        contentDescription = "Clear text",
                    )
                }
            }
        },
    )
}

private fun buildStreamHeaders(
    userAgent: String,
    cookies: String,
    referer: String,
    customHeaders: List<Pair<String, String>>,
): Map<String, String> {
    val headers = linkedMapOf<String, String>()

    fun addHeader(name: String, value: String, allowEmptyValue: Boolean = false) {
        val cleanName = name.trim()
        val cleanValue = value.trim()

        if (cleanName.isEmpty() || (!allowEmptyValue && cleanValue.isEmpty())) {
            return
        }

        val existingName = headers.keys.firstOrNull {
            it.equals(
                cleanName,
                ignoreCase = true,
            )
        }

        if (existingName != null) {
            headers.remove(existingName)
        }

        headers[cleanName] = cleanValue
    }

    addHeader(
        "User-Agent",
        userAgent,
    )
    addHeader(
        "Cookie",
        cookies,
    )
    addHeader(
        "Referer",
        referer,
    )

    customHeaders.forEach { (name, value) ->
        addHeader(
            name = name,
            value = value,
            allowEmptyValue = true,
        )
    }

    return headers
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

    NextSegmentedListItem(
        contentPadding = PaddingValues(8.dp),
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        onClick = onClick,
        leadingContent = {
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = connection.protocol.icon(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        content = {
            Text(
                text = connection.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = "${connection.protocol.name} · ${connection.host}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        NextIcons.ExtraSettings,
                        contentDescription = null,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.edit)) },
                        leadingIcon = {
                            Icon(
                                NextIcons.Edit,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(text = stringResource(R.string.delete)) },
                        leadingIcon = {
                            Icon(
                                NextIcons.Delete,
                                contentDescription = null,
                            )
                        },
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
    NetworkProtocol.SMB -> NextIcons.Storage
    NetworkProtocol.FTP -> NextIcons.Dns
    NetworkProtocol.SFTP -> NextIcons.Dns
    NetworkProtocol.WEBDAV -> NextIcons.Cloud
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
