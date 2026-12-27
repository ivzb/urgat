package com.ivzb.urgat.ui.components

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivzb.urgat.R
import com.ivzb.urgat.data.marketPrice.PriceHistory
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import com.ivzb.urgat.data.marketPrice.changeOver
import com.ivzb.urgat.ui.theme.UrgatTheme
import com.ivzb.urgat.util.annotateFinance
import com.ivzb.urgat.util.financeColor
import com.ivzb.urgat.util.formatPriceChange
import java.math.BigDecimal

/**
 * Whether an add / edit screen shows its item read only, as a preview, instead of the editable form.
 */
data class PreviewMode(
    val isEnabled: Boolean = false,
) {

    fun toggle(): PreviewMode = copy(isEnabled = !isEnabled)

    companion object {
        val Enabled = PreviewMode(isEnabled = true)
    }
}

/**
 * Top app bar action switching between the read only preview and the editable form.
 * Shows the action it leads to - "Edit" while previewing and "Preview" while editing.
 */
@Composable
fun PreviewModeToggleButton(
    previewMode: PreviewMode,
    onClick: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    IconButton(
        onClick = {
            focusManager.clearFocus()
            keyboardController?.hide()
            onClick()
        }
    ) {
        if (previewMode.isEnabled) {
            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
        } else {
            Icon(Icons.Default.Visibility, contentDescription = stringResource(R.string.preview))
        }
    }
}

/**
 * Read only, selectable rendering of a long free text, such as a todo or a note.
 */
