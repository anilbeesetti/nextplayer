package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import dev.anilbeesetti.nextplayer.core.ui.theme.LocalDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NextModalBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    modifier: Modifier = Modifier,
    sheetGesturesEnabled: Boolean = true,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.modalWindowInsets },
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    content: @Composable ColumnScope.() -> Unit,
) {
    val defaultScrim = BottomSheetDefaults.ScrimColor
    val scrim = if (LocalDarkTheme.current) {
        Color.White.copy(
            alpha = 0.12f,
        )
    } else {
        defaultScrim
    }
    val dialogSize = remember { mutableStateOf(IntSize.Zero) }
    val geometry = remember(sheetState) {
        mutableStateOf(
            SheetGeometry(
                0,
                0,
            ),
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        sheetGesturesEnabled = sheetGesturesEnabled,
        containerColor = containerColor,
        contentWindowInsets = contentWindowInsets,
        properties = properties,
        dragHandle = dragHandle,
        // Keep Material's outside tap handling with a transparent built-in scrim.
        scrimColor = Color.Transparent,
        modifier = Modifier
            .layout { measurable, constraints ->
                dialogSize.value = IntSize(
                    constraints.maxWidth,
                    constraints.maxHeight,
                )
                val placeable = measurable.measure(constraints)
                layout(
                    placeable.width,
                    placeable.height,
                ) {
                    placeable.place(
                        0,
                        0,
                    )
                }
            }
            .drawBehind {
                // This modifier sits before Material applies the offset, so the scrim stays fixed.
                if (!sheetState.hasExpandedState) return@drawBehind
                val viewport = dialogSize.value
                val sheet = geometry.value
                val progress = bottomSheetOpenFraction(
                    hiddenOffset = sheet.hiddenOffset,
                    sheetHeight = sheet.height,
                    offset = sheetState.requireOffset(),
                )
                drawRect(
                    color = scrim,
                    topLeft = Offset(
                        (size.width - viewport.width) / 2f,
                        0f,
                    ),
                    size = Size(
                        viewport.width.toFloat(),
                        viewport.height.toFloat(),
                    ),
                    alpha = progress,
                )
            }
            .then(modifier)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                // Material measures the hidden anchor after the caller's insets and padding.
                geometry.value = SheetGeometry(
                    constraints.maxHeight,
                    placeable.height,
                )
                layout(
                    placeable.width,
                    placeable.height,
                ) {
                    placeable.place(
                        0,
                        0,
                    )
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(
                    1f,
                    fill = false,
                )
                .nestedScroll(SheetContentScrollConnection),
            content = content,
        )
    }
}

// Keep downward overflow from a child scroller out of the sheet's drag handler.
private object SheetContentScrollConnection : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = Offset(
        x = 0f,
        y = available.y.coerceAtLeast(0f),
    )

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = Velocity(
        x = 0f,
        y = available.y.coerceAtLeast(0f),
    )
}

internal fun bottomSheetOpenFraction(hiddenOffset: Int, sheetHeight: Int, offset: Float): Float =
    if (sheetHeight > 0) {
        ((hiddenOffset - offset) / sheetHeight).coerceIn(
            0f,
            1f,
        )
    } else {
        0f
    }

private data class SheetGeometry(val hiddenOffset: Int, val height: Int)
