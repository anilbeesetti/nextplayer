package dev.anilbeesetti.nextplayer.feature.more.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal fun PaddingValues.moreListBottomPadding(navigationBottomPadding: Dp): Dp = maxOf(
    calculateBottomPadding(),
    navigationBottomPadding,
) + 30.dp
