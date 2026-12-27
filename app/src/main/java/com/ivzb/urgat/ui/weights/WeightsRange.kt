package com.ivzb.urgat.ui.weights

import com.ivzb.urgat.R
import com.ivzb.urgat.data.weight.Weight
import java.time.Instant
import java.time.ZoneId

/** How far back the weights chart goes, [months] before now - or all the way back without any. */
enum class WeightsRange(val labelResId: Int, private val months: Long?) {
    MONTH(R.string.price_history_range_month, months = 1),
    THREE_MONTHS(R.string.range_three_months, months = 3),
    SIX_MONTHS(R.string.range_six_months, months = 6),
    YEAR(R.string.price_history_range_year, months = 12),
    ALL_TIME(R.string.price_history_range_all_time, months = null);

    /** The [weights] taken within this range of [now]. */
    fun filter(weights: List<Weight>, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<Weight> {
        val months = months ?: return weights
        val start = Instant.ofEpochMilli(now).atZone(zone).minusMonths(months).toInstant().toEpochMilli()

        return weights.filter { it.date >= start }
    }
}
