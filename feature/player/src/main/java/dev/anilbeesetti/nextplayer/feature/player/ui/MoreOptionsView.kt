package dev.anilbeesetti.nextplayer.feature.player.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.requestFocusUntilLanded
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerTopAction

@Composable
fun BoxScope.MoreOptionsView(
    show: Boolean,
    inlineActionCount: Int,
    player: Player,
    showingInfo: Boolean,
    onOptionClick: (OverlayView) -> Unit,
    onShare: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onInfo: (() -> Unit)?,
    onDismissInfo: () -> Unit,
    hdrEnabled: Boolean = false,
    hdrSwitchInProgress: Boolean = false,
    onHdrEnabledChange: ((Boolean) -> Unit)? = null,
    dolbyVisionConversion: Boolean? = null,
    onDolbyVisionConversionChange: (Boolean) -> Unit = {},
    showOutputAction: Boolean = false,
    outputIcon: ImageVector? = null,
) {
    val buttonsFocusRequester = remember { FocusRequester() }
    val infoFocusRequester = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current
    LaunchedEffect(
        show,
        showingInfo,
        inlineActionCount,
    ) {
        if (show && inputModeManager.inputMode == InputMode.Keyboard) {
            val requester = if (showingInfo) infoFocusRequester else buttonsFocusRequester
            requester.requestFocusUntilLanded()
        }
    }
    OverlayView(
        show = show,
        title = null,
    ) {
        AnimatedContent(
            targetState = showingInfo,
            modifier = Modifier.fillMaxSize().clipToBounds(),
            transitionSpec = {
                val direction = if (targetState) {
                    SlideDirection.Start
                } else {
                    SlideDirection.End
                }
                val animation = tween<IntOffset>(
                    durationMillis = 220,
                    easing = FastOutSlowInEasing,
                )
                slideIntoContainer(
                    towards = direction,
                    animationSpec = animation,
                ) togetherWith slideOutOfContainer(
                    towards = direction,
                    animationSpec = animation,
                )
            },
            label = "More options",
        ) { infoVisible ->
            val focusModifier = if (infoVisible) {
                Modifier.focusRequester(infoFocusRequester).focusGroup()
            } else {
                Modifier
            }
            Column(modifier = Modifier.fillMaxSize().then(focusModifier)) {
                if (infoVisible) {
                    OverlayTitle(
                        title = stringResource(R.string.info),
                        onBack = onDismissInfo,
                    )
                    PlaybackStatsView(player = player)
                } else {
                    OverlayTitle(title = stringResource(R.string.more))
                    MoreOptionsButtons(
                        modifier = Modifier.focusRequester(buttonsFocusRequester).focusGroup(),
                        inlineActionCount = inlineActionCount,
                        onOptionClick = onOptionClick,
                        onShare = onShare,
                        onRename = onRename,
                        onInfo = onInfo,
                        hdrEnabled = hdrEnabled,
                        hdrSwitchInProgress = hdrSwitchInProgress,
                        onHdrEnabledChange = onHdrEnabledChange,
                        dolbyVisionConversion = dolbyVisionConversion,
                        onDolbyVisionConversionChange = onDolbyVisionConversionChange,
                        showOutputAction = showOutputAction,
                        outputIcon = outputIcon,
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreOptionsButtons(
    modifier: Modifier,
    inlineActionCount: Int,
    onOptionClick: (OverlayView) -> Unit,
    onShare: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onInfo: (() -> Unit)?,
    hdrEnabled: Boolean,
    hdrSwitchInProgress: Boolean,
    onHdrEnabledChange: ((Boolean) -> Unit)?,
    dolbyVisionConversion: Boolean?,
    onDolbyVisionConversionChange: (Boolean) -> Unit,
    showOutputAction: Boolean,
    outputIcon: ImageVector?,
) {
    val trackOptions = PlayerTopAction.entries.drop(inlineActionCount)
    val minColumnWidth = 72.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val columnGap = 8.dp
    val configuration = LocalConfiguration.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        val gridWidth = if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            configuration.screenWidthDp.dp * 0.45f - 48.dp
        } else {
            maxWidth
        }

        val columns = remember(
            gridWidth,
            minColumnWidth,
            trackOptions.size,
            showOutputAction,
        ) {
            ((gridWidth + columnGap) / (minColumnWidth + columnGap))
                .toInt()
                .coerceAtLeast(1)
                .coerceAtMost(4)
                .coerceAtMost(
                    trackOptions.size + 4 + (if (showOutputAction) 1 else 0),
                )
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(columnGap),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = trackOptions,
                key = { it.labelRes },
            ) { option ->
                MoreOptionButton(
                    label = stringResource(option.labelRes),
                    painter = painterResource(option.iconRes),
                    onClick = { onOptionClick(option.overlay) },
                )
            }
            item(key = R.string.share) {
                MoreOptionButton(
                    label = stringResource(R.string.share),
                    painter = rememberVectorPainter(NextIcons.Share),
                    onClick = onShare,
                )
            }
            item(key = R.string.rename) {
                MoreOptionButton(
                    label = stringResource(R.string.rename),
                    painter = rememberVectorPainter(NextIcons.Edit),
                    onClick = onRename,
                )
            }
            item(key = R.string.decoders) {
                MoreOptionButton(
                    label = stringResource(R.string.decoders),
                    painter = rememberVectorPainter(NextIcons.Decoder),
                    onClick = {
                        onOptionClick(OverlayView.DECODER_SELECTOR)
                    },
                )
            }

            if (showOutputAction && outputIcon != null) {
                item(key = R.string.output) {
                    MoreOptionButton(
                        label = stringResource(R.string.output),
                        painter = rememberVectorPainter(outputIcon),
                        onClick = {
                            onOptionClick(OverlayView.OUTPUT)
                        },
                    )
                }
            }
            item(key = R.string.info) {
                MoreOptionButton(
                    label = stringResource(R.string.info),
                    painter = rememberVectorPainter(NextIcons.Info),
                    onClick = onInfo,
                )
            }
            if (onHdrEnabledChange != null) {
                item(
                    key = R.string.hdr_playback,
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    MoreOptionSwitch(
                        label = stringResource(R.string.hdr_playback),
                        checked = hdrEnabled,
                        enabled = !hdrSwitchInProgress,
                        onCheckedChange = onHdrEnabledChange,
                    )
                }
            }
            if (dolbyVisionConversion != null) {
                item(
                    key = R.string.dolby_vision_to_hdr10_plus,
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    MoreOptionSwitch(
                        label = stringResource(R.string.dolby_vision_to_hdr10_plus),
                        checked = dolbyVisionConversion,
                        enabled = !hdrSwitchInProgress,
                        onCheckedChange = onDolbyVisionConversionChange,
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreOptionSwitch(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusRing(shape = RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .heightIn(min = 48.dp)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label)
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun MoreOptionButton(label: String, painter: Painter, onClick: (() -> Unit)?) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalIconButton(
            modifier = Modifier.tvFocusRing(),
            enabled = onClick != null,
            onClick = { onClick?.invoke() },
        ) {
            Icon(
                painter = painter,
                contentDescription = label,
            )
        }
        Text(
            text = label,
            modifier = Modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
    }
}
