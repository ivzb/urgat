package com.ivzb.urgat.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.cos

private val PERCENT = 100.toBigDecimal()

// NumberFormat is expensive to create and not thread safe, so each thread reuses its own,
// recreated only when the default locale changes
private val cachedNumberFormat = ThreadLocal<Pair<Locale, NumberFormat>>()

private fun numberFormat(): NumberFormat {
    val locale = Locale.getDefault()
    val cached = cachedNumberFormat.get()

    if (cached != null && cached.first == locale) {
        return cached.second
    }

    return NumberFormat.getInstance(locale).also { cachedNumberFormat.set(locale to it) }
}

fun BigDecimal.format(digits: Int? = null): String = numberFormat().apply {
    minimumFractionDigits = digits ?: 0
    maximumFractionDigits = digits ?: 2
    isGroupingUsed = true
    roundingMode = RoundingMode.DOWN
}.format(this)

fun BigDecimal?.formatPnL(digits: Int? = null, withPercentageSign: Boolean = true): String = this?.let {
    "${if (this >= BigDecimal.ZERO) "+" else ""}${this.format(digits)}${if (withPercentageSign) "%" else ""}"
}.orEmpty()

fun BigDecimal.formatPrice(currency: String, digits: Int? = null): String =
    "${format(digits)} ${currency.formatCurrency()}"

/**
 * Change of a quote since its [previousClose], e.g. `+3.45 (+2.88%)`.
 *
 * The percentage is left out when there is no previous close to compare against (or it is zero),
 * [UNKNOWN] is returned when there is no change at all.
 */
fun formatPriceChange(priceChange: BigDecimal?, previousClose: BigDecimal?, digits: Int? = null): String {
    if (priceChange == null) {
        return UNKNOWN
    }

    val change = priceChange.formatPnL(digits = digits, withPercentageSign = false)
    val percentage = previousClose?.let { calculatePnL(it, it + priceChange) } ?: return change

    return "$change (${percentage.formatPnL()})"
}

// signum, not ==, as BigDecimal equality is scale sensitive (0.00 != 0)
fun BigDecimal.isZero(): Boolean = signum() == 0

fun calculatePnL(costPrice: BigDecimal, marketPrice: BigDecimal?): BigDecimal? {
    if (costPrice.isZero() || marketPrice == null) {
        return null
    }

    if (marketPrice == costPrice) {
        return BigDecimal.ZERO
    }

    return (marketPrice - costPrice) * PERCENT / costPrice
}

fun calculateFuelConsumption(fuelAmount: BigDecimal, distance: Int?): BigDecimal? {
    if (distance == null || distance <= 0) {
        return null
    }

    return fuelAmount * 100.toBigDecimal() / distance.toBigDecimal()
}

fun BigDecimal.round(): BigDecimal = this.setScale(2, RoundingMode.HALF_UP)

fun BigDecimal.toPercentage(): BigDecimal = this / PERCENT

operator fun BigDecimal.div(other: BigDecimal): BigDecimal = this.divide(
    other,
    maxOf(this.scale(), other.scale(), 2),
    RoundingMode.HALF_UP
)
