package dev.anilbeesetti.nextplayer.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderSortingTest {
    private val ascending = Sort(
        by = Sort.By.TITLE,
        order = Sort.Order.ASCENDING,
    )

    @Test
    fun `zero padded folder titles sort by numeric value in both directions`() {
        val titles = listOf(
            "4k and hdr test files",
            "01. 5% steps",
        )
        val folders = titles.map { Folder.sample.copy(name = it) }

        assertEquals(
            titles.reversed(),
            folders.sortedWith(ascending.folderComparator()).map(Folder::name),
        )
        val descending = ascending.copy(order = Sort.Order.DESCENDING)
        assertEquals(
            titles,
            folders.sortedWith(descending.folderComparator()).map(Folder::name),
        )
    }

    @Test
    fun `equal numbers continue comparing the rest of the title`() {
        val comparator = ascending.folderComparator()
        val paddedOne = Folder.sample.copy(name = "0001")
        val one = Folder.sample.copy(name = "1")
        val longerTitle = Folder.sample.copy(name = "1k")

        assertEquals(
            0,
            comparator.compare(
                paddedOne,
                one,
            ),
        )
        assertTrue(
            comparator.compare(
                paddedOne,
                longerTitle,
            ) < 0,
        )
        assertTrue(
            comparator.compare(
                Folder.sample.copy(name = "01. A"),
                Folder.sample.copy(name = "1. B"),
            ) < 0,
        )
    }

    @Test
    fun `numeric order handles all zeros and numbers beyond machine integer limits`() {
        val titles = listOf(
            "000",
            "0",
            "02",
            "10",
            "0002147483648",
            "99999999999999999999",
        )
        val folders = titles.reversed().map { Folder.sample.copy(name = it) }
        val sorted = folders.sortedWith(ascending.folderComparator()).map(Folder::name)

        assertEquals(
            listOf(
                "0",
                "000",
            ) + titles.drop(2),
            sorted,
        )
    }
}
