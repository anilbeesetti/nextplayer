package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

@Composable
fun AnimatedListSelectionToolbar(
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
        label = "List selection toolbar",
    ) { count ->
        if (count == null) normalActions() else selectionActions(count)
    }
}
