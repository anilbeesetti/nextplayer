package dev.anilbeesetti.nextplayer.core.ui.components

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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.listActionLabelStyle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ListSelectionToolbar(
    selectionCount: Int,
    totalItemsSize: Int,
    onExitSelection: () -> Unit,
    onDeselectAll: () -> Unit,
    onSelectAll: () -> Unit,
    modifier: Modifier = Modifier,
    focusModifier: Modifier = Modifier,
    enabled: Boolean = true,
    actions: @Composable () -> Unit,
) {
    val allSelected = totalItemsSize > 0 && selectionCount == totalItemsSize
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
                        onClick = onExitSelection,
                        enabled = enabled,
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
                            style = listActionLabelStyle.copy(
                                fontWeight = FontWeight.SemiBold,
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
                            onDeselectAll
                        } else {
                            onSelectAll
                        },
                        enabled = enabled,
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
                            style = listActionLabelStyle,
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
