package com.ivzb.urgat.data.marketPrice

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PriceHistoryTest {

    private val weekHistory = PriceHistory(
        range = PriceHistoryRange.WEEK,
        prices = listOf(100.0, 105.0, 110.0),
        baseline = 90.0,
    )

    @Test
    fun changeOver_day_measuresAgainstPreviousClose() {
        val change = weekHistory.changeOver(PriceHistoryRange.DAY, BigDecimal("112"), BigDecimal("108"))

        assertEquals(PriceChange(amount = BigDecimal("4"), baseline = BigDecimal("108")), change)
    }

    @Test
    fun changeOver_day_withoutPreviousClose() {
        assertNull(weekHistory.changeOver(PriceHistoryRange.DAY, BigDecimal("112"), null))
    }

    @Test
    fun changeOver_range_measuresPriceAgainstHistoryBaseline() {
        val change = weekHistory.changeOver(PriceHistoryRange.WEEK, BigDecimal("112"), BigDecimal("108"))

        assertEquals(0, BigDecimal("22").compareTo(change!!.amount))
        assertEquals(0, BigDecimal("90").compareTo(change.baseline))
    }

    @Test
    fun changeOver_range_withoutPrice_fallsBackToLastHistoryPrice() {
        val change = weekHistory.changeOver(PriceHistoryRange.WEEK, null, null)

        assertEquals(0, BigDecimal("20").compareTo(change!!.amount))
    }

    @Test
    fun changeOver_range_whileHistoryOfAnotherRangeIsShown() {
        assertNull(weekHistory.changeOver(PriceHistoryRange.MONTH, BigDecimal("112"), BigDecimal("108")))
    }

    @Test
    fun changeOver_range_withoutHistory() {
        assertNull(null.changeOver(PriceHistoryRange.YEAR, BigDecimal("112"), BigDecimal("108")))
    }

}
