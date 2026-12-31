package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.SplitButtonShapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.listActionLabelStyle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ListActionsWithSort(
    leadingLabel: String,
    leadingIcon: ImageVector,
    onLeadingClick: () -> Unit,
    trailingLabel: String,
    trailingIcon: ImageVector,
    onTrailingClick: () -> Unit,
    onSort: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 14.dp,
                top = 13.dp,
                end = 14.dp,
                bottom = 8.dp,
            )
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            SplitButtonLayout(
                spacing = 4.dp,
                leadingButton = {
                    TertiaryLeadingActionButton(
                        label = leadingLabel,
                        icon = leadingIcon,
                        onClick = onLeadingClick,
                    )
                },
                trailingButton = {
                    SplitButtonDefaults.TrailingButton(
                        onClick = onTrailingClick,
                        modifier = Modifier.tvFocusRing(
                            shape = SplitButtonDefaults.trailingButtonShapesFor(
                                SplitButtonDefaults.SmallContainerHeight,
                            ).shape,
                        ),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.secondaryContainer,
                            contentColor = colors.onSecondaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(
                            imageVector = trailingIcon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = trailingLabel,
                            style = listActionLabelStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            )
        }
        FilledTonalIconButton(
            onClick = onSort,
            modifier = Modifier.tvFocusRing().size(42.dp),
        ) {
            Icon(
                imageVector = NextIcons.Sort,
                contentDescription = stringResource(R.string.sort_by),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TertiaryLeadingActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    enabled: Boolean = true,
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(),
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ),
) {
    val shapes = if (shape == null) {
        SplitButtonDefaults.leadingButtonShapesFor(SplitButtonDefaults.SmallContainerHeight)
    } else {
        SplitButtonShapes(
            shape = shape,
            pressedShape = ButtonDefaults.shapes().pressedShape,
            checkedShape = null,
        )
    }
    SplitButtonDefaults.TonalLeadingButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.tvFocusRing(shape = shapes.shape),
        shapes = shapes,
        elevation = elevation,
        colors = colors,
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = label,
            style = listActionLabelStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
