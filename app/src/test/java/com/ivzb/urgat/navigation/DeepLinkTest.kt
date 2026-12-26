package com.ivzb.urgat.navigation

import androidx.navigation3.runtime.NavKey
import com.ivzb.urgat.R
import com.ivzb.urgat.ui.addEditWatchlistAsset.AddEditWatchlistAssetRoute
import com.ivzb.urgat.ui.finance.FinanceRoute
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test

class DeepLinkTest {

    @Test
    fun `parses watchlist asset`() {
        assertEquals(
            DeepLink.WatchlistAsset("abc-123"),
            DeepLink.parse("urgat", "watchlist", listOf("abc-123")),
        )
    }

    @Test
    fun `rejects anything that is not a single watchlist asset`() {
        assertNull(DeepLink.parse("https", "watchlist", listOf("abc")))
        assertNull(DeepLink.parse("urgat", "notes", listOf("abc")))
        assertNull(DeepLink.parse("urgat", "watchlist", listOf()))
        assertNull(DeepLink.parse("urgat", "watchlist", listOf(" ")))
        assertNull(DeepLink.parse("urgat", "watchlist", listOf("abc", "def")))
    }

    @Test
    fun `watchlist asset opens its edit screen on the finance tab`() {
        val routes = mutableListOf<NavKey>()
        val navActions = UrgatNavActions(
            object : Navigator {
                override fun navigate(route: NavKey) {
                    routes += route
                }

                override fun goBack() = Unit
            }
        )

        navActions.navigateToDeepLink(DeepLink.WatchlistAsset("abc"))

        assertEquals(
            listOf<NavKey>(FinanceRoute, AddEditWatchlistAssetRoute("abc", R.string.edit_watchlist_asset)),
            routes,
        )
    }
}
