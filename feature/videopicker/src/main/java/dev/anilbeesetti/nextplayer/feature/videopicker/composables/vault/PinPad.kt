package dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.requestFocusUntilLanded
import dev.anilbeesetti.nextplayer.core.ui.components.thenIf
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.vault.VAULT_PIN_LENGTH

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun VaultPinPad(
    title: String,
    description: String,
    filledCount: Int,
    errorMessage: String?,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
    onCancel: (() -> Unit)? = null,
) {
    val header: @Composable (Modifier) -> Unit = { headerModifier ->
        Column(
            modifier = headerModifier,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val colors = MaterialTheme.colorScheme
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
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            PinDotsIndicator(
                filledCount = filledCount,
                error = errorMessage != null,
            )
            errorMessage?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
    val keypad: @Composable (Modifier) -> Unit = { keypadModifier ->
        Column(
            modifier = keypadModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PinKeypad(
                onDigit = onDigit,
                onBackspace = onBackspace,
                modifier = Modifier.widthIn(max = 288.dp),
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
        val contentModifier = Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = 24.dp,
                vertical = 20.dp,
            )
        if (maxWidth >= 560.dp) {
            Row(
                modifier = contentModifier,
                horizontalArrangement = Arrangement.spacedBy(36.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                header(Modifier.weight(1f))
                keypad(Modifier.weight(1f))
            }
        } else {
            Column(
                modifier = contentModifier,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(36.dp),
            ) {
                header(Modifier)
                keypad(Modifier)
            }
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PinKey(
    modifier: Modifier,
    isTv: Boolean,
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val shapes = ButtonDefaults.shapes()
    val colors = MaterialTheme.colorScheme
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.aspectRatio(1.4f).tvFocusRing(
            isTv = isTv,
            shape = shapes.shape,
        ),
        shapes = shapes,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = colors.surfaceContainerHighest,
            contentColor = colors.onSurface,
        ),
        contentPadding = PaddingValues(0.dp),
        content = content,
    )
}
