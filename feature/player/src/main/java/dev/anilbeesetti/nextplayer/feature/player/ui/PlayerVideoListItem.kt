package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import dev.anilbeesetti.nextplayer.core.common.Utils
import dev.anilbeesetti.nextplayer.core.ui.coil.videoFrameAt
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListDescriptionStyle
import dev.anilbeesetti.nextplayer.core.ui.theme.mediaListTitleStyle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayerVideoListItem(
    title: String,
    selected: Boolean,
    isFirstItem: Boolean,
    isLastItem: Boolean,
    onClick: () -> Unit,
    leadingContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    timestamp: String? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(8.dp),
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = MaterialTheme.shapes.small,
    colors: ListItemColors? = null,
    useCurrentItemInteractionStyle: Boolean = false,
) {
    val colorScheme = MaterialTheme.colorScheme
    val ripple = if (useCurrentItemInteractionStyle) {
        RippleConfiguration(color = colorScheme.onSurface)
    } else {
        LocalRippleConfiguration.current
    }
    CompositionLocalProvider(LocalRippleConfiguration provides ripple) {
        NextSegmentedListItem(
            modifier = modifier,
            selected = selected,
            isFirstItem = isFirstItem,
            isLastItem = isLastItem,
            onClick = onClick,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            colors = colors ?: ListItemDefaults.segmentedColors(
                selectedContainerColor = colorScheme.primaryContainer,
                selectedContentColor = colorScheme.onPrimaryContainer,
            ),
            shapes = ListItemDefaults.shapes(
                shape = shape,
                pressedShape = shape.takeIf { useCurrentItemInteractionStyle },
                draggedShape = shape.takeIf { useCurrentItemInteractionStyle },
            ),
            content = {
                Text(
                    text = title,
                    maxLines = 2,
                    style = mediaListTitleStyle.copy(lineBreak = LineBreak.Heading),
                    overflow = TextOverflow.Ellipsis,
                )
            },
            supportingContent = timestamp?.let {
                {
                    Text(
                        text = it,
                        style = mediaListDescriptionStyle,
                    )
                }
            },
        )
    }
}

@Composable
internal fun PlayerVideoThumbnail(
    videoSource: String?,
    modifier: Modifier = Modifier,
    frameTimeMillis: Long? = null,
    durationMillis: Long? = null,
    artworkAspectRatio: Float = 16f / 10f,
) {
    val context = LocalContext.current
    val request = remember(
        context,
        videoSource,
        frameTimeMillis,
    ) {
        videoSource?.let {
            ImageRequest.Builder(context = context)
                .data(it)
                .crossfade(enable = true)
                .apply { frameTimeMillis?.let { videoFrameAt(it) } }
                .build()
        }
    }
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .aspectRatio(ratio = artworkAspectRatio),
    ) {
        // Fallback icon
        Icon(
            imageVector = NextIcons.Video,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxSize(fraction = 0.5f),
        )

        // Thumbnail image
        AsyncImage(
            model = request,
            contentDescription = null,
            alignment = Alignment.Center,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Duration overlay
        durationMillis?.let { durationMs ->
            if (durationMs > 0) {
                Text(
                    text = Utils.formatDurationMillis(millis = durationMs),
                    style = videoTimeTextStyle,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(
                            vertical = 1.dp,
                            horizontal = 3.dp,
                        ),
                )
            }
        }
    }
}

private val videoTimeTextStyle
    @Composable get() = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal)
