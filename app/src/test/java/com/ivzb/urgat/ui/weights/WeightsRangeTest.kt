package com.ivzb.urgat.ui.weights

import com.ivzb.urgat.data.weight.Weight
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class WeightsRangeTest {

    private val now = millisOf(LocalDate.of(2026, 3, 31))

    private val weights = listOf(
        weight(LocalDate.of(2025, 3, 30)),
        weight(LocalDate.of(2025, 3, 31)),
        weight(LocalDate.of(2026, 2, 27)),
        weight(LocalDate.of(2026, 2, 28)),
        weight(LocalDate.of(2026, 3, 31)),
    )

    @Test
    fun month_keepsWeightsSinceTheSameDayLastMonth() {
        // there is no 31 February, so a month back from 31 March is the last day of February
        assertEquals(weights.takeLast(2), WeightsRange.MONTH.filter(weights, now, ZoneOffset.UTC))
    }

    @Test
    fun year_includesTheSameDayLastYear() {
        assertEquals(weights.drop(1), WeightsRange.YEAR.filter(weights, now, ZoneOffset.UTC))
    }

    @Test
    fun allTime_keepsEveryWeight() {
        assertEquals(weights, WeightsRange.ALL_TIME.filter(weights, now, ZoneOffset.UTC))
    }

    private fun weight(date: LocalDate) = Weight(
        id = date.toString(),
        value = "80".toBigDecimal(),
        date = millisOf(date),
        isDeleted = false,
        createdAt = 0,
    )

    private fun millisOf(date: LocalDate): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}
