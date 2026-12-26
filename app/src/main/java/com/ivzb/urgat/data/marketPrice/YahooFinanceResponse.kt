package com.ivzb.urgat.data.marketPrice

import kotlinx.serialization.Serializable

@Serializable
data class YahooFinanceResponse(
    val chart: Chart,
) {

    @Serializable
    data class Chart(
        val result: List<Result>,
    )

    @Serializable
    data class Result(
        val meta: Meta,
        val timestamp: List<Long> = emptyList(),
        val indicators: Indicators? = null,
    )

    @Serializable
    data class Indicators(
        val quote: List<Quote> = emptyList(),
    )

    @Serializable
    data class Quote(
        val close: List<Double?> = emptyList(),
    )

    @Serializable
    data class Meta(
        val regularMarketPrice: Double,
        val currency: String,
        val shortName: String,
        val chartPreviousClose: Double? = null,
        val priceHint: Int,
    )
}
