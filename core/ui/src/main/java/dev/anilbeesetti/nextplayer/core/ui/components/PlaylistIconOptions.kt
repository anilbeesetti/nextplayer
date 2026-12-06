package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistIcon
import dev.anilbeesetti.nextplayer.core.model.PlaylistIconColor
import dev.anilbeesetti.nextplayer.core.model.PlaylistIconShape
import dev.anilbeesetti.nextplayer.core.ui.R
import kotlin.math.roundToInt

@Composable
internal fun PlaylistIconOptions(
    artwork: PlaylistArtwork.Icon,
    enabled: Boolean,
    onChange: (PlaylistArtwork.Icon) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ArtworkOptionTitle(stringResource(R.string.playlist_icon_color))
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PlaylistIconColor.entries.forEach { color ->
                val selected = color == artwork.color
                val swatch = color.background(colors)
                val radius by animateDpAsState(
                    targetValue = if (selected) 12.dp else 24.dp,
                    label = "Swatch corners",
                )
                val size by animateDpAsState(
                    targetValue = if (selected) 42.dp else 48.dp,
                    label = "Swatch size",
                )
                val shape = RoundedCornerShape(radius)
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(shape)
                        .background(if (selected) swatch else Color.Transparent)
                        .artworkChoice(
                            selected = selected,
                            enabled = enabled,
                            label = stringResource(color.labelRes),
                            shape = shape,
                            onClick = { onChange(artwork.copy(color = color)) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(size)
                            .background(
                                color = swatch,
                                shape = RoundedCornerShape(if (selected) 8.dp else radius),
                            ),
                    )
                }
            }
        }
        ArtworkOptionTitle(stringResource(R.string.playlist_icon_symbol))
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PlaylistIcon.entries.forEach { icon ->
                val selected = icon == artwork.icon
                val backgroundColor =
                    if (selected) colors.primaryContainer else colors.surfaceContainer
                val background by animateColorAsState(
                    targetValue = backgroundColor,
                    label = "Symbol background",
                )
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(background)
                        .artworkChoice(
                            selected = selected,
                            enabled = enabled,
                            label = stringResource(icon.labelRes),
                            shape = CircleShape,
                            onClick = { onChange(artwork.copy(icon = icon)) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon.imageVector,
                        contentDescription = null,
                        tint = if (selected) colors.onPrimaryContainer else colors.onSurface,
                    )
                }
            }
        }
        ArtworkOptionTitle(stringResource(R.string.playlist_icon_shape))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PlaylistIconShape.entries.forEach { option ->
                val selected = option == artwork.shape
                val rotation = if (option == PlaylistIconShape.ROTATED_PILL) 45f else 0f
                val radius by animateDpAsState(
                    targetValue = if (selected) 12.dp else 24.dp,
                    label = "Shape tile corners",
                )
                val tileShape = RoundedCornerShape(radius)
                val silhouette = when (option) {
                    PlaylistIconShape.CIRCLE -> CircleShape

                    PlaylistIconShape.ROUNDED_RECTANGLE ->
                        PlaylistArtwork.Icon(
                            icon = artwork.icon,
                            shape = option,
                            cornerRadius = 43.2f,
                        ).coverShape()

                    PlaylistIconShape.ROTATED_PILL -> GenericShape { size, _ ->
                        addRoundRect(
                            RoundRect(
                                left = size.width * 0.125f,
                                top = 0f,
                                right = size.width * 0.875f,
                                bottom = size.height,
                                cornerRadius = CornerRadius(size.width * 0.375f),
                            ),
                        )
                    }

                    PlaylistIconShape.STAR ->
                        PlaylistArtwork.Icon(
                            icon = artwork.icon,
                            shape = option,
                            starScale = 1.45f,
                        ).coverShape()
                }
                Box(
                    modifier = Modifier
                        .clip(tileShape)
                        .background(
                            if (selected) colors.primaryContainer else colors.surfaceContainer,
                        )
                        .artworkChoice(
                            selected = selected,
                            enabled = enabled,
                            label = stringResource(option.labelRes),
                            shape = tileShape,
                            onClick = { onChange(artwork.copy(shape = option)) },
                        )
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .graphicsLayer(rotationZ = rotation)
                            .background(
                                color = if (selected) colors.primary else colors.onSurfaceVariant,
                                shape = silhouette,
                            ),
                    )
                }
            }
        }

        when (artwork.shape) {
            PlaylistIconShape.ROUNDED_RECTANGLE -> {
                ArtworkSlider(
                    title = stringResource(R.string.playlist_shape_radius),
                    value = artwork.cornerRadius,
                    range = 0f..50f,
                    enabled = enabled,
                    onChange = { onChange(artwork.copy(cornerRadius = it)) },
                    display = { "${it.roundToInt()} dp" },
                )
                ArtworkSlider(
                    title = stringResource(R.string.playlist_shape_smoothness),
                    value = artwork.smoothness,
                    range = 0f..1f,
                    enabled = enabled,
                    onChange = { onChange(artwork.copy(smoothness = it)) },
                    display = { "${(it * 100).roundToInt()}%" },
                )
            }

            PlaylistIconShape.STAR -> {
                ArtworkSlider(
                    title = stringResource(R.string.playlist_shape_sides),
                    value = artwork.starSides.toFloat(),
                    range = 3f..20f,
                    enabled = enabled,
                    onChange = { onChange(artwork.copy(starSides = it.roundToInt())) },
                    display = { it.roundToInt().toString() },
                    steps = 16,
                )
                ArtworkSlider(
                    title = stringResource(R.string.playlist_shape_curve),
                    value = artwork.starCurve,
                    range = 0f..0.5f,
                    enabled = enabled,
                    onChange = { onChange(artwork.copy(starCurve = it)) },
                    display = { "${(it * 100).roundToInt()}%" },
                )
                ArtworkSlider(
                    title = stringResource(R.string.playlist_shape_rotation),
                    value = artwork.starRotation,
                    range = 0f..360f,
                    enabled = enabled,
                    onChange = { onChange(artwork.copy(starRotation = it)) },
                    display = { "${it.roundToInt()}°" },
                )
                ArtworkSlider(
                    title = stringResource(R.string.playlist_shape_scale),
                    value = artwork.starScale,
                    range = 0.5f..1.5f,
                    enabled = enabled,
                    onChange = { onChange(artwork.copy(starScale = it)) },
                    display = { "${(it * 100).roundToInt()}%" },
                )
            }

            PlaylistIconShape.CIRCLE, PlaylistIconShape.ROTATED_PILL -> Unit
        }
    }
}

