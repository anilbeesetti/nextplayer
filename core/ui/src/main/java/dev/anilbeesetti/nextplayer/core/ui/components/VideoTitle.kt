package dev.anilbeesetti.nextplayer.core.ui.components

import android.icu.text.BreakIterator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import dev.anilbeesetti.nextplayer.core.model.VideoTitleEllipsis
import dev.anilbeesetti.nextplayer.core.model.VideoTitleLineLimit
import kotlin.math.ceil
import kotlin.math.roundToInt

val LocalVideoTitleLineLimit = compositionLocalOf { VideoTitleLineLimit.TWO }
val LocalVideoTitleEllipsis = compositionLocalOf { VideoTitleEllipsis.END }

@Composable
fun VideoTitle(
    text: String,
    style: TextStyle = LocalTextStyle.current,
    lineLimit: VideoTitleLineLimit = LocalVideoTitleLineLimit.current,
    ellipsis: VideoTitleEllipsis = LocalVideoTitleEllipsis.current,
) {
    val maxLines = lineLimit.maxLines
    val overflow = when {
        lineLimit == VideoTitleLineLimit.FULL -> TextOverflow.Clip
        ellipsis == VideoTitleEllipsis.END -> TextOverflow.Ellipsis
        ellipsis == VideoTitleEllipsis.START -> TextOverflow.StartEllipsis
        else -> TextOverflow.MiddleEllipsis
    }
    if (maxLines == 1 || overflow == TextOverflow.Clip || overflow == TextOverflow.Ellipsis) {
        val displayTitle = remember(text) { text.withFilenameBreaks() }
        val titleModifier = if (displayTitle == text) {
            Modifier
        } else {
            Modifier.semantics { this.text = AnnotatedString(text) }
        }
        Text(
            text = displayTitle,
            modifier = titleModifier,
            style = style,
            maxLines = maxLines,
            overflow = overflow,
        )
    } else {
        MultilineVideoTitle(
            title = text,
            style = style,
            maxLines = maxLines,
            ellipsis = ellipsis,
        )
    }
}

@Composable
private fun MultilineVideoTitle(
    title: String,
    style: TextStyle,
    maxLines: Int,
    ellipsis: VideoTitleEllipsis,
) {
    val textStyle = LocalTextStyle.current.merge(style)
    val color = textStyle.color.takeOrElse { LocalContentColor.current }
    val measurer = rememberTextMeasurer()
    val result = remember { mutableStateOf<TextLayoutResult?>(null) }
    val original = remember(title) { AnnotatedString(title) }
    val policy = remember(
        title,
        textStyle,
        maxLines,
        ellipsis,
        measurer,
    ) {
        object : MeasurePolicy {
            override fun MeasureScope.measure(
                measurables: List<Measurable>,
                constraints: Constraints,
            ): MeasureResult {
                val measured = measurer.measureVideoTitle(
                    title,
                    textStyle,
                    maxLines,
                    ellipsis,
                    constraints,
                )
                result.value = measured
                return layout(
                    width = constraints.constrainWidth(measured.size.width),
                    height = constraints.constrainHeight(measured.size.height),
                    alignmentLines = mapOf(
                        FirstBaseline to measured.firstBaseline.roundToInt(),
                        LastBaseline to measured.lastBaseline.roundToInt(),
                    ),
                ) {}
            }

            override fun IntrinsicMeasureScope.minIntrinsicWidth(
                measurables: List<IntrinsicMeasurable>,
                height: Int,
            ): Int {
                val intrinsics = measurer.measure(
                    title,
                    textStyle,
                ).multiParagraph.intrinsics
                return ceil(intrinsics.minIntrinsicWidth).toInt()
            }

            override fun IntrinsicMeasureScope.maxIntrinsicWidth(
                measurables: List<IntrinsicMeasurable>,
                height: Int,
            ): Int {
                val intrinsics = measurer.measure(
                    title,
                    textStyle,
                ).multiParagraph.intrinsics
                return ceil(intrinsics.maxIntrinsicWidth).toInt()
            }

            override fun IntrinsicMeasureScope.minIntrinsicHeight(
                measurables: List<IntrinsicMeasurable>,
                width: Int,
            ): Int = measurer.measureVideoTitle(
                title,
                textStyle,
                maxLines,
                ellipsis,
                Constraints(maxWidth = width),
            ).size.height

            override fun IntrinsicMeasureScope.maxIntrinsicHeight(
                measurables: List<IntrinsicMeasurable>,
                width: Int,
            ): Int = minIntrinsicHeight(
                measurables,
                width,
            )
        }
    }
    Layout(
        modifier = Modifier
            .semantics {
                text = original
                getTextLayoutResult {
                    val layout = result.value ?: return@getTextLayoutResult false
                    it.add(layout)
                }
            }
            .drawBehind {
                result.value?.let {
                    drawText(
                        it,
                        color = color,
                    )
                }
            },
        measurePolicy = policy,
    )
}

private fun TextMeasurer.measureVideoTitle(
    title: String,
    style: TextStyle,
    maxLines: Int,
    ellipsis: VideoTitleEllipsis,
    constraints: Constraints,
): TextLayoutResult {
    val textConstraints = constraints.copy(minHeight = 0)
    fun measureText(text: String) = measure(
        text = text,
        style = style,
        maxLines = maxLines,
        constraints = textConstraints,
    )

    val full = measureText(title)
    if (!full.hasVisualOverflow) return full

    val boundaries = buildList {
        val iterator = BreakIterator.getCharacterInstance()
        iterator.setText(title)
        add(iterator.first())
        while (true) {
            val boundary = iterator.next()
            if (boundary == BreakIterator.DONE) break
            add(boundary)
        }
    }

    // Android only supports native start and middle ellipses on a single line.
    var best = measureText("…")
    var low = 1
    var high = boundaries.lastIndex - 1
    while (low <= high) {
        val retained = (low + high) / 2
        val prefixLength = if (ellipsis == VideoTitleEllipsis.MIDDLE) (retained + 1) / 2 else 0
        val suffixStart = boundaries.lastIndex - (retained - prefixLength)
        val prefix = title.take(boundaries[prefixLength]).trimEnd()
        val suffix = title.substring(boundaries[suffixStart]).trimStart()
        val candidate = measureText("$prefix…$suffix")
        if (candidate.hasVisualOverflow) {
            high = retained - 1
        } else {
            best = candidate
            low = retained + 1
        }
    }
    return best
}
