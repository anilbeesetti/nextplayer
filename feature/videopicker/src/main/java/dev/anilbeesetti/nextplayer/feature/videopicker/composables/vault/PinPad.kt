package dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.requestFocusUntilLanded
import dev.anilbeesetti.nextplayer.core.ui.components.thenIf
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.vault.VAULT_PIN_LENGTH
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch

internal enum class VaultPinPrompt(@StringRes val title: Int, @StringRes val description: Int) {
    UNLOCK(
        R.string.enter_vault_pin,
        R.string.enter_vault_pin_description,
    ),
    SETUP(
        R.string.set_vault_pin,
        R.string.set_vault_pin_description,
    ),
    CONFIRM(
        R.string.confirm_vault_pin,
        R.string.confirm_vault_pin_description,
    ),
    CURRENT(
        R.string.vault_current_pin,
        R.string.vault_current_pin_description,
    ),
    NEW(
        R.string.vault_new_pin,
        R.string.vault_new_pin_description,
    ),
    CONFIRM_NEW(
        R.string.confirm_vault_pin,
        R.string.confirm_vault_pin_description,
    ),
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun VaultPinPad(
    prompt: VaultPinPrompt,
    filledCount: Int,
    showError: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
    onCancel: (() -> Unit)? = null,
) {
    val alternatePrompt = when (prompt) {
        VaultPinPrompt.UNLOCK, VaultPinPrompt.CURRENT -> null
        VaultPinPrompt.SETUP -> VaultPinPrompt.CONFIRM
        VaultPinPrompt.CONFIRM -> VaultPinPrompt.SETUP
        VaultPinPrompt.NEW -> VaultPinPrompt.CONFIRM_NEW
        VaultPinPrompt.CONFIRM_NEW -> VaultPinPrompt.NEW
    }
    val errorMessage = stringResource(
        when (prompt) {
            VaultPinPrompt.UNLOCK, VaultPinPrompt.CURRENT -> R.string.incorrect_pin
            else -> R.string.pins_do_not_match
        },
    )
    val header: @Composable (Modifier) -> Unit = { headerModifier ->
        Column(
            modifier = headerModifier,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val colors = MaterialTheme.colorScheme
            val typography = MaterialTheme.typography
            Surface(
                shape = CircleShape,
                color = colors.tertiaryContainer,
                contentColor = colors.onTertiaryContainer,
            ) {
                Box(
                    modifier = Modifier.size(64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = NextIcons.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                VaultPinText(
                    text = stringResource(prompt.title),
                    alternate = alternatePrompt?.let { stringResource(it.title) },
                    color = colors.onSurface,
                    style = typography.headlineMedium.copy(fontWeight = FontWeight.Medium),
                    modifier = Modifier.semantics { heading() },
                )
                VaultPinText(
                    text = stringResource(prompt.description),
                    alternate = alternatePrompt?.let { stringResource(it.description) },
                    style = typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            PinDotsIndicator(
                filledCount = filledCount,
                error = showError,
            )
            VaultPinText(
                text = errorMessage,
                style = typography.labelLargeEmphasized,
                color = colors.error,
                visible = showError,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
    val keypad: @Composable (Modifier, Boolean) -> Unit = { keypadModifier, compact ->
        Column(
            modifier = keypadModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PinKeypad(
                onDigit = onDigit,
                onBackspace = onBackspace,
                modifier = Modifier.widthIn(max = if (compact) 224.dp else 288.dp),
                compact = compact,
            )
            onCancel?.let {
                TextButton(
                    onClick = it,
                    modifier = Modifier.tvFocusRing(),
                ) {
                    Text(text = stringResource(R.string.cancel))
                }
            }
        }
    }
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val sideBySide = maxWidth >= 560.dp || (maxWidth >= 400.dp && maxWidth > maxHeight)
        val compact = sideBySide && maxHeight < 400.dp
        val contentModifier = Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = 24.dp,
                vertical = if (compact) 8.dp else 20.dp,
            )
        if (sideBySide) {
            Row(
                modifier = contentModifier,
                horizontalArrangement = Arrangement.spacedBy(36.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                header(Modifier.weight(1f))
                keypad(
                    Modifier.weight(1f),
                    compact,
                )
            }
        } else {
            Column(
                modifier = contentModifier,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(36.dp),
            ) {
                header(Modifier)
                keypad(
                    Modifier,
                    false,
                )
            }
        }
    }
}

// Reserve the larger localized text so the prompt, keypad, and dialog keep their size.
@Composable
private fun VaultPinText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    alternate: String? = null,
    visible: Boolean = true,
) {
    val textMeasurer = rememberTextMeasurer()
    val centeredStyle = style.copy(textAlign = TextAlign.Center)
    Layout(
        content = {
            if (visible) {
                Text(
                    text = text,
                    modifier = modifier,
                    style = centeredStyle,
                    color = color,
                )
            }
        },
    ) { measurables, constraints ->
        val current = measurables.singleOrNull()?.measure(constraints)
        val reserve = if (visible) alternate else text
        val reserveSize = reserve?.let {
            textMeasurer.measure(
                text = it,
                style = centeredStyle,
                constraints = constraints,
            ).size
        }
        val width = constraints.constrainWidth(
            maxOf(
                current?.width ?: 0,
                reserveSize?.width ?: 0,
            ),
        )
        val height = constraints.constrainHeight(
            maxOf(
                current?.height ?: 0,
                reserveSize?.height ?: 0,
            ),
        )
        layout(
            width,
            height,
        ) {
            current?.placeRelative(
                x = (width - current.width) / 2,
                y = 0,
            )
        }
    }
}

/**
 * Row of dots indicating how many PIN digits have been entered so far, out of [VAULT_PIN_LENGTH].
 * Shakes briefly when [error] becomes true (e.g. wrong PIN, mismatched confirmation).
 */
@Composable
private fun PinDotsIndicator(filledCount: Int, error: Boolean, modifier: Modifier = Modifier) {
    val offsetX = remember { Animatable(initialValue = 0f) }

    LaunchedEffect(key1 = error) {
        if (error) {
            for (target in listOf(
                16f,
                -16f,
                10f,
                -10f,
                0f,
            )) {
                offsetX.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 50),
                )
            }
        }
    }

    Row(
        modifier = modifier.offset(x = offsetX.value.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        repeat(times = VAULT_PIN_LENGTH) { index ->
            val filled = index < filledCount
            Spacer(
                modifier = Modifier
                    .size(14.dp)
                    .clip(shape = CircleShape)
                    .background(
                        color = if (error) {
                            MaterialTheme.colorScheme.error
                        } else if (filled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                    ),
            )
        }
    }
}

/**
 * A simple numeric keypad (0-9, backspace) used to enter a PIN.
 */
@Composable
private fun PinKeypad(
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val context = LocalContext.current
    val isTv = remember { context.isTelevision }
    val firstKeyFocusRequester = remember { FocusRequester() }
    var isFirstKeyFocused by remember { mutableStateOf(value = false) }

    // On a TV, focus the first key when the pad appears so it's usable with a D-pad immediately.
    if (isTv) {
        LaunchedEffect(key1 = Unit) {
            firstKeyFocusRequester.requestFocusUntilLanded(attempts = 20) { isFirstKeyFocused }
        }
    }

    val rows = listOf(
        listOf(
            '1',
            '2',
            '3',
        ),
        listOf(
            '4',
            '5',
            '6',
        ),
        listOf(
            '7',
            '8',
            '9',
        ),
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
    ) {
        rows.forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEachIndexed { colIndex, digit ->
                    DigitKey(
                        modifier = Modifier
                            .weight(weight = 1f)
                            .thenIf(condition = rowIndex == 0 && colIndex == 0) {
                                focusRequester(focusRequester = firstKeyFocusRequester)
                                    .onFocusChanged { isFirstKeyFocused = it.hasFocus }
                            },
                        isTv = isTv,
                        label = digit.toString(),
                        onClick = { onDigit(digit) },
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(modifier = Modifier.weight(weight = 1f))
            DigitKey(
                modifier = Modifier.weight(weight = 1f),
                isTv = isTv,
                label = "0",
                onClick = { onDigit('0') },
            )
            PinKey(
                modifier = Modifier.weight(weight = 1f),
                isTv = isTv,
                onClick = onBackspace,
                containerColor = Color.Transparent,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = stringResource(R.string.vault_pin_backspace),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DigitKey(modifier: Modifier, isTv: Boolean, label: String, onClick: () -> Unit) {
    PinKey(
        modifier = modifier,
        isTv = isTv,
        onClick = onClick,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.headlineSmallEmphasized,
            fontWeight = FontWeight.Medium,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PinKey(
    modifier: Modifier,
    isTv: Boolean,
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    content: @Composable RowScope.() -> Unit,
) {
    val shapes = ButtonDefaults.shapes()
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember {
        val source = MutableInteractionSource()
        object : MutableInteractionSource by source {
            override val interactions = channelFlow {
                source.interactions.collect { interaction ->
                    // A quick tap in scrollable content can emit Press and Release in the same frame.
                    if (interaction is PressInteraction.Release) {
                        launch {
                            delay(100)
                            send(interaction)
                        }
                    } else {
                        send(interaction)
                    }
                }
            }
        }
    }
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.aspectRatio(1.4f).tvFocusRing(
            isTv = isTv,
            shape = shapes.shape,
        ),
        interactionSource = interactionSource,
        shapes = shapes,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = containerColor,
            contentColor = colors.onSurface,
        ),
        contentPadding = PaddingValues(0.dp),
        content = content,
    )
}
