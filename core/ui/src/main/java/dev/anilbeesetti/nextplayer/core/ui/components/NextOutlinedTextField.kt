package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

/** On TV, focus selects the field; a remote click starts editing. */
@Composable
fun NextOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textStyle: TextStyle = LocalTextStyle.current,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    shape: Shape = OutlinedTextFieldDefaults.shape,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
) {
    val (inputModifier, readOnly) = tvTextFieldInput(enabled)

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.then(other = inputModifier),
        enabled = enabled,
        // Value-based Compose fields ignore KeyboardOptions.showKeyboardOnFocus. Keep the
        // field selectable without starting an input session until the user activates it.
        readOnly = readOnly,
        textStyle = textStyle,
        label = label,
        placeholder = placeholder,
        trailingIcon = trailingIcon,
        suffix = suffix,
        supportingText = supportingText,
        isError = isError,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        shape = shape,
        colors = colors,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NextSearchTextField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val (inputModifier, readOnly) = tvTextFieldInput(enabled = true)
    OutlinedTextField(
        state = state,
        modifier = modifier
            .then(other = inputModifier)
            .semantics { contentDescription = placeholder },
        readOnly = readOnly,
        placeholder = {
            Text(
                text = placeholder,
                modifier = Modifier.clearAndSetSemantics {},
            )
        },
        leadingIcon = {
            Icon(
                imageVector = NextIcons.Search,
                contentDescription = null,
            )
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = OutlinedTextFieldDefaults.roundedShape,
        colors = OutlinedTextFieldDefaults.tonalColors(),
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NextFilledTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    shape: Shape = TextFieldDefaults.roundedShape,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    val (inputModifier, readOnly) = tvTextFieldInput(enabled = true)
    TextField(
        state = state,
        modifier = modifier
            .tvFocusRing(shape = shape)
            .then(inputModifier),
        readOnly = readOnly,
        label = { Text(text = label) },
        trailingIcon = trailingIcon,
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = shape,
        colors = TextFieldDefaults.tonalColors(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun tvTextFieldInput(enabled: Boolean): Pair<Modifier, Boolean> {
    val isTv = LocalContext.current.isTelevision
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isKeyboardVisible = WindowInsets.isImeVisible
    var isFocused by remember { mutableStateOf(value = false) }
    var isEditing by remember(enabled) { mutableStateOf(value = false) }
    val inputModifier = if (isTv) {
        Modifier
            .onFocusChanged {
                isFocused = it.isFocused
                if (!it.isFocused) isEditing = false
            }
            .onPreviewKeyEvent {
                if (!enabled || !isFocused) return@onPreviewKeyEvent false
                val isSelect =
                    it.key == Key.DirectionCenter || it.key == Key.Enter ||
                        it.key == Key.NumPadEnter
                val direction = when (it.key) {
                    Key.DirectionUp -> FocusDirection.Up
                    Key.DirectionDown -> FocusDirection.Down
                    Key.DirectionLeft -> FocusDirection.Left
                    Key.DirectionRight -> FocusDirection.Right
                    else -> null
                }
                if (isSelect) {
                    if (it.type == KeyEventType.KeyUp) {
                        isEditing = true
                        keyboardController?.show()
                    }
                    true
                } else if (!isKeyboardVisible && direction != null) {
                    // A text field otherwise consumes arrows as cursor movement, even read-only.
                    if (it.type == KeyEventType.KeyDown) {
                        focusManager.moveFocus(focusDirection = direction)
                    }
                    true
                } else {
                    false
                }
            }
    } else {
        Modifier
    }

    return inputModifier to (isTv && !isEditing)
}
