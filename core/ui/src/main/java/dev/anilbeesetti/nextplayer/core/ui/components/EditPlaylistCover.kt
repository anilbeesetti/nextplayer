package dev.anilbeesetti.nextplayer.core.ui.components

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.common.graphics.encodePlaylistCover
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun EditPlaylistCover(bitmap: Bitmap, onBack: () -> Unit, onDone: (String) -> Unit) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val maxCropSide = minOf(
        bitmap.width,
        bitmap.height,
    ).toFloat()
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var centerX by rememberSaveable { mutableFloatStateOf(bitmap.width / 2f) }
    var centerY by rememberSaveable { mutableFloatStateOf(bitmap.height / 2f) }
    var isSaving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val cropSide = (maxCropSide / zoom).roundToInt().coerceAtLeast(1)
    val left = (centerX - cropSide / 2f).roundToInt().coerceIn(
        0,
        bitmap.width - cropSide,
    )
    val top = (centerY - cropSide / 2f).roundToInt().coerceIn(
        0,
        bitmap.height - cropSide,
    )
    val crop = IntRect(
        left,
        top,
        left + cropSide,
        top + cropSide,
    )

    Scaffold(
        topBar = {
            NextTopAppBar(
                title = stringResource(R.string.playlist_edit_cover),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = onBack,
                        modifier = Modifier.tvFocusRing(),
                    ) {
                        Icon(
                            imageVector = NextIcons.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_up),
                        )
                    }
                },
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                        ),
                    )
                    .padding(
                        horizontal = 24.dp,
                        vertical = 16.dp,
                    ),
                horizontalArrangement = Arrangement.End,
            ) {
                Button(
                    onClick = {
                        isSaving = true
                        saveFailed = false
                        scope.launch {
                            try {
                                onDone(
                                    encodePlaylistCover(
                                        bitmap,
                                        Rect(
                                            crop.left,
                                            crop.top,
                                            crop.right,
                                            crop.bottom,
                                        ),
                                    ),
                                )
                            } catch (_: IOException) {
                                saveFailed = true
                            } finally {
                                isSaving = false
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier.heightIn(min = 56.dp).tvFocusRing(),
                ) {
                    Icon(
                        imageVector = NextIcons.Check,
                        contentDescription = null,
                    )
                    Text(
                        text = stringResource(R.string.done),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        },
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            val coverSize = minOf(
                maxWidth,
                (maxHeight - 144.dp).coerceAtLeast(144.dp),
                380.dp,
            )
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.playlist_adjust_cover),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.playlist_cover_instructions),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                Canvas(
                    modifier = Modifier
                        .size(coverSize)
                        .clip(RoundedCornerShape(32.dp))
                        .pointerInput(bitmap) {
                            detectTransformGestures { centroid, pan, gestureZoom, _ ->
                                if (isSaving) return@detectTransformGestures
                                val newZoom = (zoom * gestureZoom).coerceIn(
                                    1f,
                                    5f,
                                )
                                val oldSide = maxCropSide / zoom
                                val newSide = maxCropSide / newZoom
                                val halfSide = newSide / 2f
                                val pxPerViewport = newSide / size.width
                                val zoomDelta = (oldSide - newSide) / size.width
                                centerX = (
                                    centerX + (centroid.x - size.width / 2f) * zoomDelta -
                                        pan.x * pxPerViewport
                                    )
                                    .coerceIn(
                                        halfSide,
                                        bitmap.width - halfSide,
                                    )
                                centerY = (
                                    centerY + (centroid.y - size.height / 2f) * zoomDelta -
                                        pan.y * pxPerViewport
                                    )
                                    .coerceIn(
                                        halfSide,
                                        bitmap.height - halfSide,
                                    )
                                zoom = newZoom
                            }
                        },
                ) {
                    drawImage(
                        image = image,
                        srcOffset = IntOffset(
                            crop.left,
                            crop.top,
                        ),
                        srcSize = IntSize(
                            crop.width,
                            crop.height,
                        ),
                        dstSize = IntSize(
                            size.width.roundToInt(),
                            size.height.roundToInt(),
                        ),
                    )
                }
                if (saveFailed) {
                    Text(
                        text = stringResource(R.string.playlist_cover_save_failed),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
