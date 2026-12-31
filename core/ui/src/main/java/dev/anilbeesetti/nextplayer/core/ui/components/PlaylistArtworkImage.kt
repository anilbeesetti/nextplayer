package dev.anilbeesetti.nextplayer.core.ui.components

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MicExternalOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import dev.anilbeesetti.nextplayer.core.common.graphics.decodePlaylistThumbnail
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistIcon
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun PlaylistArtworkImage(
    artwork: PlaylistArtwork?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    collageVideoUris: List<String> = emptyList(),
    showCollagePlaceholder: Boolean = false,
) {
    PlaylistArtworkContent(
        artwork = artwork,
        modifier = modifier,
        tint = tint,
        collageVideoUris = collageVideoUris,
        showCollagePlaceholder = showCollagePlaceholder,
    )
}

@Composable
fun PlaylistRowArtwork(playlist: PlaylistSummary) {
    val colors = MaterialTheme.colorScheme
    val showCollagePlaceholder = playlist.type != PlaylistType.LOCAL
    val size = Modifier.size(48.dp)
    if (showCollagePlaceholder || playlist.artwork != null ||
        playlist.collageVideoUris.isNotEmpty()
    ) {
        PlaylistArtworkImage(
            artwork = playlist.artwork,
            collageVideoUris = playlist.collageVideoUris,
            showCollagePlaceholder = showCollagePlaceholder,
            tint = colors.onSecondaryContainer,
            modifier = size.clip(MaterialTheme.shapes.small),
        )
    } else {
        Box(
            modifier = size.background(
                color = colors.secondaryContainer,
                shape = CircleShape,
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NextIcons.Playlist,
                contentDescription = null,
                tint = colors.onSecondaryContainer,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
fun CapturePlaylistShortcutArtwork(playlist: PlaylistSummary, onCaptured: (Bitmap?) -> Unit) {
    val side = with(LocalDensity.current) { PlaylistOverviewArtworkSize.roundToPx() }
    val bitmap = remember(side) {
        Bitmap.createBitmap(
            side,
            side,
            Bitmap.Config.ARGB_8888,
        )
    }
    val firstDraw = remember(bitmap) { CompletableDeferred<Unit>() }
    val recorded = remember(bitmap) { CompletableDeferred<Unit>() }
    var artworkSettled by remember { mutableStateOf(false) }
    PlaylistArtworkContent(
        artwork = playlist.artwork,
        collageVideoUris = playlist.collageVideoUris,
        showCollagePlaceholder = playlist.type != PlaylistType.LOCAL,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.requiredSize(PlaylistOverviewArtworkSize)
            .drawWithContent {
                // Record the artwork without drawing it over the playlist.
                if (!recorded.isCompleted) {
                    bitmap.eraseColor(android.graphics.Color.TRANSPARENT)
                    draw(
                        density = this,
                        layoutDirection = layoutDirection,
                        canvas = ComposeCanvas(Canvas(bitmap)),
                        size = size,
                    ) {
                        drawCircle(color = Color.White.copy(alpha = 0.60f))
                        this@drawWithContent.drawContent()
                    }
                    firstDraw.complete(Unit)
                    if (artworkSettled) recorded.complete(Unit)
                }
            }
            .clip(MaterialTheme.shapes.extraLarge),
        onSettled = { artworkSettled = true },
    )
    LaunchedEffect(bitmap) {
        // Keep rendered tiles if a remote cover takes too long to load.
        withTimeoutOrNull(3_000) { recorded.await() }
        recorded.complete(Unit)
        val icon = when {
            !firstDraw.isCompleted -> null

            side <= 192 -> bitmap

            else -> withContext(Dispatchers.Default) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    192,
                    192,
                    true,
                )
            }
        }
        onCaptured(icon)
    }
}

@Composable
private fun PlaylistArtworkContent(
    artwork: PlaylistArtwork?,
    modifier: Modifier,
    tint: Color,
    collageVideoUris: List<String>,
    showCollagePlaceholder: Boolean,
    onSettled: (() -> Unit)? = null,
) {
    if (artwork is PlaylistArtwork.Icon) {
        SideEffect { onSettled?.invoke() }
        PlaylistIconArtwork(
            artwork = artwork,
            modifier = modifier,
        )
        return
    }
    if (artwork == null && (collageVideoUris.isNotEmpty() || showCollagePlaceholder)) {
        PlaylistCollage(
            artworkUris = collageVideoUris,
            modifier = modifier,
            onSettled = onSettled,
        )
        return
    }
    val thumbnail = (artwork as? PlaylistArtwork.Image)?.thumbnail
    var decoded by remember(thumbnail) { mutableStateOf(thumbnail == null) }
    val bitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = thumbnail,
    ) {
        value = null
        if (thumbnail != null) {
            value = decodePlaylistThumbnail(thumbnail)?.asImageBitmap()
        }
        decoded = true
    }

    if (decoded) SideEffect { onSettled?.invoke() }
    val content: @Composable (ImageBitmap?) -> Unit = { image ->
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = NextIcons.Playlist,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                tint = tint,
            )
        }
    }
    val image = if (thumbnail == null) null else bitmap
    if (onSettled == null) {
        Crossfade(
            targetState = image,
            modifier = modifier,
            animationSpec = tween(180),
            label = "Playlist cover",
            content = content,
        )
    } else {
        Box(modifier = modifier) { content(image) }
    }
}

