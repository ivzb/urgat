package com.ivzb.urgat.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchableTopBarTest {

    @Test
    fun `lagging echo of typed text does not overwrite the search field`() {
        assertFalse(isExternalSearchQueryClear(searchQuery = "moun", text = "mountain"))
    }

    @Test
    fun `external clear empties the search field`() {
        assertTrue(isExternalSearchQueryClear(searchQuery = "", text = "mountain"))
    }

    @Test
    fun `empty search field is already in sync with a cleared query`() {
        assertFalse(isExternalSearchQueryClear(searchQuery = "", text = ""))
    }
}