@Composable
fun PreviewText(
    text: String,
    modifier: Modifier = Modifier,
) {
    SelectionContainer(modifier = modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/**
 * Read only, selectable label - value pair of a single field.
 */
@Composable
fun PreviewField(
    @StringRes label: Int,
    value: String,
    modifier: Modifier = Modifier,
) {
    PreviewField(
        label = label,
        value = AnnotatedString(value),
        modifier = modifier,
    )
}

/**
 * Read only, selectable label - value pair of a single field with a styled value, e.g. a colored price change.
 */
@Composable
fun PreviewField(
    @StringRes label: Int,
    value: AnnotatedString,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = dimensionResource(R.dimen.content_padding_vertical)),
    ) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SelectionContainer {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

/**
 * Full width slot for a [chart] of [prices], e.g. the list rows' sparkline enlarged, with a price axis next to
 * it showing the top and bottom of the chart's range and where the [baseline] is.
 *
 * Takes no space at all when there are fewer than two prices to draw.
 */
@Composable
fun PreviewChart(
    prices: List<Double>,
    baseline: Double?,
    formatPrice: (Double) -> String,
    modifier: Modifier = Modifier,
    startLabel: String? = null,
    chart: @Composable (Modifier) -> Unit,
) {
    if (prices.size < 2) return

    // the same range the sparkline scales to, so the axis lines up with the line
    val values = if (baseline != null) prices + baseline else prices

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = dimensionResource(R.dimen.vertical_margin)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(dimensionResource(R.dimen.price_chart_height)),
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.content_padding_vertical)),
        ) {
            chart(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            PriceAxis(
                max = values.max(),
                min = values.min(),
                baseline = baseline,
                formatPrice = formatPrice,
                modifier = Modifier.fillMaxHeight(),
            )
        }

        startLabel?.let { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/**
 * The [range] selector above the chart of the [priceHistory].
 *
 * While [isLoading] the chart of the range previously shown stays, dimmed, under a progress
 * indicator - which takes the chart's place when there is none to show yet.
 */
@Composable
fun PreviewPriceHistory(
    range: PriceHistoryRange,
    priceHistory: PriceHistory?,
    isLoading: Boolean,
    formatPrice: (Double) -> String,
    onRangeChange: (PriceHistoryRange) -> Unit,
) {
    PriceHistoryRangeSelector(
        selected = range,
        onSelect = onRangeChange,
        modifier = Modifier.padding(top = dimensionResource(R.dimen.vertical_margin)),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isLoading) {
                    Modifier.heightIn(
                        min = dimensionResource(R.dimen.price_chart_height) + dimensionResource(R.dimen.vertical_margin) * 2,
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        priceHistory?.let { history ->
            PriceHistoryChart(
                history = history,
                formatPrice = formatPrice,
                modifier = Modifier.alpha(if (isLoading) LOADING_CHART_ALPHA else 1f),
            )
        }

        if (isLoading) {
            CircularProgressIndicator()
        }
    }
}

private const val LOADING_CHART_ALPHA = 0.38f

@Composable
private fun PriceHistoryChart(
    history: PriceHistory,
    formatPrice: (Double) -> String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val formatTime = { time: Long -> DateUtils.formatDateTime(context, time, history.range.dateFlags) }

    PreviewChart(
        prices = history.prices,
        baseline = history.baseline,
        formatPrice = formatPrice,
        modifier = modifier,
        startLabel = history.times.firstOrNull()?.let(formatTime),
    ) { chartModifier ->
        PriceHistorySparkline(
            prices = history.prices,
            times = history.times,
            baseline = history.baseline,
            lineColor = financeColor(history.change?.toBigDecimal())
                .takeUnless { it == Color.Unspecified }
                ?: MaterialTheme.colorScheme.onSurfaceVariant,
            formatPrice = formatPrice,
            formatTime = formatTime,
            modifier = chartModifier,
        )
    }
}

@Composable
private fun PriceHistoryRangeSelector(
    selected: PriceHistoryRange,
    onSelect: (PriceHistoryRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ranges = PriceHistoryRange.entries

    SingleChoiceSegmentedButtonRow(
        modifier = modifier.fillMaxWidth(),
    ) {
        ranges.forEachIndexed { index, range ->
            SegmentedButton(
                selected = range == selected,
                onClick = { onSelect(range) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = ranges.size),
                icon = {},
                border = SegmentedButtonDefaults.borderStroke(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                ),
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) {
                Text(
                    text = stringResource(range.labelResId),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * The quote's change over the selected [range], labelled after it - e.g. "Today's change".
 *
 * Without a previous close there is no day change to show at all, while the change of any other
 * range reads as unknown until its [priceHistory] is loaded.
 */
@Composable
fun PreviewPriceChange(
    range: PriceHistoryRange,
    priceHistory: PriceHistory?,
    price: BigDecimal?,
    previousClose: BigDecimal?,
    digits: Int?,
) {
    val change = priceHistory.changeOver(range, price, previousClose)

    if (change == null && range == PriceHistoryRange.DAY) return

    PreviewField(
        label = range.priceChangeLabelResId,
        value = annotateFinance(
            text = formatPriceChange(change?.amount, change?.baseline, digits = digits),
            amount = change?.amount,
        ),
    )
}

private val PriceHistoryRange.priceChangeLabelResId: Int
    get() = when (this) {
        PriceHistoryRange.DAY -> R.string.price_change_today
        PriceHistoryRange.WEEK -> R.string.price_change_week
        PriceHistoryRange.MONTH -> R.string.price_change_month
        PriceHistoryRange.YEAR -> R.string.price_change_year
        PriceHistoryRange.YEAR_TO_DATE -> R.string.price_change_year_to_date
        PriceHistoryRange.ALL_TIME -> R.string.price_change_all_time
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

private val PriceHistoryRange.dateFlags: Int
    get() = when (this) {
        PriceHistoryRange.DAY -> DateUtils.FORMAT_SHOW_TIME

        PriceHistoryRange.WEEK,
        PriceHistoryRange.MONTH ->
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or
                DateUtils.FORMAT_ABBREV_ALL or DateUtils.FORMAT_NO_YEAR

        PriceHistoryRange.YEAR,
        PriceHistoryRange.YEAR_TO_DATE ->
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_ALL

        PriceHistoryRange.ALL_TIME ->
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or
                DateUtils.FORMAT_NO_MONTH_DAY or DateUtils.FORMAT_ABBREV_ALL
    }

@Composable
private fun PriceAxis(
    max: Double,
    min: Double,
    baseline: Double?,
    formatPrice: (Double) -> String,
    modifier: Modifier = Modifier,
) {
    val style = MaterialTheme.typography.labelSmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant

    Layout(
        content = {
            Text(text = formatPrice(max), style = style, color = color, maxLines = 1)
            Text(text = formatPrice(min), style = style, color = color, maxLines = 1)

            if (baseline != null) {
                Text(text = formatPrice(baseline), style = style, color = MaterialTheme.colorScheme.outline, maxLines = 1)
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val width = placeables.maxOf { it.width }
        val height = constraints.maxHeight

        layout(width, height) {
            val top = placeables[0]
            val bottom = placeables[1]

            top.placeRelative(x = width - top.width, y = 0)

            // a flat day has a single price, there is no range to show
            if (max == min) return@layout

            bottom.placeRelative(x = width - bottom.width, y = height - bottom.height)

            val label = placeables.getOrNull(2)

            if (baseline == null || label == null) return@layout

            val y = ((max - baseline) / (max - min) * height).toInt() - label.height / 2

            // the baseline at either end of the range is already labelled there
            if (y >= top.height && y + label.height <= height - bottom.height) {
                label.placeRelative(x = width - label.width, y = y)
            }
        }
    }
}

@Preview
@DarkModePreview
@Composable
private fun PreviewModeToggleButtonPreview() {
    UrgatTheme {
        Surface {
            PreviewModeToggleButton(previewMode = PreviewMode.Enabled, onClick = {})
        }
    }
}

@Preview
@DarkModePreview
@Composable
private fun EditModeToggleButtonPreview() {
    UrgatTheme {
        Surface {
            PreviewModeToggleButton(previewMode = PreviewMode(), onClick = {})
        }
    }
}

@Preview
@DarkModePreview
@Composable
private fun PreviewFieldPreview() {
    UrgatTheme {
        Surface {
            PreviewField(label = R.string.category_hint, value = "Groceries")
        }
    }
}

@Preview
@DarkModePreview
@Composable
private fun PreviewChartPreview() {
    val prices = listOf(228.6, 229.4, 228.9, 230.2, 231.0, 230.4, 231.8, 231.45)
    val baseline = 229.1

    UrgatTheme {
        Surface {
            PreviewChart(prices = prices, baseline = baseline, formatPrice = { "%.2f".format(it) }) { modifier ->
                Sparkline(prices = prices, baseline = baseline, lineColor = Color(0xFF4CAF50), modifier = modifier)
            }
        }
    }
}
