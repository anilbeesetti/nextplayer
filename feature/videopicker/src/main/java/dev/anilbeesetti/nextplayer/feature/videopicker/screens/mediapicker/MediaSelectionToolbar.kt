package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionManager

val MediaPickerActionsHorizontalPadding = 14.dp

@Composable
fun AnimatedMediaSelectionToolbar(
    selectionCount: Int?,
    normalActions: @Composable () -> Unit,
    selectionActions: @Composable (Int) -> Unit,
) {
    val slideDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    AnimatedContent(
        targetState = selectionCount,
        modifier = Modifier.clipToBounds(),
        contentKey = { it != null },
        transitionSpec = {
            (slideInHorizontally { -it * slideDirection } + fadeIn()) togetherWith
                (slideOutHorizontally { it * slideDirection } + fadeOut())
        },
        label = "Media selection toolbar",
    ) { count ->
        if (count == null) normalActions() else selectionActions(count)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaSelectionToolbar(
    selectionCount: Int,
    totalItemsSize: Int,
    selectionManager: SelectionManager,
    onSelectAll: () -> Unit,
    modifier: Modifier = Modifier,
    focusModifier: Modifier = Modifier,
    actions: @Composable () -> Unit,
) {
    val allSelected = selectionCount == totalItemsSize
    Row(
        modifier = Modifier.fillMaxWidth().then(modifier),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            SplitButtonLayout(
                spacing = 4.dp,
                leadingButton = {
                    SplitButtonDefaults.TonalLeadingButton(
                        onClick = selectionManager::exitSelectionMode,
                        modifier = focusModifier,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(
                            imageVector = NextIcons.Close,
                            contentDescription = stringResource(
                                R.string.navigate_up,
                            ),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        val paddedCount = String.format(
                            LocalConfiguration.current.locales[0],
                            "%0${totalItemsSize.toString().length}d",
                            selectionCount,
                        )
                        Text(
                            text = stringResource(
                                R.string.selection_count,
                                paddedCount,
                                totalItemsSize,
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                trailingButton = {
                    SplitButtonDefaults.TrailingButton(
                        onClick = if (allSelected) {
                            selectionManager::clearSelection
                        } else {
                            onSelectAll
                        },
                        modifier = focusModifier,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(
                            imageVector = if (allSelected) {
                                NextIcons.DeselectAll
                            } else {
                                NextIcons.SelectAll
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = stringResource(
                                if (allSelected) {
                                    R.string.deselect_all
                                } else {
                                    R.string.selection_all
                                },
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            )
        }
        actions()
    }
}
