package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.selectableMediaListColors

@Composable
internal fun mediaSelectionScrimColor(selected: Boolean): Color {
    val scrimColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.secondary.copy(
            alpha = if (selected) 0.7f else 0f,
        ),
        animationSpec = tween(
            durationMillis = if (selected) 200 else 150,
            easing = LinearOutSlowInEasing,
        ),
        label = "Selection scrim",
    )
    return scrimColor
}

@Composable
internal fun BoxScope.MediaSelectionOverlay(selectionNumber: Int?, showScrim: Boolean = true) {
    val scrimColor = if (showScrim) {
        mediaSelectionScrimColor(selected = selectionNumber != null)
    } else {
        Color.Transparent
    }

    AnimatedContent(
        targetState = selectionNumber,
        modifier = Modifier
            .matchParentSize()
            .background(
                scrimColor,
                MaterialTheme.shapes.small,
            ),
        transitionSpec = {
            val numberTransition = when {
                initialState == null -> {
                    val reveal = tween<Float>(
                        durationMillis = 200,
                        easing = LinearOutSlowInEasing,
                    )
                    val enter = fadeIn(reveal) + scaleIn(
                        animationSpec = reveal,
                        initialScale = 0.92f,
                    )
                    enter togetherWith ExitTransition.None
                }

                targetState == null -> EnterTransition.None togetherWith fadeOut(tween(120))

                else -> fadeIn(
                    tween(
                        durationMillis = 100,
                        delayMillis = 60,
                    ),
                ) togetherWith
                    fadeOut(tween(60))
            }
            numberTransition.using(null)
        },
        label = "Selection number",
    ) { number ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            if (number != null) {
                val description = stringResource(
                    R.string.selection_position,
                    number,
                )
                Text(
                    text = stringResource(
                        R.string.selection_number,
                        number,
                    ),
                    modifier = Modifier.clearAndSetSemantics {
                        if (number == selectionNumber) contentDescription = description
                    },
                    color = MaterialTheme.colorScheme.onSecondary,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun mediaPickerItemColors(
    recentlyPlayed: Boolean,
    defaultContentColor: Color = ListItemDefaults.segmentedColors().contentColor,
): ListItemColors {
    val highlight = MaterialTheme.colorScheme.primary
    return selectableMediaListColors(
        contentColor = if (recentlyPlayed) highlight else defaultContentColor,
        supportingContentColor = if (recentlyPlayed) {
            highlight
        } else {
            ListItemDefaults.colors().supportingContentColor
        },
    )
}
