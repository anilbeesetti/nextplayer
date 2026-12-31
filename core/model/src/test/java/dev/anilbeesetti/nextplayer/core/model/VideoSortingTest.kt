package dev.anilbeesetti.nextplayer.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoSortingTest {
    @Test
    fun `natural ordering preserves numeric runs unicode case folding and stable ties`() {
        val names = listOf(
            "Episode 10",
            "episode 2",
            "Episode 02",
            "EPISODE 2",
            "Episode 100000000000000000000",
            "Kelvin 10",
            "kelvin 2",
            "ΟΣ 10",
            "ος 2",
        )
        val videos = names.map { Video.sample.copy(nameWithExtension = "$it.mp4") }
        val ascending = Sort(
            by = Sort.By.TITLE,
            order = Sort.Order.ASCENDING,
        )
        val descending = ascending.copy(order = Sort.Order.DESCENDING)

        assertEquals(
            listOf(
                1,
                2,
                3,
                0,
                4,
                6,
                5,
                8,
                7,
            ).map(names::get),
            videos.sortedWith(ascending.videoComparator()).map(Video::displayName),
        )
        assertEquals(
            listOf(
                7,
                8,
                5,
                6,
                4,
                0,
                1,
                2,
                3,
            ).map(names::get),
            videos.sortedWith(descending.videoComparator()).map(Video::displayName),
        )
    }
}
