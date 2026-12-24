package dev.anilbeesetti.nextplayer.feature.player.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.view.accessibility.CaptioningManager
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat.getSystemService
import androidx.core.view.doOnPreDraw
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import dev.anilbeesetti.nextplayer.core.model.Font
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButtonBlackAlpha
import dev.anilbeesetti.nextplayer.feature.player.extensions.toTypeface
import dev.anilbeesetti.nextplayer.feature.player.state.CuesState
import dev.anilbeesetti.nextplayer.feature.player.state.SubtitlePositionState
import java.nio.ByteBuffer

@OptIn(
    UnstableApi::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun SubtitleView(
    modifier: Modifier = Modifier,
    bitmapModifier: Modifier = modifier,
    cuesState: CuesState,
    positionState: SubtitlePositionState,
    isInPictureInPictureMode: Boolean,
    configuration: SubtitleConfiguration,
    bottomControlsTop: Float? = null,
) {
    val canReposition = cuesState.canReposition
    val highlighted = canReposition && positionState.isHighlighted
    // Playback keeps going while the subtitle is moved; the text on screen stays put until release.
    var frozenCues by remember { mutableStateOf<List<Cue>?>(null) }
    var viewport by remember { mutableStateOf<SubtitleViewport?>(null) }
    LaunchedEffect(highlighted) {
        frozenCues = cuesState.currentCues?.cues.takeIf { highlighted }
    }
    val displayedCues = frozenCues.takeIf { highlighted }
        ?: cuesState.currentCues?.cues
    val shouldMeasureBounds by rememberUpdatedState(
        canReposition && !isInPictureInPictureMode && !displayedCues.isNullOrEmpty(),
    )
    DisposableEffect(positionState) {
        onDispose { positionState.textBounds = null }
    }

    val buttonBackground = if (configuration.useMaterialYouControls) {
        IconButtonDefaults.filledTonalIconButtonColors().containerColor
    } else {
        PlayerButtonBlackAlpha
    }
    // The time row is drawn over the controls scrim, which disappears when dragging starts.
    val highlightBackground = if (configuration.controlsVisible) {
        buttonBackground
    } else {
        buttonBackground.compositeOver(PlayerButtonBlackAlpha)
    }

    AndroidView(
        modifier = (
            if (cuesState.currentCues?.cues?.any { it.bitmap != null } ==
                true
            ) {
                bitmapModifier
            } else {
                modifier
            }
            )
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                val height = coordinates.size.height
                viewport = SubtitleViewport(
                    top = coordinates.localToWindow(Offset.Zero).y,
                    bottom = coordinates.localToWindow(
                        Offset(
                            0f,
                            height.toFloat(),
                        ),
                    ).y,
                    height = height,
                )
            }
            .graphicsLayer {
                translationY =
                    if (isInPictureInPictureMode ||
                        !canReposition
                    ) {
                        0f
                    } else {
                        positionState.translationYPx
                    }
            }
            .drawBehind {
                if (!highlighted || isInPictureInPictureMode) return@drawBehind
                val bounds = positionState.textBounds?.inflate(4.dp.toPx()) ?: return@drawBehind
                drawRoundRect(
                    color = highlightBackground,
                    topLeft = bounds.topLeft,
                    size = bounds.size,
                    cornerRadius = CornerRadius(8.dp.toPx()),
                )
            },
        factory = { context ->
            SubtitleView(context).apply {
                setStyle(
                    createCaptionStyle(
                        context,
                        configuration,
                        highlighted = false,
                    ),
                )
                if (!configuration.useSystemCaptionStyle) {
                    setFixedTextSize(
                        TypedValue.COMPLEX_UNIT_SP,
                        configuration.textSize.toFloat(),
                    )
                }
                setApplyEmbeddedStyles(configuration.applyEmbeddedStyles)
                addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                    positionState.textBounds =
                        if (shouldMeasureBounds) measureDrawnBounds(view) else null
                }
            }
        },
        update = { subtitleView ->
            val controlsTop = bottomControlsTop.takeIf {
                configuration.controlsVisible && !isInPictureInPictureMode
            }
            val bottomPadding = viewport?.bottomPadding(controlsTop) ?: 0
            if (subtitleView.paddingBottom != bottomPadding) {
                subtitleView.setPadding(
                    0,
                    0,
                    0,
                    bottomPadding,
                )
            }
            subtitleView.setStyle(
                createCaptionStyle(
                    context = subtitleView.context,
                    configuration = configuration,
                    highlighted = highlighted,
                ),
            )
            subtitleView.setApplyEmbeddedStyles(configuration.applyEmbeddedStyles)
            subtitleView.setCues(displayedCues)
            if (isInPictureInPictureMode) {
                subtitleView.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION)
            } else {
                subtitleView.setFixedTextSize(
                    TypedValue.COMPLEX_UNIT_SP,
                    configuration.textSize.toFloat(),
                )
            }
            subtitleView.doOnPreDraw {
                positionState.textBounds =
                    if (shouldMeasureBounds) measureDrawnBounds(it) else null
            }
        },
    )
}

