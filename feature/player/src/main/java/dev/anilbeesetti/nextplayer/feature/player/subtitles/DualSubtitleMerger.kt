package dev.anilbeesetti.nextplayer.feature.player.subtitles

import dev.anilbeesetti.nextplayer.feature.player.extensions.UTF8_SUBTITLE_FILE_SUFFIX
import java.util.Locale

/** A subtitle cue with its absolute time range in milliseconds and its plain text. */
data class SubtitleCue(val startMs: Long, val endMs: Long, val text: String)

enum class SubtitleFormat {
    SUBRIP,
    WEBVTT,
    SUBSTATION_ALPHA,
}

/**
 * Merges two external subtitle documents into one SRT document.
 *
 * Next Player renders a single text track at a time, so showing two languages together is done by
 * combining both files into one cue timeline: the upper language is the first line of every cue and
 * the lower language the second line. The result is an ordinary side-loaded subtitle, which keeps
 * subtitle delay, speed, styling and drag-to-reposition working for the pair.
 */
object DualSubtitleMerger {

    private val timecode = Regex(
        """(?:(?<hours>\d{1,3}):)?(?<minutes>\d{1,3}):(?<seconds>\d{1,2})[.,](?<fraction>\d{1,3})""",
    )
    private val blankLine = Regex("""\n\s*\n""")
    private val textTag = Regex("<[^>]*>")

    // Android's ICU regex engine rejects an unescaped closing brace, unlike the JVM engine.
    private val substationAlphaStyleBlock = Regex("""\{[^}]*\}""")
    private val illegalFileNameCharacters = Regex("[\\\\/:*?\"<>|\\u0000-\\u001F\\u007F]")
    private val defaultSubstationAlphaFields = listOf(
        "marked",
        "start",
        "end",
        "style",
        "name",
        "marginl",
        "marginr",
        "marginv",
        "effect",
        "text",
    )

    /**
     * Parses [upperText] and [lowerText], then returns them merged as a single SRT document.
     *
     * @param upperFileName used to detect the format when the extension is more telling than the
     *   document content itself.
     */
    fun mergeToSrt(
        upperText: String,
        lowerText: String,
        upperFileName: String? = null,
        lowerFileName: String? = null,
    ): String {
        val upperCues = parse(
            upperText,
            detectFormat(
                upperText,
                upperFileName,
            ),
        )
        val lowerCues = parse(
            lowerText,
            detectFormat(
                lowerText,
                lowerFileName,
            ),
        )
        return toSrt(
            mergeCues(
                upperCues,
                lowerCues,
            ),
        )
    }

    fun detectFormat(text: String, fileName: String? = null): SubtitleFormat {
        val extension = fileName?.substringAfterLast(
            '.',
            missingDelimiterValue = "",
        )?.lowercase()
        return when {
            extension == "ass" || extension == "ssa" -> SubtitleFormat.SUBSTATION_ALPHA

            extension == "vtt" || extension == "webvtt" -> SubtitleFormat.WEBVTT

            extension == "srt" -> SubtitleFormat.SUBRIP

            text.contains(
                "[Events]",
                ignoreCase = true,
            ) ||
                text.contains(
                    "[Script Info]",
                    ignoreCase = true,
                ) -> SubtitleFormat.SUBSTATION_ALPHA

            text.trimStart().startsWith(
                "WEBVTT",
                ignoreCase = true,
            ) -> SubtitleFormat.WEBVTT

            else -> SubtitleFormat.SUBRIP
        }
    }

    fun parse(text: String, format: SubtitleFormat): List<SubtitleCue> = when (format) {
        SubtitleFormat.SUBRIP, SubtitleFormat.WEBVTT -> parseLineBased(text)
        SubtitleFormat.SUBSTATION_ALPHA -> parseSubstationAlpha(text)
    }

    /**
     * Lays [upper] above [lower] on a shared timeline. Overlapping and interleaved cues are split
     * at every start and end so each output cue carries both languages for the same time range.
     */
    fun mergeCues(upper: List<SubtitleCue>, lower: List<SubtitleCue>): List<SubtitleCue> {
        val upperCues = upper.playable()
        val lowerCues = lower.playable()
        if (upperCues.isEmpty() && lowerCues.isEmpty()) return emptyList()

        val boundaries = buildList {
            upperCues.forEach { cue ->
                add(cue.startMs)
                add(cue.endMs)
            }
            lowerCues.forEach { cue ->
                add(cue.startMs)
                add(cue.endMs)
            }
        }.distinct().sorted()

        val upperSweep = CueSweep(upperCues)
        val lowerSweep = CueSweep(lowerCues)
        val merged = mutableListOf<SubtitleCue>()
        var runStart: Long? = null
        var runText = ""

        for (index in 0 until boundaries.lastIndex) {
            val segmentStart = boundaries[index]
            val text = listOf(
                upperSweep.textAt(segmentStart),
                lowerSweep.textAt(segmentStart),
            ).filter(String::isNotBlank).joinToString("\n")

            if (runStart != null && text == runText) continue

            runStart?.let {
                merged += SubtitleCue(
                    it,
                    segmentStart,
                    runText,
                )
            }
            runStart = segmentStart.takeIf { text.isNotBlank() }
            runText = text
        }
        runStart?.let {
            merged += SubtitleCue(
                it,
                boundaries.last(),
                runText,
            )
        }
        return merged
    }

    fun toSrt(cues: List<SubtitleCue>): String = buildString {
        cues.forEachIndexed { index, cue ->
            append(index + 1).append('\n')
            append(formatTime(cue.startMs))
            append(" --> ")
            append(formatTime(cue.endMs))
            append('\n')
            append(cue.text)
            append("\n\n")
        }
    }

