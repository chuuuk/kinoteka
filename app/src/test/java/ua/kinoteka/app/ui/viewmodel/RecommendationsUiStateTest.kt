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
    }
}
