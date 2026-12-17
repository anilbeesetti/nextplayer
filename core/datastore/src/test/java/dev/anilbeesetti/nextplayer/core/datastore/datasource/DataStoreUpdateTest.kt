package dev.anilbeesetti.nextplayer.core.datastore.datasource

import androidx.datastore.core.DataStore
import dev.anilbeesetti.nextplayer.core.model.SearchHistory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class DataStoreUpdateTest {
    @Test
    fun searchHistoryUpdatePropagatesTransformCancellation() {
        val dataStore = object : DataStore<SearchHistory> {
            override val data = flowOf(SearchHistory())

            override suspend fun updateData(
                transform: suspend (t: SearchHistory) -> SearchHistory,
            ): SearchHistory = transform(SearchHistory())
        }
        val cancellation = CancellationException("Cancelled")
        val source = SearchHistoryDataSource(dataStore)

        val propagated = assertThrows(CancellationException::class.java) {
            runBlocking { source.update { throw cancellation } }
        }

        assertSame(
            cancellation,
            propagated,
        )
    }
}
