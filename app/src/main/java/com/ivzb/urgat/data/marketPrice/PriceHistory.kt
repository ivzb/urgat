package com.ivzb.urgat.data.marketPrice

import java.math.BigDecimal

data class PriceHistory(
    val range: PriceHistoryRange,
    val prices: List<Double>,
    val baseline: Double?,
    val times: List<Long> = emptyList(),
) {

    val change: Double?
        get() = baseline?.let { baseline -> prices.lastOrNull()?.minus(baseline) }

}

/** Change of a quote over a period, along with the [baseline] price it is measured against. */
data class PriceChange(
    val amount: BigDecimal,
    val baseline: BigDecimal,
)

/**
 * Change of the quote's current [price] over the selected [range].
 *
 * The day is measured against the [previousClose], every other range against the baseline of
 * this history - but only once the history of that very [range] is loaded, as a previous one may
 * still be shown while the new one is fetched. `null` when the change is not known (yet).
 */
fun PriceHistory?.changeOver(
    range: PriceHistoryRange,
    price: BigDecimal?,
    previousClose: BigDecimal?,
): PriceChange? {
    val (end, baseline) = if (range == PriceHistoryRange.DAY) {
        price to previousClose
    } else {
        val history = this?.takeIf { it.range == range }

        (price ?: history?.prices?.lastOrNull()?.toBigDecimal()) to history?.baseline?.toBigDecimal()
    }

    if (end == null || baseline == null) return null

    return PriceChange(amount = end - baseline, baseline = baseline)
}
