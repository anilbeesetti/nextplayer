package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.DropdownMenuPopupPositionProvider
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NextOverflowMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    visibleAnchorGap: Dp? = null,
    shape: Shape = MaterialTheme.shapes.extraLarge,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shadowPadding = 16.dp
    val menuPositionProvider = if (visibleAnchorGap == null) {
        MenuDefaults.rememberDropdownMenuPopupPositionProvider(
            dropdownMenuAnchorPosition = MenuAnchorPosition.Below,
            offset = DpOffset(
                0.dp,
                -shadowPadding,
            ),
        )
    } else {
        val density = LocalDensity.current
        val paddingPx = with(density) { shadowPadding.roundToPx() }
        val gapPx = with(density) { visibleAnchorGap.roundToPx() }
        remember(
            paddingPx,
            gapPx,
        ) {
            ShadowPaddedMenuPositionProvider(
                paddingPx,
                gapPx,
            )
        }
    }
    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        popupPositionProvider = menuPositionProvider,
        properties = if (visibleAnchorGap == null) {
            MenuDefaults.DefaultMenuProperties
        } else {
            PopupProperties(
                focusable = true,
                clippingEnabled = false,
            )
        },
    ) {
        Box(
            modifier = Modifier
                .padding(shadowPadding)
                .dropShadow(
                    shape = shape,
                    shadow = Shadow(
                        radius = 12.dp,
                        spread = 2.dp,
                        color = Color.Black.copy(alpha = 0.10f),
                        offset = DpOffset(
                            x = 0.dp,
                            y = 2.dp,
                        ),
                    ),
                ),
        ) {
            DropdownMenuGroup(
                shapes = MenuDefaults.groupShapes(
                    shape = shape,
                    inactiveShape = shape,
                ),
                shadowElevation = 0.dp,
                // Expressive menu items already inset their state layer by 4 dp horizontally.
                contentPadding = PaddingValues(
                    horizontal = 0.dp,
                    vertical = 4.dp,
                ),
                content = content,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal class ShadowPaddedMenuPositionProvider(
    private val shadowPaddingPx: Int,
    private val gapPx: Int,
) : DropdownMenuPopupPositionProvider {
    override var transformOrigin by mutableStateOf(TransformOrigin.Center)
        private set

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        // The transparent shadow can extend outside the window while the menu stays inside.
        val menuWidth = (popupContentSize.width - 2 * shadowPaddingPx).coerceAtLeast(0)
        val menuHeight = (popupContentSize.height - 2 * shadowPaddingPx).coerceAtLeast(0)
        val maxX = (windowSize.width - menuWidth).coerceAtLeast(0)
        val maxY = (windowSize.height - menuHeight).coerceAtLeast(0)
        val leftAligned = anchorBounds.left
        val rightAligned = anchorBounds.right - menuWidth
        val startAligned = if (layoutDirection == LayoutDirection.Ltr) leftAligned else rightAligned
        val endAligned = if (layoutDirection == LayoutDirection.Ltr) rightAligned else leftAligned
        val x = when {
            startAligned in 0..maxX -> startAligned

            endAligned in 0..maxX -> endAligned

            else -> startAligned.coerceIn(
                0,
                maxX,
            )
        }
        val below = anchorBounds.bottom + gapPx
        val above = anchorBounds.top - gapPx - menuHeight
        val y = when {
            below in 0..maxY -> below

            above in 0..maxY -> above

            anchorBounds.center.y < windowSize.height / 2 -> below.coerceIn(
                0,
                maxY,
            )

            else -> above.coerceIn(
                0,
                maxY,
            )
        }

        val offset = IntOffset(
            x - shadowPaddingPx,
            y - shadowPaddingPx,
        )
        transformOrigin = TransformOrigin(
            pivotFractionX = (
                (anchorBounds.center.x - offset.x).toFloat() /
                    popupContentSize.width.coerceAtLeast(1)
                ).coerceIn(
                0f,
                1f,
            ),
            pivotFractionY = (
                (anchorBounds.center.y - offset.y).toFloat() /
                    popupContentSize.height.coerceAtLeast(1)
                ).coerceIn(
                0f,
                1f,
            ),
        )
        return offset
    }
}

@Composable
fun NextListItemIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlighted: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val containerColor = if (highlighted) colors.onPrimaryContainer else colors.surfaceContainerHigh
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(36.dp)
            .padding(end = 4.dp)
            .tvFocusRing(),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = containerColor,
            contentColor = if (highlighted) colors.primaryContainer else colors.onSurface,
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NextOverflowMenuItem(
    label: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    selected: Boolean? = null,
) {
    DropdownMenuItem(
        text = { Text(text = label) },
        onClick = onClick,
        enabled = enabled,
        modifier = if (selected != null) {
            Modifier.semantics { this.selected = selected }
        } else {
            Modifier
        },
        shape = CircleShape,
        leadingIcon = icon?.let { imageVector ->
            {
                Icon(
                    imageVector = imageVector,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        trailingContent = if (selected == true) {
            {
                Icon(
                    NextIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            null
        },
    )
}