// The subtitle view draws nothing but text, so whatever it paints is where the text is. Media3 does
// not expose the text bounds, so paint into a reduced alpha mask and find the painted pixels.
private const val BOUNDS_SCALE = 3
private const val BOUNDS_MIN_ALPHA = 16

internal fun measureDrawnBounds(view: View): Rect? {
    val width = view.width / BOUNDS_SCALE
    val height = view.height / BOUNDS_SCALE
    if (width == 0 || height == 0) return null

    val bitmap = Bitmap.createBitmap(
        width,
        height,
        Bitmap.Config.ALPHA_8,
    )
    val canvas = Canvas(bitmap)
    canvas.scale(
        1f / BOUNDS_SCALE,
        1f / BOUNDS_SCALE,
    )
    view.draw(canvas)
    val rowBytes = bitmap.rowBytes
    val buffer = ByteBuffer.allocate(bitmap.byteCount)
    bitmap.copyPixelsToBuffer(buffer)
    bitmap.recycle()
    val pixels = buffer.array()

    var left = width
    var top = height
    var right = -1
    var bottom = -1
    for (y in 0 until height) {
        val rowStart = y * rowBytes
        for (x in 0 until width) {
            if ((pixels[rowStart + x].toInt() and 0xff) < BOUNDS_MIN_ALPHA) continue
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
    }
    if (right < 0) return null
    return Rect(
        left = left.toFloat() * BOUNDS_SCALE,
        top = top.toFloat() * BOUNDS_SCALE,
        right = (right + 1).toFloat() * BOUNDS_SCALE,
        bottom = (bottom + 1).toFloat() * BOUNDS_SCALE,
    )
}

@OptIn(UnstableApi::class)
private fun createCaptionStyle(
    context: Context,
    configuration: SubtitleConfiguration,
    highlighted: Boolean,
): CaptionStyleCompat {
    val captioningManager = getSystemService(
        context,
        CaptioningManager::class.java,
    )
    val style = if (configuration.useSystemCaptionStyle && captioningManager != null) {
        CaptionStyleCompat.createFromCaptionStyle(captioningManager.userStyle)
    } else {
        CaptionStyleCompat(
            android.graphics.Color.WHITE,
            android.graphics.Color.BLACK.takeIf { configuration.showBackground }
                ?: android.graphics.Color.TRANSPARENT,
            android.graphics.Color.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
            android.graphics.Color.BLACK,
            Typeface.create(
                configuration.font.toTypeface(),
                Typeface.BOLD.takeIf { configuration.textBold } ?: Typeface.NORMAL,
            ),
        )
    }
    if (!highlighted) return style
    return CaptionStyleCompat(
        style.foregroundColor,
        android.graphics.Color.TRANSPARENT,
        style.windowColor,
        style.edgeType,
        style.edgeColor,
        style.typeface,
    )
}

@Stable
data class SubtitleConfiguration(
    val useSystemCaptionStyle: Boolean,
    val showBackground: Boolean,
    val font: Font,
    val textSize: Int,
    val textBold: Boolean,
    val applyEmbeddedStyles: Boolean,
    val useMaterialYouControls: Boolean,
    val controlsVisible: Boolean,
)
