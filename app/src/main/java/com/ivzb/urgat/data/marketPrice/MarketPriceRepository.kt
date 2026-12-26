package com.ivzb.urgat.data.marketPrice

import kotlinx.coroutines.flow.Flow

interface MarketPriceRepository {

    val refreshFlow: Flow<Unit>

    val lastFetchedAt: Long?

    suspend fun fetchPrice(symbol: String): MarketPrice?

    suspend fun fetchPriceHistory(symbol: String, range: PriceHistoryRange): PriceHistory?

    suspend fun clearCache()

}
