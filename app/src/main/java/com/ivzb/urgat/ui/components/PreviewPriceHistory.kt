package com.ivzb.urgat.ui.components

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivzb.urgat.R
import com.ivzb.urgat.data.marketPrice.PriceChange
import com.ivzb.urgat.data.marketPrice.PriceHistory
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import com.ivzb.urgat.data.marketPrice.changeOver
import com.ivzb.urgat.ui.theme.UrgatTheme
import com.ivzb.urgat.util.financeColor
import com.ivzb.urgat.util.format
import com.ivzb.urgat.util.formatPriceChange
import java.math.BigDecimal

private const val LOADING_CHART_ALPHA = 0.38f

/**
 * A quote's [marketPrice] in large type with its change over the selected [range] below, the
 * chart of its [priceHistory] and the ranges to pick from underneath.
 *
 * The change is that of the current [price] since the [previousClose] for the day, or since the
 * start of the [priceHistory] for any other range. Without a previous close there is no day change
 * to show at all, while the change of any other range reads as unknown until its history is loaded.
 *
 * While [isLoading] the chart of the range previously shown stays, dimmed, under a progress
 * indicator - which takes the chart's place when there is none to show yet. Once loaded, a range
 * without enough prices to draw reads as having no data.
 */
@Composable
fun PreviewPriceHistory(
    range: PriceHistoryRange,
    priceHistory: PriceHistory?,
    isLoading: Boolean,
    marketPrice: String,
    price: BigDecimal?,
    previousClose: BigDecimal?,
    digits: Int?,
    onRangeChange: (PriceHistoryRange) -> Unit,
) {
    val formatPrice = { value: Double -> value.toBigDecimal().format(digits = digits) }

    PriceHeader(
        marketPrice = marketPrice,
        change = priceHistory.changeOver(range, price, previousClose),
        range = range,
        digits = digits,
        modifier = Modifier.padding(top = dimensionResource(R.dimen.vertical_margin)),
    )

    val history = priceHistory?.takeIf { it.prices.size > 1 }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = dimensionResource(R.dimen.vertical_margin))
            .heightIn(min = PriceChartHeight),
        contentAlignment = Alignment.Center,
    ) {
        when {
            history != null -> PriceHistoryChart(
                history = history,
                formatPrice = formatPrice,
                modifier = Modifier.alpha(if (isLoading) LOADING_CHART_ALPHA else 1f),
            )

            !isLoading -> ChartNoData()
        }

        if (isLoading) {
            CircularProgressIndicator()
        }
    }

    PriceHistoryRangeSelector(
        selected = range,
        onSelect = onRangeChange,
        modifier = Modifier.padding(
            top = dimensionResource(R.dimen.content_padding_vertical),
            bottom = dimensionResource(R.dimen.content_padding_vertical),
        ),
    )
}

@Composable
private fun PriceHeader(
    marketPrice: String,
    change: PriceChange?,
    range: PriceHistoryRange,
    digits: Int?,
    modifier: Modifier = Modifier,
) {
    SelectionContainer(modifier = modifier.fillMaxWidth()) {
        Column {
            Text(
                text = marketPrice,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
            )

            if (change == null && range == PriceHistoryRange.DAY) return@Column

            Text(
                text = change?.amount.changeArrow() + formatPriceChange(change?.amount, change?.baseline, digits = digits),
                color = financeColor(change?.amount),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

/** An arrow pointing the way the [BigDecimal] changed, if it did at all. */
internal fun BigDecimal?.changeArrow(): String =
    when (this?.signum()) {
        1 -> "▲ "
        -1 -> "▼ "
        else -> ""
    }

@Composable
private fun PriceHistoryChart(
    history: PriceHistory,
    formatPrice: (Double) -> String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    PriceChart(
        prices = history.prices,
        times = history.times,
        lineColor = financeColor(history.change?.toBigDecimal())
            .takeUnless { it == Color.Unspecified }
            ?: MaterialTheme.colorScheme.onSurfaceVariant,
        formatPrice = formatPrice,
        formatTime = { time -> DateUtils.formatDateTime(context, time, history.range.dateFlags) },
        formatAxisTime = { time -> DateUtils.formatDateTime(context, time, history.range.axisDateFlags) },
        modifier = modifier,
    )
}

/** Stands in for a chart with nothing to draw, taking up as much room as the chart would. */
@Composable
internal fun ChartNoData(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(PriceChartHeight),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.no_data),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun PriceHistoryRangeSelector(
    selected: PriceHistoryRange,
    onSelect: (PriceHistoryRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    RangeSelector(
        ranges = PriceHistoryRange.entries,
        selected = selected,
        labelResId = { it.labelResId },
        onSelect = onSelect,
        modifier = modifier,
    )
}

private val PriceHistoryRange.labelResId: Int
    get() = when (this) {
        PriceHistoryRange.DAY -> R.string.price_history_range_day
        PriceHistoryRange.WEEK -> R.string.price_history_range_week
        PriceHistoryRange.MONTH -> R.string.price_history_range_month
        PriceHistoryRange.YEAR -> R.string.price_history_range_year
        PriceHistoryRange.YEAR_TO_DATE -> R.string.price_history_range_year_to_date
        PriceHistoryRange.ALL_TIME -> R.string.price_history_range_all_time
    }

/** How the time of a picked point reads, e.g. "3 Dec, 14:30". */
private val PriceHistoryRange.dateFlags: Int
    get() = when (this) {
        PriceHistoryRange.DAY -> DateUtils.FORMAT_SHOW_TIME

        PriceHistoryRange.WEEK,
        PriceHistoryRange.MONTH ->
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or
                DateUtils.FORMAT_ABBREV_ALL or DateUtils.FORMAT_NO_YEAR

        PriceHistoryRange.YEAR,
        PriceHistoryRange.YEAR_TO_DATE,
        PriceHistoryRange.ALL_TIME ->
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_ALL
    }

/** How the times along the bottom of the chart read - as short as the range allows, e.g. "3 Dec". */
private val PriceHistoryRange.axisDateFlags: Int
    get() = when (this) {
        PriceHistoryRange.DAY -> DateUtils.FORMAT_SHOW_TIME

        PriceHistoryRange.WEEK,
        PriceHistoryRange.MONTH,
        PriceHistoryRange.YEAR,
        PriceHistoryRange.YEAR_TO_DATE ->
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_YEAR or DateUtils.FORMAT_ABBREV_ALL

        PriceHistoryRange.ALL_TIME ->
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or
                DateUtils.FORMAT_NO_MONTH_DAY or DateUtils.FORMAT_ABBREV_ALL
    }

@Preview
@DarkModePreview
@Composable
private fun PreviewPriceHistoryPreview() {
    val prices = listOf(84.2, 92.0, 95.5, 101.2, 108.4, 112.0, 126.3, 118.1, 121.4, 120.2, 141.8, 152.3, 139.4, 150.6, 157.46)

    UrgatTheme {
        Surface {
            Column(modifier = Modifier.padding(16.dp)) {
                PreviewPriceHistory(
                    range = PriceHistoryRange.MONTH,
                    priceHistory = PriceHistory(
                        range = PriceHistoryRange.MONTH,
                        prices = prices,
                        baseline = 84.2,
                        times = List(prices.size) { 1_764_547_200_000 + it * 2 * 24 * 60 * 60 * 1000L },
                    ),
                    isLoading = false,
                    marketPrice = "157.46 $",
                    price = BigDecimal("157.46"),
                    previousClose = BigDecimal("154.10"),
                    digits = 2,
                    onRangeChange = {},
                )
            }
        }
    }
}
