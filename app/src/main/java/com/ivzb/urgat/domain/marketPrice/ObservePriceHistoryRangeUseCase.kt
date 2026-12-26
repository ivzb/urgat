package com.ivzb.urgat.domain.marketPrice

import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import com.ivzb.urgat.data.marketPrice.PriceHistoryRangeRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

interface ObservePriceHistoryRangeUseCase {

    operator fun invoke(): Flow<PriceHistoryRange>

}

class DefaultObservePriceHistoryRangeUseCase @Inject constructor(
    private val repository: PriceHistoryRangeRepository,
) : ObservePriceHistoryRangeUseCase {

    override fun invoke(): Flow<PriceHistoryRange> = repository.rangeFlow

}
