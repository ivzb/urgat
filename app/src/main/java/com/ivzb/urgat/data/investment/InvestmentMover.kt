package com.ivzb.urgat.data.investment

import com.ivzb.urgat.data.marketPrice.PriceHistory
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import java.math.BigDecimal

/**
 * How much the current holding of an [asset] gained or lost over a period, `null` when not known,
 * along with the [performance] of the holding over it - in the asset's own currency.
 */
data class InvestmentMover(
    val asset: InvestmentAsset,
    val change: BigDecimal? = null,
    val changePercentage: BigDecimal? = null,
    val performance: PriceHistory? = null,
)

/**
 * Assets ordered from the biggest winner to the biggest loser over the [range], along with the
 * [performance] of the whole portfolio - worth [value] in [currency] now.
 */
data class InvestmentMovers(
    val range: PriceHistoryRange = PriceHistoryRange.DAY,
    val movers: List<InvestmentMover> = emptyList(),
    val value: BigDecimal? = null,
    val currency: String? = null,
    val performance: PriceHistory? = null,
    val isLoading: Boolean = false,
)
