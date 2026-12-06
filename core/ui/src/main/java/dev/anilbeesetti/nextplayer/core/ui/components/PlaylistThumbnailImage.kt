package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter

@Composable
fun BoxScope.PlaylistThumbnailImage(
    model: Any?,
    contentScale: ContentScale,
    onSettled: (() -> Unit)? = null,
    placeholder: @Composable BoxScope.() -> Unit,
) {
    var loaded by remember(model) { mutableStateOf(false) }
    if (!loaded) placeholder()
    if (model != null) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = contentScale,
            modifier = Modifier.matchParentSize(),
            onState = { state ->
                loaded = state is AsyncImagePainter.State.Success
                if (loaded || state is AsyncImagePainter.State.Error) onSettled?.invoke()
            },
        )
    }
}
