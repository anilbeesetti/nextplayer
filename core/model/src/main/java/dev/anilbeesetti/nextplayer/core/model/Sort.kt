package dev.anilbeesetti.nextplayer.core.model

import kotlin.comparisons.reversed as kotlinReversed
import kotlinx.serialization.Serializable

@Serializable
data class Sort(val by: By, val order: Order) {
    enum class By {
        TITLE,
        LENGTH,
        PATH,
        SIZE,
        DATE,
        DEFAULT,
    }

    enum class Order {
        ASCENDING,
        DESCENDING,
    }

    fun videoComparator(): Comparator<Video> {
        val videoTitleComparator: Comparator<Video> = Comparator { video1, video2 ->
            return@Comparator compareNaturalOrderIgnoringCase(
                video1.displayName,
                video2.displayName,
            )
        }

        val videoPathComparator: Comparator<Video> = Comparator { video1, video2 ->
            return@Comparator compareNaturalOrderIgnoringCase(
                video1.path,
                video2.path,
            )
        }

        val comparator = when (by) {
            By.DEFAULT -> return Comparator { _, _ -> 0 }
            By.TITLE -> videoTitleComparator
            By.LENGTH -> compareBy<Video> { it.duration }.then(comparator = videoTitleComparator)
            By.PATH -> videoPathComparator
            By.SIZE -> compareBy<Video> { it.size }.then(comparator = videoTitleComparator)
            By.DATE -> compareBy<Video> { it.dateModified }.then(comparator = videoTitleComparator)
        }

        return when (order) {
            Order.ASCENDING -> comparator
            Order.DESCENDING -> comparator.reversedCompat()
        }
    }

    fun folderComparator(): Comparator<Folder> {
        val folderNameComparator: Comparator<Folder> = Comparator { folder1, folder2 ->
            return@Comparator compareNaturalOrderIgnoringCase(
                folder1.name,
                folder2.name,
            )
        }

        val folderPathComparator: Comparator<Folder> = Comparator { folder1, folder2 ->
            return@Comparator compareNaturalOrderIgnoringCase(
                folder1.path,
                folder2.path,
            )
        }

        val comparator = when (by) {
            By.DEFAULT -> return Comparator { _, _ -> 0 }

            By.TITLE -> folderNameComparator

            By.LENGTH -> compareBy<Folder> {
                it.totalDuration
            }.then(comparator = folderNameComparator)

            By.PATH -> folderPathComparator

            By.SIZE -> compareBy<Folder> { it.totalSize }.then(comparator = folderNameComparator)

            By.DATE -> compareBy<Folder> { it.dateModified }.then(comparator = folderNameComparator)
        }

        return when (order) {
            Order.ASCENDING -> comparator
            Order.DESCENDING -> comparator.reversedCompat()
        }
    }

    fun networkFileComparator(): Comparator<NetworkFile> {
        val nameComparator = Comparator<NetworkFile> { first, second ->
            compareNaturalOrderIgnoringCase(
                first.name,
                second.name,
            )
        }
        val comparator = when (by) {
            By.DEFAULT -> return Comparator { _, _ -> 0 }

            By.TITLE, By.LENGTH -> nameComparator

            By.PATH -> Comparator<NetworkFile> { first, second ->
                compareNaturalOrderIgnoringCase(
                    first.path,
                    second.path,
                )
            }

            By.SIZE -> compareBy<NetworkFile> { it.size }.then(comparator = nameComparator)

            By.DATE -> compareBy<NetworkFile> {
                it.modified ?: 0L
            }.then(comparator = nameComparator)
        }.thenBy { it.path }
        val orderedComparator = when (order) {
            Order.ASCENDING -> comparator
            Order.DESCENDING -> comparator.reversedCompat()
        }
        // Keep folders first regardless of the selected sort direction.
        return compareByDescending<NetworkFile> {
            it.isDirectory
        }.then(comparator = orderedComparator)
    }

