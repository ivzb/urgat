package com.ivzb.urgat.data.watchlist

import com.ivzb.urgat.util.UNKNOWN
import com.ivzb.urgat.util.formatPrice
import com.ivzb.urgat.util.formatPriceChange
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

        return marketPrice.formatPrice(currency, digits = pricePrecision)
    }

    fun formatPriceChange(): String =
        formatPriceChange(priceChange, previousClosePrice, digits = pricePrecision)

    fun formatCsv(): String =
        """"$id", "$name", $createdAt"""

}
