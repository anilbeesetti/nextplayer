package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TrackSelectorRow(
    text: String,
    selected: Boolean,
    isFirstItem: Boolean,
    onClick: () -> Unit,
    isLastItem: Boolean = false,
    description: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    NextSegmentedListItem(
        modifier = Modifier.fillMaxWidth().semantics { role = Role.RadioButton },
        selected = selected,
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        colors = ListItemDefaults.segmentedColors(
            contentColor = colors.onSurface,
            selectedContainerColor = colors.secondaryContainer,
            selectedContentColor = colors.onSecondaryContainer,
        ),
        contentPadding = PaddingValues(
            horizontal = 16.dp,
            vertical = 12.dp,
        ),
        trailingContent = {
            RadioButton(
                selected = selected,
                onClick = null,
            )
        },
        content = { Text(text = text) },
        supportingContent = description?.let { { Text(text = it) } },
        onClick = onClick,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OpenLocalTrackButton(labelRes: Int, onClick: () -> Unit) {
    val shapes = ButtonDefaults.shapes()
    FilledTonalButton(
        modifier = Modifier.fillMaxWidth().tvFocusRing(shape = shapes.shape),
        shapes = shapes,
        onClick = onClick,
    ) {
        Icon(
            imageVector = NextIcons.FileOpen,
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.IconSize),
        )
        Text(
            text = stringResource(labelRes),
            modifier = Modifier.padding(start = ButtonDefaults.IconSpacing),
        )
    }
}
