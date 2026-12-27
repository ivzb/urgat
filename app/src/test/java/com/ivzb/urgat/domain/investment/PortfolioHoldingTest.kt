package com.ivzb.urgat.domain.investment

import com.ivzb.urgat.data.marketPrice.PriceHistory
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PortfolioHoldingTest {

    @Test
    fun `holdings are valued at their latest price at every time any of them trades`() {
        val history = portfolioHistory(
            range = PriceHistoryRange.WEEK,
            holdings = listOf(
                holding(value = "100", prices = listOf(1.0, 2.0), times = listOf(1L, 3L)),
                // starts trading later, so it is at its first price before then
                holding(value = "50", prices = listOf(5.0, 10.0), times = listOf(2L, 3L)),
                // can't be placed in time, so it is worth the same throughout
                holding(value = "1000", prices = listOf(1.0, 2.0), times = emptyList()),
                PortfolioHolding(value = BigDecimal("10"), history = null),
            ),
            baseline = 70.0,
        )

        assertEquals(listOf(1L, 2L, 3L), history?.times)
        assertEquals(listOf(1085.0, 1085.0, 1160.0), history?.prices)
        assertEquals(70.0, history?.baseline)
    }

    @Test
    fun `there is no history without at least two times to draw`() {
        val history = portfolioHistory(
            range = PriceHistoryRange.WEEK,
            holdings = listOf(holding(value = "100", prices = listOf(1.0), times = listOf(1L))),
            baseline = null,
        )

        assertNull(history)
    }

    private fun holding(value: String, prices: List<Double>, times: List<Long>) = PortfolioHolding(
        value = BigDecimal(value),
        history = PriceHistory(range = PriceHistoryRange.WEEK, prices = prices, baseline = null, times = times),
    )

}
