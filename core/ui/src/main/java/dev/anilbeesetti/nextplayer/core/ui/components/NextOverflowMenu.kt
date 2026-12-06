package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NextOverflowMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
    ) {
        Box(
            modifier = Modifier
                .padding(16.dp)
                .dropShadow(
                    shape = shape,
                    shadow = Shadow(
                        radius = 12.dp,
                        spread = 2.dp,
                        color = Color.Black.copy(alpha = 0.14f),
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
                    horizontal = 4.dp,
                    vertical = 8.dp,
                ),
                content = content,
            )
        }
    }
}
