package com.ivzb.urgat.domain.marketPrice

import com.ivzb.urgat.data.marketPrice.MarketPriceRepository
import com.ivzb.urgat.data.marketPrice.PriceHistory
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import javax.inject.Inject

interface GetPriceHistoryUseCase {

    suspend operator fun invoke(symbol: String, range: PriceHistoryRange): PriceHistory?

}

class DefaultGetPriceHistoryUseCase @Inject constructor(
    private val repository: MarketPriceRepository,
) : GetPriceHistoryUseCase {

    override suspend fun invoke(symbol: String, range: PriceHistoryRange): PriceHistory? =
        repository.fetchPriceHistory(symbol, range)

}
