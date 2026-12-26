package com.ivzb.urgat.domain.marketPrice

import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import com.ivzb.urgat.data.marketPrice.PriceHistoryRangeRepository
import javax.inject.Inject

interface UpdatePriceHistoryRangeUseCase {

    suspend operator fun invoke(range: PriceHistoryRange)

}

class DefaultUpdatePriceHistoryRangeUseCase @Inject constructor(
    private val repository: PriceHistoryRangeRepository,
) : UpdatePriceHistoryRangeUseCase {

    override suspend fun invoke(range: PriceHistoryRange) = repository.updateRange(range)

}
