package com.hdg.simplepipe.core.ui

import com.hdg.simplepipe.core.extractor.model.ExtractionException
import com.hdg.simplepipe.core.extractor.model.ListPage
import com.hdg.simplepipe.core.extractor.model.PageCursor
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class RemotePagerTest {
    private var failNext = false
    private val pages = mutableMapOf<PageCursor<String>, ListPage<String>>()

    private fun TestScope.pager() =
        RemotePager<String>(scope = backgroundScope, key = { it }) { cursor ->
            if (failNext) throw ExtractionException.Network(IOException("offline"))
            pages.getValue(cursor)
        }

    @Test
    fun loadsPagesInOrderAndDropsRepeatedItems() =
        runTest {
            val pager = pager()
            pager.reset(page(listOf("a", "b"), page(listOf("b", "c"), page(listOf("d")))))

            pager.loadMore()
            advanceUntilIdle()
            pager.loadMore()
            advanceUntilIdle()

            val list = pager.state.value
            assertEquals(listOf("a", "b", "c", "d"), list.items)
            assertNull(list.next)
            assertFalse(list.canLoadMore)
        }

    @Test
    fun aFailedPageCanBeRetried() =
        runTest {
            val pager = pager()
            pager.reset(page(listOf("a"), page(listOf("b"))))

            failNext = true
            pager.loadMore()
            advanceUntilIdle()
            assertTrue(pager.state.value.loadMoreError is ExtractionException.Network)
            assertFalse(pager.state.value.canLoadMore)

            failNext = false
            pager.loadMore()
            advanceUntilIdle()
            assertEquals(listOf("a", "b"), pager.state.value.items)
            assertNull(pager.state.value.loadMoreError)
        }

    private fun page(
        items: List<String>,
        next: ListPage<String>? = null,
    ): ListPage<String> {
        val cursor =
            next?.let {
                PageCursor<String> { error("Loaded through the pager") }.also { cursor ->
                    pages[cursor] =
                        it
                }
            }
        return ListPage(items, cursor)
    }
}
