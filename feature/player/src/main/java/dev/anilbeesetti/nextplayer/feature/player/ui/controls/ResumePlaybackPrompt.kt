package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButtonBlackAlpha

@Composable
internal fun ResumePlaybackPrompt(onStartOver: () -> Unit, onDismiss: () -> Unit) {
    val useMaterialYou = LocalUseMaterialYouControls.current
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val contentColor = if (useMaterialYou) colors.onSurface else Color.White
    val pillColor = if (useMaterialYou) colors.surfaceContainerHigh else PlayerButtonBlackAlpha
    Box(modifier = Modifier.widthIn(max = 500.dp)) {
        // Inset the background so the pill is shorter while the actions retain their touch targets.
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(vertical = 4.dp)
                .background(
                    color = pillColor,
                    shape = if (useMaterialYou) MaterialTheme.shapes.large else CircleShape,
                ),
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
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            TextButton(
                onClick = onStartOver,
                modifier = Modifier.tvFocusRing(),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.primary),
            ) {
                Text(text = stringResource(R.string.resume_start_over))
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusRing(),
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
