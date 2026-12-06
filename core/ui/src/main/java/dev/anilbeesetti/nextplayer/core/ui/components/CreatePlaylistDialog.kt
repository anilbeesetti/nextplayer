package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.anilbeesetti.nextplayer.core.ui.R

@Composable
fun CreatePlaylistDialog(
    title: String,
    isSaving: Boolean,
    onDismissRequest: () -> Unit,
    onCreate: (String) -> Unit,
    error: String? = null,
    canCreate: Boolean = true,
) {
    var name by rememberSaveable { mutableStateOf("") }
    val trimmedName = name.trim()
    val canSubmit = canCreate && !isSaving && trimmedName.isNotEmpty()
    val containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val titleColor = if (containerColor.luminance() > 0.5f) {
        Color.Black
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val fieldShape = RoundedCornerShape(16.dp)

    Dialog(
        onDismissRequest = { if (!isSaving) onDismissRequest() },
        properties = NextDialogDefaults.dialogProperties,
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = NextDialogDefaults.dialogMargin)
                .widthIn(max = 440.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = containerColor,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                )
                NextOutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.playlist_name)) },
                    enabled = !isSaving,
                    shape = fieldShape,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (canSubmit) onCreate(trimmedName) },
                    ),
                    isError = error != null,
                    supportingText = error?.let { message -> { Text(text = message) } },
                )
                if (isSaving) {
                    Text(
                        text = stringResource(R.string.saving_playlist),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = onDismissRequest,
                        enabled = !isSaving,
                        modifier = Modifier.weight(1f).tvFocusRing(),
                    ) {
                        Text(text = stringResource(R.string.cancel))
                    }
                    Button(
                        onClick = { onCreate(trimmedName) },
                        enabled = canSubmit,
                        shape = fieldShape,
                        modifier = Modifier.weight(1f).tvFocusRing(shape = fieldShape),
                    ) {
                        Text(text = stringResource(R.string.create))
                    }
                }
            }
        }
    }
}
