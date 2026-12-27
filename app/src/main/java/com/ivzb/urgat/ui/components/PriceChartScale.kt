package com.ivzb.urgat.ui.components

import java.math.BigDecimal
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val NICE_STEPS = listOf("1", "2", "2.5", "5", "10").map(::BigDecimal)

/**
 * Maps prices between [min] and [max] onto a chart [height] tall, highest at the top, with
 * [inset] kept free at both ends so markers drawn on the line are not clipped.
 */
internal class PriceChartScale(
    val min: Double,
    val max: Double,
    private val height: Float,
    private val inset: Float,
) {

    // a perfectly flat line has no range to scale by, so it goes through the middle instead
    fun y(price: Double): Float =
        if (max == min) {
            height / 2
        } else {
            inset + ((max - price) / (max - min) * (height - 2 * inset)).toFloat()
        }

    companion object {

        fun of(prices: List<Double>, height: Float, inset: Float): PriceChartScale =
            PriceChartScale(min = prices.min(), max = prices.max(), height = height, inset = inset)
    }
}

/**
 * Round prices between [min] and [max] to label a price axis with, e.g. 75, 100, 125 and 150 -
 * about [count] of them, a step of 1, 2, 2.5 or 5 times a power of ten apart.
 */
internal fun priceTicks(min: Double, max: Double, count: Int = 4): List<Double> {
    if (max <= min) return listOf(min)

    val rawStep = (max - min) / count
    val magnitude = BigDecimal.ONE.scaleByPowerOfTen(floor(log10(rawStep)).toInt())
    val step = NICE_STEPS.map { it * magnitude }.first { it.toDouble() >= rawStep }

    // decimal multiples of the step, so 0.1 steps read 0.3 and not 0.30000000000000004
    val first = ceil(min / step.toDouble()).roundToLong()
    val last = floor(max / step.toDouble()).roundToLong()

    return (first..last).map { (step * BigDecimal.valueOf(it)).toDouble() }
}

/**
 * Indices of [count] points spread evenly across [size] points, each in the middle of its own
 * equal slice - where the labels of a time axis go.
 */
internal fun timeAxisIndices(size: Int, count: Int = 4): List<Int> {
    if (size < 2) return emptyList()

    val lastIndex = size - 1

    return List(count) { slice -> ((2 * slice + 1).toDouble() / (2 * count) * lastIndex).roundToInt() }.distinct()
}
