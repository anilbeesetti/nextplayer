package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.AppBarRow
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FlexibleBottomAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.thenIf
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

internal data class SelectionBarAction(
    @StringRes val label: Int,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SelectionActionsBar(
    show: Boolean,
    contentFocusRequester: FocusRequester,
    actions: List<SelectionBarAction>,
) {
    val isTv = LocalContext.current.isTelevision
    val firstActionFocusRequester = remember { FocusRequester() }
    AnimatedVisibility(
        visible = show,
        enter = slideInVertically { it },
        exit = slideOutVertically { it },
    ) {
        FlexibleBottomAppBar(
            modifier = Modifier.clip(
                MaterialTheme.shapes.largeIncreased.copy(
                    bottomStart = ZeroCornerSize,
                    bottomEnd = ZeroCornerSize,
                ),
            ),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = BottomAppBarDefaults.FlexibleFixedHorizontalArrangement,
            expandedHeight = 76.dp,
            windowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
            ),
        ) {
            BoxWithConstraints {
                val maxItemCount = if (!isTv && maxWidth < 600.dp) 4 else Int.MAX_VALUE
                val labels = actions.map { stringResource(it.label) }
                val moreLabel = stringResource(R.string.more)
                // Recreate the menu when its items change so it cannot use stale overflow indices.
                key(actions.map { it.label }) {
                    AppBarRow(
                        modifier = Modifier.thenIf(condition = isTv) {
                            focusRestorer(fallback = firstActionFocusRequester).focusGroup()
                                .focusProperties { up = contentFocusRequester }
                        },
                        maxItemCount = maxItemCount,
                        overflowIndicator = { menu ->
                            LaunchedEffect(show) {
                                if (!show) menu.dismiss()
                            }
                            SelectionAction(
                                imageVector = NextIcons.More,
                                title = moreLabel,
                                isTv = isTv,
                                isOverflow = true,
                                onClick = { if (menu.isShowing) menu.dismiss() else menu.show() },
                            )
                        },
                    ) {
                        actions.forEachIndexed { index, action ->
                            val label = labels[index]
                            customItem(
                                appbarContent = {
                                    SelectionAction(
                                        modifier = Modifier.thenIf(condition = isTv && index == 0) {
                                            focusRequester(firstActionFocusRequester)
                                        },
                                        imageVector = action.icon,
                                        title = label,
                                        isTv = isTv,
                                        onClick = action.onClick,
                                    )
                                },
                                menuContent = { menu ->
                                    DropdownMenuItem(
                                        text = { Text(text = label) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = action.icon,
                                                contentDescription = null,
                                            )
                                        },
                                        modifier = Modifier.tvFocusRing(isTv = isTv),
                                        onClick = {
                                            menu.dismiss()
                                            action.onClick()
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionAction(
    imageVector: ImageVector,
    title: String,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isOverflow: Boolean = false,
) {
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = modifier
            .widthIn(max = 112.dp)
            .defaultMinSize(
                minWidth = 72.dp,
                minHeight = 64.dp,
            )
            .tvFocusRing(
                isTv = isTv,
                shape = shape,
            )
            .clip(shape)
            .thenIf(condition = isOverflow) {
                background(MaterialTheme.colorScheme.secondaryContainer)
            }
            .clickable(onClick = onClick)
            .padding(
                horizontal = 8.dp,
                vertical = 8.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(
            space = 4.dp,
            alignment = Alignment.CenterVertically,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val color = if (isOverflow) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = color,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
