package com.ivzb.urgat.data.watchlist

import com.ivzb.urgat.util.UNKNOWN
import com.ivzb.urgat.util.calculatePnL
import com.ivzb.urgat.util.format
import com.ivzb.urgat.util.formatCurrency
import com.ivzb.urgat.util.formatPnL
import java.math.BigDecimal

data class WatchlistAsset(
    val id: String,
    val name: String,
    val description: String?,
    val marketPrice: BigDecimal?,
    val currency: String?,
    val previousClosePrice: BigDecimal?,
    val pricePrecision: Int?,
    val isDeleted: Boolean,
    val createdAt: Long,
    val priceHistory: List<Double>,
) {

    val priceChange: BigDecimal? by lazy {
        previousClosePrice?.let { marketPrice?.minus(it) }
    }

    val priceChangePercentage: BigDecimal? by lazy {
        previousClosePrice?.let { calculatePnL(it, marketPrice) }
    }

    /**
     * Whether a quote was actually fetched for this asset.
     *
     * Everything price related is `null` until one is, so this is what tells an asset which is
     * simply not loaded yet apart from one which is.
     */
    val hasMarketPrice: Boolean
        get() = marketPrice != null && currency != null

    fun formatMarketPrice(): String {
        val marketPrice = marketPrice ?: return UNKNOWN
        val currency = currency ?: return UNKNOWN

        return "${marketPrice.format(digits = pricePrecision)} ${currency.formatCurrency()}"
    }

    fun formatPriceChange(): String {
        val priceChange = priceChange ?: return UNKNOWN

        val change = priceChange.formatPnL(digits = pricePrecision, withPercentageSign = false)
        // the percentage is unavailable on its own when the previous close is zero, the change still is not
        val percentage = priceChangePercentage?.formatPnL() ?: return change

        return "$change ($percentage)"
    }

    fun formatCsv(): String =
        """"$id", "$name", $createdAt"""

}
