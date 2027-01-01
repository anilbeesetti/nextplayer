package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.LocalPlayerControlBackground
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButtonBlackAlpha
import dev.anilbeesetti.nextplayer.feature.player.buttons.containerColor
import dev.anilbeesetti.nextplayer.feature.player.model.RESUME_PROMPT_DURATION_MS

@Composable
internal fun ResumePlaybackPrompt(
    expiresAtMs: Long,
    onStartOver: () -> Unit,
    onDismiss: () -> Unit,
) {
    val remaining = remember(expiresAtMs) {
        val fraction = (expiresAtMs - SystemClock.elapsedRealtime()).toFloat() /
            RESUME_PROMPT_DURATION_MS
        Animatable(
            fraction.coerceIn(
                0f,
                1f,
            ),
        )
    }
    LaunchedEffect(remaining) {
        val duration = (expiresAtMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        remaining.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = duration.toInt(),
                easing = LinearEasing,
            ),
        )
    }
    val background = LocalPlayerControlBackground.current
    val useMaterialYou = background.isMaterial
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val contentColor = if (useMaterialYou) colors.onSurface else Color.White
    val pillColor = background.containerColor(
        translucent = PlayerButtonBlackAlpha,
        material = colors.surfaceContainerHigh,
    )
    val countdownColor = contentColor.copy(alpha = 0.16f)
    val pillShape = if (useMaterialYou) MaterialTheme.shapes.large else CircleShape
    Box(modifier = Modifier.widthIn(max = 500.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(pillShape)
                .drawBehind {
                    drawRect(color = pillColor)
                    val width = size.width * remaining.value
                    val radius = minOf(
                        12.dp.toPx(),
                        size.height / 2,
                        width / 2,
                    )
                    drawRoundRect(
                        color = countdownColor,
                        cornerRadius = CornerRadius(radius),
                        topLeft = Offset(
                            x = if (layoutDirection ==
                                LayoutDirection.Ltr
                            ) {
                                0f
                            } else {
                                size.width - width
                            },
                            y = 0f,
                        ),
                        size = Size(
                            width,
                            size.height,
                        ),
                    )
                },
        )
        Row(
            modifier = Modifier.padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.resumed_from_last_position),
                color = contentColor,
                style = if (useMaterialYou) typography.bodyMedium else typography.labelLarge,
                modifier = Modifier
                    .weight(
                        1f,
                        fill = false,
                    )
                    .padding(vertical = 2.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            TextButton(
                onClick = onStartOver,
                modifier = Modifier.height(32.dp).tvFocusRing(),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.primary),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Text(text = stringResource(R.string.resume_start_over))
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.height(32.dp).tvFocusRing(),
            ) {
                Icon(
                    imageVector = NextIcons.Close,
                    contentDescription = stringResource(R.string.dismiss_resume_prompt),
                    tint = contentColor,
                )
            }
        }
    }
}
