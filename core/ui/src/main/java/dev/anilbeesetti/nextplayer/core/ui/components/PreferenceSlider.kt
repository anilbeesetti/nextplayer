package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PreferenceSlider(
    modifier: Modifier = Modifier,
    title: String,
    description: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    isFirstItem: Boolean = false,
    isLastItem: Boolean = false,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    onReset: (() -> Unit)? = null,
    titleValue: String? = null,
    resetButtonLabel: String? = null,
    trailingContent: @Composable () -> Unit = {},
) {
    val span = valueRange.endInclusive - valueRange.start
    val keyStep = if (span <= 5f) 0.1f else 1f
    val colors = ListItemDefaults.segmentedColors()
    val trailingColor =
        if (enabled) colors.trailingContentColor else colors.disabledTrailingContentColor

    fun nudged(direction: Int): Float {
        if (steps > 0) {
            val stepSize = span / (steps + 1)
            return (value + direction * stepSize).coerceIn(valueRange)
        }
        val raw = (value + direction * keyStep).coerceIn(
            valueRange.start,
            valueRange.endInclusive,
        )
        return if (keyStep < 1f) (raw * 10).roundToInt() / 10f else raw.roundToInt().toFloat()
    }

    PreferenceItem(
        modifier = modifier.onPreviewKeyEvent { event ->
            if (!enabled || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.DirectionLeft -> {
                    onValueChange(nudged(direction = -1))
                    onValueChangeFinished()
                    true
                }

                Key.DirectionRight -> {
                    onValueChange(nudged(direction = 1))
                    onValueChangeFinished()
                    true
                }

                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    onReset?.let {
                        it()
                        true
                    } ?: false
                }

                else -> false
            }
        },
        title = title,
        titleValue = titleValue,
        description = description,
        icon = icon,
        onClick = {},
        enabled = enabled,
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        belowContent = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Slider(
                    modifier = Modifier.weight(1f),
                    enabled = enabled,
                    value = value,
                    valueRange = valueRange,
                    steps = steps,
                    onValueChange = onValueChange,
                    onValueChangeFinished = onValueChangeFinished,
                )
                if (onReset != null && resetButtonLabel != null) {
                    FilledIconButton(
                        onClick = onReset,
                        enabled = enabled,
                    ) {
                        Icon(
                            imageVector = NextIcons.History,
                            contentDescription = resetButtonLabel,
                        )
                    }
                }
                CompositionLocalProvider(LocalContentColor provides trailingColor) {
                    ProvideTextStyle(
                        value = MaterialTheme.typography.labelSmall,
                        content = trailingContent,
                    )
                }
            }
        },
    )
}
