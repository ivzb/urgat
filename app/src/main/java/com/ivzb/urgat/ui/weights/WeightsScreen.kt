package com.ivzb.urgat.ui.weights

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivzb.urgat.R
import com.ivzb.urgat.data.weight.Weight
import com.ivzb.urgat.ui.components.ChartNoData
import com.ivzb.urgat.ui.components.DarkModePreview
import com.ivzb.urgat.ui.components.ListItem
import com.ivzb.urgat.ui.components.PriceChart
import com.ivzb.urgat.ui.components.RangeSelector
import com.ivzb.urgat.ui.components.changeArrow
import com.ivzb.urgat.ui.theme.UrgatTheme
import com.ivzb.urgat.util.abbreviation
import com.ivzb.urgat.util.financeColor
import com.ivzb.urgat.util.format
import com.ivzb.urgat.util.formatPriceChange
import com.ivzb.urgat.util.toLocalDate
import java.math.BigDecimal

private const val YEAR_MILLIS = 365 * DateUtils.DAY_IN_MILLIS

/**
 * The latest of the [items] in large type with how much it changed over the selected range below,
 * the chart of the weights within that range underneath and the ranges to pick from under it -
 * green while losing weight, red while gaining it.
 */
@Composable
fun WeightsChart(
    items: List<Weight>,
    modifier: Modifier = Modifier,
) {
    var range by rememberSaveable { mutableStateOf(WeightsRange.ALL_TIME) }
    val sorted = remember(items) { items.sortedBy { it.date } }
    val latest = sorted.lastOrNull() ?: return
    val weights = remember(sorted, range) { range.filter(sorted, now = System.currentTimeMillis()) }
    val first = weights.firstOrNull()
    val change = first?.let { latest.value - it.value }.takeIf { weights.size > 1 }
    // losing weight is the good direction, unlike a price
    val color = financeColor(change?.negate())

    Column(modifier = modifier) {
        WeightsHeader(latest = latest, change = change, baseline = first?.value, color = color)

        WeightsLineChart(
            weights = weights,
            lineColor = color.takeUnless { it == Color.Unspecified } ?: MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = dimensionResource(R.dimen.vertical_margin)),
        )

        RangeSelector(
            ranges = WeightsRange.entries,
            selected = range,
            labelResId = { it.labelResId },
            onSelect = { range = it },
            modifier = Modifier.padding(vertical = dimensionResource(R.dimen.content_padding_vertical)),
        )
    }
}

@Composable
private fun WeightsHeader(
    latest: Weight,
    change: BigDecimal?,
    baseline: BigDecimal?,
    color: Color,
) {
    SelectionContainer {
        Column {
            Text(
                text = latest.value.format(),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
            )

            if (change != null) {
                Text(
                    text = change.changeArrow() + formatPriceChange(change, baseline),
                    color = color,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun WeightsLineChart(
    weights: List<Weight>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    if (weights.size < 2) {
        ChartNoData(modifier = modifier)
        return
    }

    val context = LocalContext.current
    val times = remember(weights) { weights.map { it.date } }
    val values = remember(weights) { weights.map { it.value.toDouble() } }
    val axisDateFlags = if (times.last() - times.first() < YEAR_MILLIS) {
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_YEAR or DateUtils.FORMAT_ABBREV_ALL
    } else {
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or
            DateUtils.FORMAT_NO_MONTH_DAY or DateUtils.FORMAT_ABBREV_ALL
    }

    PriceChart(
        prices = values,
        times = times,
        lineColor = lineColor,
        formatPrice = { value -> value.toBigDecimal().format() },
        formatTime = { time ->
            DateUtils.formatDateTime(
                context,
                time,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_ALL,
            )
        },
        formatAxisTime = { time -> DateUtils.formatDateTime(context, time, axisDateFlags) },
        modifier = modifier,
    )
}

@Composable
fun WeightItem(
    weight: Weight,
    onWeightClick: (Weight) -> Unit,
) {
    val date = remember { weight.date.toLocalDate() }

    ListItem(
        textLeft = date.dayOfMonth.toString(),
        subTextLeft = date.month.abbreviation(),

        textRight = weight.value.format(),

        onClick = { onWeightClick(weight) }
    )
}

@Preview
@DarkModePreview
@Composable
private fun WeightsChartPreview() {
    val values = listOf("84.2", "83.9", "84.4", "83.1", "82.6", "82.8", "81.9", "81.2", "80.7", "80.9", "79.8")

    UrgatTheme {
        Surface {
            WeightsChart(
                items = values.mapIndexed { index, value ->
                    Weight(
                        id = index.toString(),
                        value = value.toBigDecimal(),
                        date = 1_764_547_200_000 + index * 7 * DateUtils.DAY_IN_MILLIS,
                        isDeleted = false,
                        createdAt = 0,
                    )
                },
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
