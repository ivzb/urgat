package com.ivzb.urgat.domain.investment

import com.ivzb.urgat.data.marketPrice.PriceHistory
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import java.math.BigDecimal

/**
 * A holding worth [value] now, its worth at any other time following its quote's [history] -
 * staying the same throughout without one.
 */
internal class PortfolioHolding(
    val value: BigDecimal,
    val history: PriceHistory?,
)

/**
 * The combined worth of the [holdings] over the [range], measured against the [baseline].
 *
 * Quotes trade at different times, so each holding is valued at every time any of them has a
 * price - at its latest price by then, or its first one before it starts trading. Holdings whose
 * history can't be placed in time are counted at their current worth throughout, so the series
 * always ends at the worth of all of them. `null` when there is not enough to draw.
 */
internal fun portfolioHistory(
    range: PriceHistoryRange,
    holdings: List<PortfolioHolding>,
    baseline: Double?,
): PriceHistory? {
    val (timed, untimed) = holdings.partition { holding ->
        val history = holding.history

        history != null &&
            history.prices.isNotEmpty() &&
            history.times.size == history.prices.size &&
            history.prices.last() != 0.0
    }

    val times = timed.flatMap { it.history?.times.orEmpty() }.distinct().sorted()

    if (times.size < 2) return null

    val constant = untimed.sumOf { it.value.toDouble() }

    return PriceHistory(
        range = range,
        prices = times.map { time -> constant + timed.sumOf { it.valueAt(time) } },
        baseline = baseline,
        times = times,
    )
}

private fun PortfolioHolding.valueAt(time: Long): Double {
    val history = history ?: return value.toDouble()
    val found = history.times.binarySearch(time)
    val index = if (found >= 0) found else (-found - 2).coerceAtLeast(0)

    return value.toDouble() * history.prices[index] / history.prices.last()
}