    /** Builds the track label shown in the subtitle selector from both file names. */
    fun trackFileName(upperFileName: String, lowerFileName: String): String {
        val base = listOf(
            upperFileName,
            lowerFileName,
        )
            .map { it.substringBeforeLast('.').ifBlank { "subtitle" } }
            .joinToString(" + ")
        val safeName = base.replace(
            illegalFileNameCharacters,
            "_",
        ).trim().take(64)
        return "$safeName$UTF8_SUBTITLE_FILE_SUFFIX"
    }

    private fun parseLineBased(text: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        normalize(text).split(blankLine).forEach { block ->
            val lines = block.lines()
            val timingIndex = lines.indexOfFirst { it.contains("-->") }
            if (timingIndex < 0) return@forEach

            val timecodes = timecode.findAll(lines[timingIndex]).toList()
            val start = timecodes.firstOrNull()?.toMillis() ?: return@forEach
            val end = timecodes.getOrNull(1)?.toMillis() ?: return@forEach
            if (end <= start) return@forEach

            val cueText = cleanText(lines.drop(timingIndex + 1).joinToString("\n"))
            if (cueText.isNotBlank()) {
                cues += SubtitleCue(
                    start,
                    end,
                    cueText,
                )
            }
        }
        return cues
    }

    private fun parseSubstationAlpha(text: String): List<SubtitleCue> {
        val lines = normalize(text).lines()
        val eventsIndex = lines.indexOfFirst {
            it.trim().equals(
                "[Events]",
                ignoreCase = true,
            )
        }
        if (eventsIndex < 0) return emptyList()

        var fields = defaultSubstationAlphaFields
        val cues = mutableListOf<SubtitleCue>()
        for (line in lines.drop(eventsIndex + 1)) {
            val trimmed = line.trim()
            if (trimmed.startsWith("[")) break

            when {
                trimmed.startsWith(
                    "Format:",
                    ignoreCase = true,
                ) -> {
                    fields = trimmed.substringAfter(':')
                        .split(',')
                        .map { it.trim().lowercase() }
                }

                trimmed.startsWith(
                    "Dialogue:",
                    ignoreCase = true,
                ) -> {
                    val values = trimmed.substringAfter(':')
                        .split(
                            ',',
                            limit = fields.size,
                        )
                    if (values.size < fields.size) continue

                    val startIndex = fields.indexOf("start")
                    val endIndex = fields.indexOf("end")
                    val textIndex = fields.indexOf("text")
                    if (startIndex < 0 || endIndex < 0 || textIndex < 0) continue

                    val start = timecode.find(values[startIndex])?.toMillis() ?: continue
                    val end = timecode.find(values[endIndex])?.toMillis() ?: continue
                    if (end <= start) continue

                    val cueText = cleanText(
                        values[textIndex]
                            .replace(
                                substationAlphaStyleBlock,
                                "",
                            )
                            .replace(
                                "\\N",
                                "\n",
                            )
                            .replace(
                                "\\n",
                                "\n",
                            )
                            .replace(
                                "\\h",
                                " ",
                            ),
                    )
                    if (cueText.isNotBlank()) {
                        cues += SubtitleCue(
                            start,
                            end,
                            cueText,
                        )
                    }
                }
            }
        }
        return cues
    }

    private fun normalize(text: String): String = text
        .removePrefix("\uFEFF")
        .replace(
            "\r\n",
            "\n",
        )
        .replace(
            '\r',
            '\n',
        )

    private fun cleanText(text: String): String = text
        .replace(
            textTag,
            "",
        )
        .replace(
            "&nbsp;",
            " ",
        )
        .replace(
            "&amp;",
            "&",
        )
        .replace(
            "&lt;",
            "<",
        )
        .replace(
            "&gt;",
            ">",
        )
        .lines()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .joinToString("\n")

    private fun MatchResult.toMillis(): Long {
        val hours = groups["hours"]?.value?.toLongOrNull() ?: 0L
        val minutes = groups["minutes"]?.value?.toLongOrNull() ?: 0L
        val seconds = groups["seconds"]?.value?.toLongOrNull() ?: 0L
        val millis = (groups["fraction"]?.value ?: "0")
            .padEnd(
                3,
                '0',
            )
            .take(3)
            .toLongOrNull() ?: 0L
        return ((hours * 60 + minutes) * 60 + seconds) * 1000 + millis
    }

    private fun formatTime(milliseconds: Long): String {
        val safe = milliseconds.coerceAtLeast(0L)
        val hours = safe / 3_600_000
        val minutes = safe / 60_000 % 60
        val seconds = safe / 1_000 % 60
        val millis = safe % 1_000
        return String.format(
            Locale.ROOT,
            "%02d:%02d:%02d,%03d",
            hours,
            minutes,
            seconds,
            millis,
        )
    }

    private fun List<SubtitleCue>.playable(): List<SubtitleCue> = filter {
        it.startMs >= 0 && it.endMs > it.startMs && it.text.isNotBlank()
    }.sortedBy { it.startMs }

    /** Walks a time-sorted cue list once and reports the text playing at a given time. */
    private class CueSweep(private val cues: List<SubtitleCue>) {
        private var nextIndex = 0
        private val active = mutableListOf<SubtitleCue>()

        fun textAt(timeMs: Long): String {
            while (nextIndex < cues.size && cues[nextIndex].startMs <= timeMs) {
                active += cues[nextIndex]
                nextIndex++
            }
            active.removeAll { it.endMs <= timeMs }
            return active.map { it.text }.distinct().joinToString("\n")
        }
    }
}
