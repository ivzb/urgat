package com.ivzb.urgat.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PriceChartScaleTest {

    @Test
    fun priceTicks_roundSteps() {
        assertEquals(listOf(75.0, 100.0, 125.0, 150.0), priceTicks(min = 70.0, max = 157.46))
    }

    @Test
    fun priceTicks_smallRange() {
        assertEquals(listOf(229.0, 230.0, 231.0), priceTicks(min = 228.1, max = 231.8))
    }

    @Test
    fun priceTicks_decimalStepsAreExact() {
        assertEquals(listOf(0.3, 0.4, 0.5, 0.6), priceTicks(min = 0.25, max = 0.62))
    }

    @Test
    fun priceTicks_flat() {
        assertEquals(listOf(10.0), priceTicks(min = 10.0, max = 10.0))
    }

    @Test
    fun scale_highestPriceAtTheTop() {
        val scale = PriceChartScale(min = 100.0, max = 200.0, height = 120f, inset = 10f)

        assertEquals(10f, scale.y(200.0))
        assertEquals(110f, scale.y(100.0))
        assertEquals(60f, scale.y(150.0))
    }

    @Test
    fun scale_flatLineGoesThroughTheMiddle() {
        assertEquals(60f, PriceChartScale(min = 5.0, max = 5.0, height = 120f, inset = 10f).y(5.0))
    }

    @Test
    fun timeAxisIndices_middleOfEachSlice() {
        assertEquals(listOf(4, 11, 19, 26), timeAxisIndices(size = 31))
    }

    @Test
    fun timeAxisIndices_fewPoints() {
        assertEquals(listOf(0, 1), timeAxisIndices(size = 2))
        assertEquals(emptyList<Int>(), timeAxisIndices(size = 1))
    }
}
