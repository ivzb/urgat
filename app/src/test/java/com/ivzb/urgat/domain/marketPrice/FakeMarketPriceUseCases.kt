package com.ivzb.urgat.domain.marketPrice

import com.ivzb.urgat.data.marketPrice.PriceHistory
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakePriceHistoryRangeUseCases : ObservePriceHistoryRangeUseCase, UpdatePriceHistoryRangeUseCase {

    val range = MutableStateFlow(PriceHistoryRange.DAY)

    override fun invoke(): Flow<PriceHistoryRange> = range

    override suspend fun invoke(range: PriceHistoryRange) {
        this.range.value = range
    }
}

class FakeGetPriceHistoryUseCase : GetPriceHistoryUseCase {

    val calls = mutableListOf<Pair<String, PriceHistoryRange>>()

    var delayMillis = 0L

    var times: List<Long> = emptyList()

    override suspend fun invoke(symbol: String, range: PriceHistoryRange): PriceHistory? {
        calls += symbol to range

        delay(delayMillis)

        return PriceHistory(range = range, prices = listOf(1.0, 2.0), baseline = 1.0, times = times)
    }
}
