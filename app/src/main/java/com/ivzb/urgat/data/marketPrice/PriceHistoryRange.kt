package com.ivzb.urgat.data.marketPrice

enum class PriceHistoryRange(
    val range: String,
    val interval: String,
) {
    DAY(range = "1d", interval = "15m"),
    WEEK(range = "5d", interval = "30m"),
    MONTH(range = "1mo", interval = "60m"),
    YEAR(range = "1y", interval = "1d"),
    YEAR_TO_DATE(range = "ytd", interval = "1d"),
    ALL_TIME(range = "max", interval = "1mo"),
}
