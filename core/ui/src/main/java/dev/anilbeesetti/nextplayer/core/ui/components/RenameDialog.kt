package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.common.extensions.isValidFileName
import dev.anilbeesetti.nextplayer.core.ui.R
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

@Composable
fun RenameDialog(name: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var mediaName by rememberSaveable { mutableStateOf(value = name) }
    val focusRequester = remember { FocusRequester() }
    val fieldShape = MaterialTheme.shapes.large
    val actionShapes = ButtonDefaults.shapes()

    ExpressiveDialog(
        title = stringResource(R.string.rename_to),
        onDismissRequest = onDismiss,
    ) {
        NextOutlinedTextField(
            value = mediaName,
            onValueChange = { mediaName = it },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester = focusRequester)
                .tvFocusRing(shape = fieldShape),
            shape = fieldShape,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                space = 8.dp,
                alignment = Alignment.End,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = onDismiss,
                shapes = actionShapes,
                modifier = Modifier.tvFocusRing(shape = actionShapes.shape),
            ) { Text(text = stringResource(R.string.cancel)) }
            Button(
                enabled = mediaName.isValidFileName(),
                onClick = { onDone(mediaName) },
                shapes = actionShapes,
                modifier = Modifier.tvFocusRing(shape = actionShapes.shape),
            ) { Text(text = stringResource(R.string.done)) }
        }
    }

    LaunchedEffect(key1 = Unit) {
        // To fix focus requester not initialized error on screen rotation
        delay(200.milliseconds)
        focusRequester.requestFocus()
    }
}
