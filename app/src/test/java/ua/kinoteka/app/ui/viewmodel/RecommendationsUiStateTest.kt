package ua.kinoteka.app.ui.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationsUiStateTest {

    @Test
    fun defaultsAreCleanAndClosed() {
        val state = GeminiRecommendationsUiState()
        assertEquals("", state.query)
        assertNull(state.selectedChip)
        assertEquals(0, state.scrollFirstVisibleItemIndex)
        assertEquals(0, state.scrollFirstVisibleItemScrollOffset)
        assertFalse(state.reopenOnReturn)
    }

    @Test
    fun snapshotPreservesExactScrollExpandedAndReopenFlag() {
        val state = GeminiRecommendationsUiState(
            query = "Детектив",
            selectedChip = "Детектив"
        ).copy(
            scrollFirstVisibleItemIndex = 7,
            scrollFirstVisibleItemScrollOffset = 142,
            wasExpanded = true,
            reopenOnReturn = true
        )

        assertEquals(7, state.scrollFirstVisibleItemIndex)
        assertEquals(142, state.scrollFirstVisibleItemScrollOffset)
        assertTrue(state.wasExpanded)
        assertTrue(state.reopenOnReturn)

        val closed = state.copy(reopenOnReturn = false, wasExpanded = false)
        assertFalse(closed.reopenOnReturn)
        assertFalse(closed.wasExpanded)
        assertEquals(7, closed.scrollFirstVisibleItemIndex)
        assertEquals(142, closed.scrollFirstVisibleItemScrollOffset)
        assertEquals("Детектив", closed.query)
        assertEquals("Детектив", closed.selectedChip)
    }

    @Test
    fun detailNavigationPreservesStateAndScrollSnapshot() {
        val initialState = GeminiRecommendationsUiState(
            query = "Фантастика",
            selectedChip = "Фантастика"
        ).copy(
            scrollFirstVisibleItemIndex = 3,
            scrollFirstVisibleItemScrollOffset = 88,
            wasExpanded = true,
            reopenOnReturn = false
        )

        // Simulating leaving for detail screen (saving snapshot with reopenOnReturn = true)
        val afterNav = initialState.copy(
            reopenOnReturn = true
        )

        assertEquals("Фантастика", afterNav.query)
        assertEquals("Фантастика", afterNav.selectedChip)
        assertEquals(3, afterNav.scrollFirstVisibleItemIndex)
        assertEquals(88, afterNav.scrollFirstVisibleItemScrollOffset)
        assertTrue(afterNav.wasExpanded)
        assertTrue(afterNav.reopenOnReturn)

        // Simulating return from detail screen and clearing reopen flag
        val afterReturn = afterNav.copy(reopenOnReturn = false)
        assertEquals("Фантастика", afterReturn.query)
        assertEquals("Фантастика", afterReturn.selectedChip)
        assertEquals(3, afterReturn.scrollFirstVisibleItemIndex)
        assertEquals(88, afterReturn.scrollFirstVisibleItemScrollOffset)
        assertTrue(afterReturn.wasExpanded)
        assertFalse(afterReturn.reopenOnReturn)
    }
}