@Composable
private fun ArtworkOptionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Modifier.artworkChoice(
    selected: Boolean,
    enabled: Boolean,
    label: String,
    shape: Shape,
    onClick: () -> Unit,
): Modifier = tvFocusRing(shape = shape)
    .selectable(
        selected = selected,
        enabled = enabled,
        role = Role.RadioButton,
        onClick = onClick,
    )
    .semantics { contentDescription = label }

@Composable
private fun ArtworkSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onChange: (Float) -> Unit,
    display: (Float) -> String,
    steps: Int = 0,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = display(value),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Slider(
                value = value,
                onValueChange = onChange,
                valueRange = range,
                enabled = enabled,
                steps = steps,
                modifier = Modifier.semantics { contentDescription = title },
            )
        }
    }
}

private val PlaylistIcon.labelRes
    get() = when (this) {
        PlaylistIcon.MOVIE -> R.string.playlist_icon_movie
        PlaylistIcon.FOLDER -> R.string.playlist_icon_folder
        PlaylistIcon.CAMERA -> R.string.playlist_icon_camera
        PlaylistIcon.MUSIC -> R.string.playlist_icon_music
        PlaylistIcon.STAR -> R.string.playlist_icon_star
        PlaylistIcon.HEART -> R.string.playlist_icon_heart
        PlaylistIcon.HEADPHONES -> R.string.playlist_icon_headphones
        PlaylistIcon.ALBUM -> R.string.playlist_icon_album
        PlaylistIcon.MICROPHONE -> R.string.playlist_icon_microphone
        PlaylistIcon.SPEAKER -> R.string.playlist_icon_speaker
        PlaylistIcon.PIANO -> R.string.playlist_icon_piano
        PlaylistIcon.QUEUE -> R.string.playlist_icon_queue
    }

private val PlaylistIconShape.labelRes
    get() = when (this) {
        PlaylistIconShape.CIRCLE -> R.string.playlist_shape_circle
        PlaylistIconShape.ROUNDED_RECTANGLE -> R.string.playlist_shape_rectangle
        PlaylistIconShape.ROTATED_PILL -> R.string.playlist_shape_pill
        PlaylistIconShape.STAR -> R.string.playlist_shape_star
    }

private val PlaylistIconColor.labelRes
    get() = when (this) {
        PlaylistIconColor.PRIMARY -> R.string.playlist_color_primary
        PlaylistIconColor.PRIMARY_CONTAINER -> R.string.playlist_color_primary_container
        PlaylistIconColor.SECONDARY -> R.string.playlist_color_secondary
        PlaylistIconColor.SECONDARY_CONTAINER -> R.string.playlist_color_secondary_container
        PlaylistIconColor.TERTIARY -> R.string.playlist_color_tertiary
        PlaylistIconColor.TERTIARY_CONTAINER -> R.string.playlist_color_tertiary_container
        PlaylistIconColor.ERROR -> R.string.playlist_color_error
        PlaylistIconColor.ERROR_CONTAINER -> R.string.playlist_color_error_container
        PlaylistIconColor.SURFACE -> R.string.playlist_color_surface
        PlaylistIconColor.INVERSE_SURFACE -> R.string.playlist_color_inverse_surface
    }
