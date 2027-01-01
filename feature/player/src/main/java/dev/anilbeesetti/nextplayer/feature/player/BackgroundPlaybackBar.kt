package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import dev.anilbeesetti.nextplayer.core.model.MiniPlayerProgressStyle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.thenIf
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.extensions.noRippleClickable
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.state.PlaybackSnapshot
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaybackSnapshot

internal const val PlaybackArtworkAspectRatio = 16f / 10f
private val CompactPlaybackArtworkHeight = 44.dp
internal val CompactPlaybackArtworkCorner = CompactPlaybackArtworkHeight / 2
internal val ExpandedPlaybackArtworkCorner = 24.dp
internal val CompactPlaybackContainerCorner = 32.dp

internal fun playbackCardShadowElevation(expansion: Float): Dp {
    val remaining = 1f - expansion.coerceIn(
        0f,
        1f,
    )
    return 3.dp * (remaining * remaining)
}

internal fun Modifier.playbackCardLayer(
    shape: () -> Shape,
    expansion: () -> Float = { 0f },
): Modifier = graphicsLayer {
    this.shape = shape()
    clip = true
    shadowElevation = playbackCardShadowElevation(expansion()).toPx()
}

@Composable
internal fun MiniPlayer(
    player: Player,
    onOpenPlayer: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    deviceName: String? = null,
    controlsEnabled: Boolean = true,
    snapshot: PlaybackSnapshot = rememberPlaybackSnapshot(player),
    secondaryText: String? = null,
    connecting: Boolean = false,
    showContainer: Boolean = true,
    artworkModifier: Modifier = Modifier,
    metadataModifier: Modifier = Modifier,
    artworkPainter: Painter = rememberPlaybackArtworkPainter(snapshot),
    progressStyle: MiniPlayerProgressStyle = MiniPlayerProgressStyle.DEFAULT,
) {
    if (!snapshot.visible) return
    val title = playbackTitle(snapshot)
    val output = secondaryText ?: if (snapshot.isRemote) {
        deviceName?.let {
            stringResource(
                R.string.casting_on_device,
                it,
            )
        }
            ?: stringResource(R.string.casting_video)
    } else {
        snapshot.metadata.subtitle?.toString()?.takeIf { it.isNotBlank() }
            ?: snapshot.item?.localConfiguration?.uri?.path?.substringBeforeLast(
                '/',
            )?.substringAfterLast('/')
            ?: stringResource(R.string.background_play)
    }
    val stopLabel = stringResource(R.string.stop_player_session)
    val shape = RoundedCornerShape(CompactPlaybackContainerCorner)
    val artworkWidth = CompactPlaybackArtworkHeight * LocalControlsArtworkAspectRatio.current
    val progress by rememberUpdatedState(snapshot.progress)
    val progressColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f)
    Surface(
        modifier = modifier
            .testTag("mini_player")
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(stopLabel) {
                        onStop()
                        true
                    },
                )
            }
            .tvFocusRing(shape)
            .noRippleClickable(onClick = onOpenPlayer)
            .thenIf(showContainer) { playbackCardLayer(shape = { shape }) },
        shape = shape,
        color = if (showContainer) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(
            Modifier.miniPlayerCardProgress(
                style = progressStyle,
                color = progressColor,
                trackColor = trackColor,
                progress = { progress },
            ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(
                    start = 10.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = 8.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,

            ) {
                Box(
                    modifier = Modifier.size(
                        width = artworkWidth,
                        height = CompactPlaybackArtworkHeight,
                    ).then(
                        if (progressStyle == MiniPlayerProgressStyle.RING) {
                            Modifier.miniPlayerProgressRing(
                                color = progressColor,
                                trackColor = trackColor,
                                progress = { progress },
                            )
                        } else {
                            Modifier
                        },
                    ),
                ) {
                    PlaybackArtwork(
                        snapshot,
                        Modifier.fillMaxSize().testTag("compact_artwork").then(artworkModifier),
                        RoundedCornerShape(CompactPlaybackArtworkCorner),
                        artworkPainter,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).then(metadataModifier)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.compactPlaybackTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (connecting) {
                            CircularProgressIndicator(
                                Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                            )
                        } else if (snapshot.isRemote) {
                            Icon(
                                Icons.Outlined.CastConnected,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            output,
                            style = MaterialTheme.typography.compactPlaybackSubtitle,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                PlaybackCompactTransport(
                    player,
                    snapshot,
                    controlsEnabled,
                )
            }
        }
    }
}

@Composable
internal fun playbackSkipColors(): IconButtonColors = IconButtonDefaults.filledIconButtonColors(
    containerColor = MaterialTheme.colorScheme.primary,
    contentColor = MaterialTheme.colorScheme.onPrimary,
)

@Composable
internal fun playbackPlayPauseColors(): IconButtonColors =
    IconButtonDefaults.filledIconButtonColors(
        containerColor = MaterialTheme.colorScheme.tertiaryFixedDim,
        contentColor = MaterialTheme.colorScheme.onTertiaryFixed,
    )

@Composable
internal fun playbackTitle(snapshot: PlaybackSnapshot): String =
    snapshot.metadata.title?.toString()?.takeIf { it.isNotBlank() }
        ?: snapshot.item?.localConfiguration?.uri?.lastPathSegment
        ?: stringResource(R.string.player_name)

@Composable
internal fun playbackSecondaryText(
    snapshot: PlaybackSnapshot,
    connection: PlaybackConnection,
    deviceName: String?,
): String = when (connection) {
    PlaybackConnection.CONNECTING -> stringResource(
        R.string.connecting_to_device,
        deviceName.orEmpty(),
    )

    PlaybackConnection.LOST -> stringResource(
        R.string.cast_connection_lost,
        deviceName.orEmpty(),
    )

    PlaybackConnection.CAST -> stringResource(
        R.string.casting_on_device,
        deviceName.orEmpty(),
    )

    PlaybackConnection.LOCAL ->
        snapshot.metadata.subtitle?.toString()
            // A content URI's path names its provider ("media"), not a folder.
            ?: snapshot.item?.localConfiguration?.uri?.takeIf { it.scheme != "content" }
                ?.path?.substringBeforeLast(
                    '/',
                )?.substringAfterLast('/')
            ?: stringResource(R.string.background_play)
}

/**
 * A local video always uses its own frame. Its artwork metadata changes while it plays (placeholder,
 * then the service's cached thumbnail) and differs between the player and the queue item.
 */
internal fun playbackArtworkModel(snapshot: PlaybackSnapshot): Any? =
    snapshot.item?.localConfiguration?.uri?.takeIf {
        it.scheme in setOf(
            "content",
            "file",
        )
    } ?: snapshot.metadata.artworkData ?: snapshot.metadata.artworkUri

@Composable
internal fun rememberPlaybackArtworkPainter(snapshot: PlaybackSnapshot): Painter {
    val fallback = painterResource(
        dev.anilbeesetti.nextplayer.feature.player.R.drawable.artwork_default,
    )
    return rememberAsyncImagePainter(
        model = ImageRequest.Builder(
            LocalContext.current,
        ).data(playbackArtworkModel(snapshot)).size(512).build(),
        placeholder = fallback,
        error = fallback,
        fallback = fallback,
        // The crossfade draws with the painter's scale, so it must match the Image's crop.
        contentScale = ContentScale.Crop,
    )
}

@Composable
internal fun PlaybackArtwork(
    snapshot: PlaybackSnapshot,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    painter: Painter = rememberPlaybackArtworkPainter(snapshot),
) {
    Surface(
        modifier.clip(shape),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Image(
            painter,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Transport buttons shared by the mini player and the compact header above Next Up. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlaybackCompactTransport(
    player: Player,
    snapshot: PlaybackSnapshot,
    controlsEnabled: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val skipColors = IconButtonDefaults.filledIconButtonColors(
        containerColor = colors.onPrimary,
        contentColor = colors.primary,
    )
    val restCorner = CompactTransportButtonSize / 2
    val playCorner by animateDpAsState(
        targetValue = if (snapshot.playWhenReady) CompactTransportButtonSize * .3f else restCorner,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "compact_play_pause_shape",
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier.heightIn(min = 48.dp).testTag("compact_playback_transport"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompactSkipButton(
                icon = Icons.Rounded.SkipPrevious,
                label = stringResource(R.string.player_controls_previous),
                enabled = controlsEnabled &&
                    snapshot.commands.contains(Player.COMMAND_SEEK_TO_PREVIOUS),
                colors = skipColors,
                onClick = player::seekToPrevious,
            )
            PlaybackPlayPauseButton(
                player,
                snapshot,
                modifier = Modifier.size(CompactTransportButtonSize),
                enabled = controlsEnabled,
                shape = RoundedCornerShape(
                    playCorner.coerceIn(
                        0.dp,
                        restCorner,
                    ),
                ),
                colors = playbackSkipColors(),
            )
            CompactSkipButton(
                icon = Icons.Rounded.SkipNext,
                label = stringResource(R.string.player_controls_next),
                enabled = controlsEnabled &&
                    snapshot.commands.contains(Player.COMMAND_SEEK_TO_NEXT),
                colors = skipColors,
                onClick = player::seekToNext,
            )
        }
    }
}

private val CompactTransportButtonSize = 36.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CompactSkipButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    colors: IconButtonColors,
    onClick: () -> Unit,
) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(CompactTransportButtonSize).tvFocusRing(
            CircleShape,
            color = colors.contentColor,
        ),
        shapes = IconButtonShapes(
            shape = CircleShape,
            pressedShape = RoundedCornerShape(10.dp),
        ),
        colors = colors,
    ) {
        Icon(
            icon,
            label,
            Modifier.size(22.dp),
        )
    }
}

@Composable
internal fun PlaybackPlayPauseButton(
    player: Player,
    snapshot: PlaybackSnapshot,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    iconSize: Dp = 22.dp,
    interactionSource: MutableInteractionSource? = null,
    colors: IconButtonColors = playbackPlayPauseColors(),
    onToggle: (playing: Boolean) -> Unit = {},
) {
    FilledIconButton(
        onClick = {
            onToggle(!snapshot.playWhenReady)
            if (snapshot.playWhenReady) {
                player.pause()
            } else {
                if (snapshot.playbackState == Player.STATE_IDLE &&
                    player.isCommandAvailable(Player.COMMAND_PREPARE)
                ) {
                    player.prepare()
                }
                player.play()
            }
        },
        enabled = enabled && snapshot.commands.contains(Player.COMMAND_PLAY_PAUSE),
        modifier = modifier.tvFocusRing(
            shape,
            color = colors.contentColor,
        ),
        shape = shape,
        interactionSource = interactionSource,
        colors = colors,
    ) {
        val playing = snapshot.playWhenReady
        Icon(
            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            stringResource(if (playing) R.string.pause_playback else R.string.play),
            Modifier.size(iconSize),
        )
    }
}
