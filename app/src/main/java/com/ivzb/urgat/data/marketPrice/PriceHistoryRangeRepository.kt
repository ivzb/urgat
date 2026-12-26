package com.ivzb.urgat.data.marketPrice

import kotlinx.coroutines.flow.Flow

interface PriceHistoryRangeRepository {

    val rangeFlow: Flow<PriceHistoryRange>

    suspend fun updateRange(range: PriceHistoryRange)

    companion object {

        val DEFAULT_RANGE = PriceHistoryRange.DAY

    }

}
