package com.ivzb.urgat.data.marketPrice

data class PriceHistory(
    val range: PriceHistoryRange,
    val prices: List<Double>,
    val baseline: Double?,
    val times: List<Long> = emptyList(),
) {

    val change: Double?
        get() = baseline?.let { baseline -> prices.lastOrNull()?.minus(baseline) }

}
