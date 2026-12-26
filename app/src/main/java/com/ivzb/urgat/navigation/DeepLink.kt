package com.ivzb.urgat.navigation

import android.net.Uri
import com.ivzb.urgat.ui.finance.FinanceRoute

sealed interface DeepLink {

    data class WatchlistAsset(val id: String) : DeepLink

    companion object {

        const val SCHEME = "urgat"

        const val WATCHLIST_HOST = "watchlist"

        fun parse(scheme: String?, host: String?, pathSegments: List<String>): DeepLink? {
            if (!SCHEME.equals(scheme, ignoreCase = true)) {
                return null
            }

            return when {
                WATCHLIST_HOST.equals(host, ignoreCase = true) ->
                    pathSegments
                        .singleOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?.let(::WatchlistAsset)

                else -> null
            }
        }
    }
}

fun Uri.toDeepLink(): DeepLink? = DeepLink.parse(scheme, host, pathSegments.orEmpty())

fun DeepLink.toUri(): Uri = when (this) {
    is DeepLink.WatchlistAsset -> Uri.Builder()
        .scheme(DeepLink.SCHEME)
        .authority(DeepLink.WATCHLIST_HOST)
        .appendPath(id)
        .build()
}

fun UrgatNavActions.navigateToDeepLink(deepLink: DeepLink) {
    when (deepLink) {
        is DeepLink.WatchlistAsset -> {
            navigator.navigate(FinanceRoute)
            navigateToEditWatchlistAsset(deepLink.id)
        }
    }
}
