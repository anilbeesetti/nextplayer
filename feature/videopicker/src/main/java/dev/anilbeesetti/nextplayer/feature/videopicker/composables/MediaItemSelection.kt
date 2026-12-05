package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import dev.anilbeesetti.nextplayer.core.ui.R

private const val SELECTION_FADE_MILLIS = 250

@Composable
internal fun BoxScope.MediaSelectionOverlay(selectionNumber: Int?) {
    AnimatedContent(
        targetState = selectionNumber,
        modifier = Modifier.matchParentSize(),
        contentKey = { it != null },
        transitionSpec = {
            fadeIn(tween(SELECTION_FADE_MILLIS)) togetherWith fadeOut(tween(SELECTION_FADE_MILLIS))
        },
        label = "Media selection number",
    ) { number ->
        if (number != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        shape = MaterialTheme.shapes.small,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val description = stringResource(
                    R.string.selection_position,
                    number,
                )
                Text(
                    text = stringResource(
                        R.string.selection_number,
                        number,
                    ),
                    modifier = Modifier.clearAndSetSemantics { contentDescription = description },
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
