package dev.anilbeesetti.nextplayer.settings.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.settings.PreferenceScreenBottomPadding

@Composable
internal fun PreferenceScreenColumn(
    innerPadding: PaddingValues,
    focusModifier: Modifier,
    topPadding: Dp = 0.dp,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .then(focusModifier)
            .padding(innerPadding)
            .padding(horizontal = 16.dp)
            .padding(
                top = topPadding,
                bottom = PreferenceScreenBottomPadding,
            ),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}
