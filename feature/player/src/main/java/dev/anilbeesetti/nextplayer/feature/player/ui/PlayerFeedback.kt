package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.formatted
import dev.anilbeesetti.nextplayer.feature.player.state.TapGestureState
import dev.anilbeesetti.nextplayer.feature.player.state.VerticalGesture
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

@Composable
internal fun InfoView(
    modifier: Modifier = Modifier,
    info: String,
    textStyle: TextStyle = MaterialTheme.typography.headlineMedium.copy(
        fontWeight = FontWeight.Bold,
    ),
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = info,
            style = textStyle,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Shows the cumulative amount skipped by repeated D-pad left/right seeks while the controls are
 * hidden, along with the resulting position. Fades out shortly after the last seek.
 */
@Composable
internal fun BoxScope.DpadSeekIndicator(visible: Boolean, offsetMs: Long, positionMs: Long) {
    AnimatedVisibility(
        modifier = Modifier.align(Alignment.Center),
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.Black.copy(alpha = 0.6f),
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = 20.dp,
                    vertical = 12.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    painter = painterResource(coreUiR.drawable.ic_fast),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(28.dp)
                        .rotate(degrees = if (offsetMs < 0) 180f else 0f),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${if (offsetMs >= 0) "+" else "-"}${abs(
                            n = offsetMs,
                        ).milliseconds.inWholeSeconds}s",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        text = positionMs.milliseconds.formatted(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun BoxScope.PlayerGestureIndicators(
    tapGestureState: TapGestureState,
    hasShownSpeedHint: Boolean,
    onSpeedHintShown: () -> Unit,
) {
    DoubleTapIndicator(tapGestureState = tapGestureState)

    PlaybackSpeedGestureIndicator(
        modifier = Modifier
            .padding(top = 24.dp)
            .align(Alignment.TopCenter),
        visible = tapGestureState.isLongPressGestureInAction,
        speed = tapGestureState.activeLongPressSpeed,
        hasShownHint = hasShownSpeedHint,
        onHintShown = onSpeedHintShown,
        enableSpeedAdjustment = tapGestureState.enableLongPressSpeedAdjustment,
    )
}

@Composable
internal fun PlaybackSpeedGestureIndicator(
    visible: Boolean,
    speed: Float,
    hasShownHint: Boolean,
    onHintShown: () -> Unit,
    enableSpeedAdjustment: Boolean,
    modifier: Modifier = Modifier,
) {
    var hintShownLocally by remember { mutableStateOf(false) }
    var hintWithinTimeout by remember { mutableStateOf(false) }
    // Saving the hint as shown must leave the first hold's timer running.
    LaunchedEffect(
        visible,
        enableSpeedAdjustment,
    ) {
        hintWithinTimeout =
            visible && enableSpeedAdjustment && !hasShownHint && !hintShownLocally
        if (hintWithinTimeout) {
            hintShownLocally = true
            onHintShown()
            delay(5.seconds)
            hintWithinTimeout = false
        }
    }

    val showHint = enableSpeedAdjustment && hintWithinTimeout
    val cornerPercent by animateIntAsState(targetValue = if (showHint) 30 else 50)
    AnimatedVisibility(
        modifier = modifier,
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Surface(
            shape = RoundedCornerShape(percent = cornerPercent),
            color = Color.Black.copy(alpha = 0.56f),
            contentColor = Color.White,
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = 16.dp,
                    vertical = 8.dp,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val speedLabel = stringResource(
                    coreUiR.string.fast_playback_speed,
                    speed,
                )
                Row(
                    modifier = Modifier.clearAndSetSemantics { contentDescription = speedLabel },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RollingPlaybackSpeed(speed = speed)
                    Icon(
                        imageVector = NextIcons.FastForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                AnimatedVisibility(
                    visible = showHint,
                    enter = fadeIn(),
                    exit = fadeOut() + shrinkOut(shrinkTowards = Alignment.TopCenter),
                ) {
                    Text(
                        text = stringResource(coreUiR.string.swipe_to_adjust_playback_speed),
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun RollingPlaybackSpeed(speed: Float) {
    val label = stringResource(
        coreUiR.string.playback_speed_multiplier,
        speed,
    )
    val style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum")

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(verticalAlignment = Alignment.Bottom) {
            label.forEach { character ->
                if (character.isDigit()) {
                    AnimatedContent(
                        targetState = character to speed,
                        modifier = Modifier.clipToBounds(),
                        contentKey = { it.first },
                        transitionSpec = {
                            // Use the whole speed for direction, including when a digit wraps.
                            val direction = if (targetState.second > initialState.second) 1 else -1
                            val enter = slideInVertically(animationSpec = tween(160)) {
                                it * direction
                            }
                            val exit = slideOutVertically(animationSpec = tween(160)) {
                                -it * direction
                            }
                            enter togetherWith exit
                        },
                    ) { (digit, _) ->
                        Text(
                            text = digit.toString(),
                            style = style,
                        )
                    }
                } else {
                    Text(
                        text = character.toString(),
                        style = style,
                    )
                }
            }
        }
    }
}

@Composable
internal fun BoxScope.PlayerVerticalGestureIndicators(
    activeGesture: VerticalGesture?,
    volumePercentage: Int,
    maxVolumePercentage: Int,
    brightnessPercentage: Int,
    useMaterialYouControls: Boolean,
) {
    val systemBarsPadding = WindowInsets.systemBars.asPaddingValues()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .displayCutoutPadding()
            .padding(
                systemBarsPadding.copy(
                    top = 0.dp,
                    bottom = 0.dp,
                ),
            )
            .padding(24.dp),
    ) {
        AnimatedVisibility(
            modifier = Modifier.align(Alignment.CenterStart),
            visible = activeGesture == VerticalGesture.VOLUME,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            VerticalProgressView(
                useMaterialYouControls = useMaterialYouControls,
                value = volumePercentage,
                maxValue = maxVolumePercentage,
                icon = painterResource(coreUiR.drawable.ic_volume),
            )
        }

        AnimatedVisibility(
            modifier = Modifier.align(Alignment.CenterEnd),
            visible = activeGesture == VerticalGesture.BRIGHTNESS,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            VerticalProgressView(
                useMaterialYouControls = useMaterialYouControls,
                value = brightnessPercentage,
                icon = painterResource(coreUiR.drawable.ic_brightness),
            )
        }
    }
}
