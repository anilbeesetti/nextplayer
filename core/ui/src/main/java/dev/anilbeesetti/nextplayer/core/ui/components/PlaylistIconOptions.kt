package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
        ArtworkOptions(
            title = stringResource(R.string.playlist_icon_color),
            options = PlaylistIconColor.entries,
            selected = artwork.color,
            enabled = enabled,
            label = { stringResource(it.labelRes) },
            onSelect = { onChange(artwork.copy(color = it)) },
        ) { color, shape ->
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        color.background(colors),
                        shape,
                    )
                    .border(
                        1.dp,
                        colors.outlineVariant,
                        shape,
                    ),
            )
        }
        ArtworkOptions(
            title = stringResource(R.string.playlist_icon_symbol),
            options = PlaylistIcon.entries,
            selected = artwork.icon,
            enabled = enabled,
            label = { stringResource(it.labelRes) },
            onSelect = { onChange(artwork.copy(icon = it)) },
        ) { icon, _ ->
            Icon(
                imageVector = icon.imageVector,
                contentDescription = null,
                tint = if (icon == artwork.icon) colors.onPrimaryContainer else colors.onSurface,
            )
        }
        ArtworkOptions(
            title = stringResource(R.string.playlist_icon_shape),
            options = PlaylistIconShape.entries,
            selected = artwork.shape,
            enabled = enabled,
            label = { stringResource(it.labelRes) },
            onSelect = { onChange(artwork.copy(shape = it)) },
        ) { shape, _ ->
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(
                        color = if (shape ==
                            artwork.shape
                        ) {
                            colors.primary
                        } else {
                            colors.onSurfaceVariant
                        },
                        shape = PlaylistArtwork.Icon(
                            icon = artwork.icon,
                            shape = shape,
                        ).coverShape(),
                    ),
            )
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
private fun <T> ArtworkOptions(
    title: String,
    options: List<T>,
    selected: T,
    enabled: Boolean,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    content: @Composable (T, Shape) -> Unit,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val checked = option == selected
            val rounded by animateDpAsState(
                targetValue = if (checked) 12.dp else 26.dp,
                label = "Artwork option corners",
            )
            val shape = RoundedCornerShape(rounded)
            val description = label(option)
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(shape)
                    .background(
                        if (checked) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    )
                    .tvFocusRing(shape = shape)
                    .selectable(
                        selected = checked,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) },
                    )
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                content(
                    option,
                    shape,
                )
            }
        }
    }
}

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
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = display(value),
                style = MaterialTheme.typography.bodyMedium,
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