    fun playlistItemComparator(): Comparator<PlaylistItem> {
        val byTitle = Comparator<PlaylistItem> { first, second ->
            compareNaturalOrderIgnoringCase(
                first.displayTitle,
                second.displayTitle,
            )
        }
        val comparator = when (by) {
            By.DEFAULT -> compareBy { it.position }

            By.TITLE -> byTitle

            By.LENGTH -> compareBy<PlaylistItem> { it.video?.duration ?: 0L }.then(byTitle)

            By.DATE -> compareBy<PlaylistItem> { it.video?.dateModified ?: 0L }.then(byTitle)

            By.SIZE -> compareBy<PlaylistItem> { it.video?.size ?: 0L }.then(byTitle)

            By.PATH -> Comparator<PlaylistItem> { first, second ->
                compareNaturalOrderIgnoringCase(
                    first.supportingText,
                    second.supportingText,
                )
            }.then(byTitle)
        }
        return if (order == Order.DESCENDING && by != By.DEFAULT) {
            comparator.reversedCompat()
        } else {
            comparator
        }
    }

    companion object {
        val DEFAULT_PLAYLIST_ORDER = Sort(
            by = By.DEFAULT,
            order = Order.ASCENDING,
        )
    }
}

private fun compareNaturalOrderIgnoringCase(first: String, second: String): Int {
    // Keep whole-string Unicode lowercasing for non-ASCII names, including contextual mappings.
    return if (first.isAscii() && second.isAscii()) {
        compareNaturalOrder(
            first,
            second,
            ignoreAsciiCase = true,
        )
    } else {
        compareNaturalOrder(
            first.lowercase(),
            second.lowercase(),
            ignoreAsciiCase = false,
        )
    }
}

private fun String.isAscii(): Boolean = all { it.code < 128 }

private fun compareNaturalOrder(first: String, second: String, ignoreAsciiCase: Boolean): Int {
    var firstStart = 0
    var secondStart = 0
    while (firstStart < first.length && secondStart < second.length) {
        val firstNumeric = first[firstStart].isAsciiDigit()
        val secondNumeric = second[secondStart].isAsciiDigit()
        val firstEnd = first.chunkEnd(
            firstStart,
            firstNumeric,
        )
        val secondEnd = second.chunkEnd(
            secondStart,
            secondNumeric,
        )
        val compareNumbers = firstNumeric && secondNumeric
        val firstValueStart = if (compareNumbers) {
            first.skipLeadingZeros(
                firstStart,
                firstEnd,
            )
        } else {
            firstStart
        }
        val secondValueStart = if (compareNumbers) {
            second.skipLeadingZeros(
                secondStart,
                secondEnd,
            )
        } else {
            secondStart
        }
        val firstLength = firstEnd - firstValueStart
        val secondLength = secondEnd - secondValueStart

        if (compareNumbers && firstLength != secondLength) {
            return firstLength - secondLength
        }

        for (offset in 0 until minOf(
            firstLength,
            secondLength,
        )) {
            val left = first[firstValueStart + offset]
            val right = second[secondValueStart + offset]
            val difference = if (ignoreAsciiCase && left != right) {
                left.lowercaseAscii() - right.lowercaseAscii()
            } else {
                left - right
            }
            if (difference != 0) return difference
        }
        if (firstLength != secondLength) return firstLength - secondLength

        firstStart = firstEnd
        secondStart = secondEnd
    }
    return (first.length - firstStart) - (second.length - secondStart)
}

private fun String.skipLeadingZeros(start: Int, end: Int): Int {
    var index = start
    while (index < end && this[index] == '0') index++
    return index
}

private fun String.chunkEnd(start: Int, numeric: Boolean): Int {
    var end = start + 1
    while (end < length && this[end].isAsciiDigit() == numeric) end++
    return end
}

private fun Char.lowercaseAscii(): Char = if (this in 'A'..'Z') this + ('a' - 'A') else this

// The length-based numeric ordering is contract-safe only for the contiguous ASCII digit range.
private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'

fun <T> Comparator<T>.reversedCompat(): Comparator<T> = kotlinReversed()

fun <T> Sort.nameOrDateComparator(
    name: (T) -> String,
    createdAt: (T) -> Long,
    id: (T) -> Long,
): Comparator<T> {
    val comparator = if (by == Sort.By.DATE) {
        compareBy(createdAt)
    } else {
        compareBy(
            String.CASE_INSENSITIVE_ORDER,
            name,
        )
    }.thenBy(id)
    return if (order == Sort.Order.ASCENDING) comparator else comparator.reversedCompat()
}
