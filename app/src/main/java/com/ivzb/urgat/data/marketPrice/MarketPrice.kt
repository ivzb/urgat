package com.ivzb.urgat.data.marketPrice

import java.math.BigDecimal

data class MarketPrice(
    val symbol: String,
    val description: String,
    val price: BigDecimal,
    val currency: String,
    val previousClosePrice: BigDecimal,
    val pricePrecision: Int,
    val priceHistory: List<Double>,
    val priceHistoryTimes: List<Long> = emptyList(),
)
