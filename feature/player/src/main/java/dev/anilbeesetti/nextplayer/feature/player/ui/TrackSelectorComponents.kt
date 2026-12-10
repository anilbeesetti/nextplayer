package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.TertiaryLeadingActionButton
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
    maxTitleLines: Int = Int.MAX_VALUE,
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
        content = {
            Text(
                text = text,
                maxLines = maxTitleLines,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = description?.let { { Text(text = it) } },
        onClick = onClick,
    )
}

@Composable
internal fun AddLocalTrackButton(descriptionRes: Int, onClick: () -> Unit) {
    val description = stringResource(descriptionRes)
    TertiaryLeadingActionButton(
        label = stringResource(R.string.add),
        icon = NextIcons.Add,
        onClick = onClick,
        shape = CircleShape,
        modifier = Modifier.semantics { contentDescription = description },
    )
}