internal val PlaylistIcon.imageVector
    get() = when (this) {
        PlaylistIcon.MOVIE -> NextIcons.Movie
        PlaylistIcon.FOLDER -> NextIcons.Folder
        PlaylistIcon.CAMERA -> Icons.Rounded.PhotoCamera
        PlaylistIcon.MUSIC -> Icons.Rounded.MusicNote
        PlaylistIcon.STAR -> Icons.Rounded.Star
        PlaylistIcon.HEART -> Icons.Rounded.Favorite
        PlaylistIcon.HEADPHONES -> Icons.Rounded.Headphones
        PlaylistIcon.ALBUM -> Icons.Rounded.Album
        PlaylistIcon.MICROPHONE -> Icons.Rounded.MicExternalOn
        PlaylistIcon.SPEAKER -> Icons.Rounded.Speaker
        PlaylistIcon.PIANO -> Icons.Rounded.Piano
        PlaylistIcon.QUEUE -> Icons.AutoMirrored.Rounded.QueueMusic
    }

@Composable
private fun PlaylistCollage(
    artworkUris: List<String>,
    modifier: Modifier = Modifier,
    onSettled: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val covers = remember(artworkUris) {
        artworkUris.asSequence()
            .map { Uri.parse(it).normalizeScheme() }
            .filter {
                it.scheme == ContentResolver.SCHEME_CONTENT ||
                    it.scheme == ContentResolver.SCHEME_FILE ||
                    it.scheme == "https" || it.scheme == "http"
            }
            .take(4)
            .toList()
    }
    val finished = remember(covers) { mutableStateMapOf<Uri, Unit>() }
    if (onSettled != null && covers.all { it in finished }) SideEffect { onSettled() }
    if (covers.isEmpty()) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.GridView,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxSize(0.45f),
            )
        }
    } else {
        BoxWithConstraints(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            val gap = 2.dp
            val side = minOf(
                maxWidth,
                maxHeight,
            )
            val tileSize = if (covers.size == 1) side else ((side - gap) / 2).coerceAtLeast(0.dp)
            val rows = when (covers.size) {
                3 -> listOf(
                    covers.take(1),
                    covers.drop(1),
                )

                else -> covers.chunked(if (covers.size == 4) 2 else 1)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { uri ->
                            Box(
                                modifier = Modifier
                                    .size(tileSize)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                PlaylistThumbnailImage(
                                    model = remember(
                                        context,
                                        uri,
                                        onSettled,
                                    ) {
                                        ImageRequest.Builder(context)
                                            .data(uri)
                                            .allowHardware(onSettled == null)
                                            .crossfade(if (onSettled == null) 180 else 0)
                                            .build()
                                    },
                                    contentScale = ContentScale.Crop,
                                    onSettled = { if (onSettled != null) finished[uri] = Unit },
                                ) {
                                    Icon(
                                        imageVector = NextIcons.Video,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(0.45f),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

val PlaylistOverviewArtworkSize = 156.dp
