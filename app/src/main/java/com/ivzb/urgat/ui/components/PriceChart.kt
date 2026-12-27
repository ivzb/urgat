package com.ivzb.urgat.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal val PriceChartHeight = 200.dp
private val AxisGap = 8.dp

/**
 * Price chart of [prices] taken at [times]: a filled line over a dotted grid, a price axis of round
 * prices on the right with the last price highlighted on it and a few dates along the bottom.
 *
 * Tapping or dragging across the chart picks a point, labelled with its price and time.
 * Takes no space at all when there are fewer than two prices to draw.
 */
@Composable
internal fun PriceChart(
    prices: List<Double>,
    times: List<Long>,
    lineColor: Color,
    formatPrice: (Double) -> String,
    formatTime: (Long) -> String,
    formatAxisTime: (Long) -> String,
    modifier: Modifier = Modifier,
) {
    if (prices.size < 2) return

    Row(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            PriceLine(
                prices = prices,
                times = times,
                lineColor = lineColor,
                formatPrice = formatPrice,
                formatTime = formatTime,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PriceChartHeight),
            )

            if (times.size == prices.size) {
                TimeAxis(
                    times = times,
                    formatTime = formatAxisTime,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }
        }

        PriceAxis(
            prices = prices,
            lineColor = lineColor,
            formatPrice = formatPrice,
            modifier = Modifier
                .padding(start = AxisGap)
                .height(PriceChartHeight),
        )
    }
}

@Composable
private fun PriceLine(
    prices: List<Double>,
    times: List<Long>,
    lineColor: Color,
    formatPrice: (Double) -> String,
    formatTime: (Long) -> String,
    modifier: Modifier = Modifier,
) {
    var selectedIndex by remember(prices) { mutableStateOf<Int?>(null) }

    val colors = PriceChartColors(
        line = lineColor,
        grid = MaterialTheme.colorScheme.outlineVariant,
        selection = MaterialTheme.colorScheme.outline,
        surface = MaterialTheme.colorScheme.surface,
    )

    Box(
        modifier = modifier.selectPoints(prices, selectedIndex) { selectedIndex = it },
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawPriceChart(
                prices = prices,
                selectedIndex = selectedIndex,
                colors = colors,
            )
        }

        val index = selectedIndex ?: return@Box

        SelectionLabel(
            text = listOfNotNull(
                formatPrice(prices[index]),
                times.getOrNull(index)?.let(formatTime),
            ).joinToString(separator = " · "),
            fraction = index.toFloat() / prices.lastIndex,
        )
    }
}

private fun Modifier.selectPoints(
    prices: List<Double>,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit,
): Modifier = this
    .pointerInput(prices, selectedIndex) {
        detectTapGestures { offset ->
            val index = indexAt(offset.x, lineWidth(size.width.toFloat()), prices.lastIndex)
            onSelect(index.takeUnless { it == selectedIndex })
        }
    }
    .pointerInput(prices) {
        detectHorizontalDragGestures(
            onDragStart = { offset -> onSelect(indexAt(offset.x, lineWidth(size.width.toFloat()), prices.lastIndex)) },
        ) { change, _ ->
            onSelect(indexAt(change.position.x, lineWidth(size.width.toFloat()), prices.lastIndex))
        }
    }

@Composable
private fun SelectionLabel(text: String, fraction: Float) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        modifier = Modifier
            .alignedAt(fraction = fraction)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/**
 * The lowest and highest price along the chart's height, with the last price as a pill in the
 * [lineColor] where the line ends and round prices in between - any label which would run into
 * the pill, or a round price into the lowest or highest one, is left out.
 */
@Composable
private fun PriceAxis(
    prices: List<Double>,
    lineColor: Color,
    formatPrice: (Double) -> String,
    modifier: Modifier = Modifier,
) {
    val min = prices.min()
    val max = prices.max()
    val ticks = remember(min, max) { priceTicks(min, max) }
    // in the order they claim their place on the axis, the pill being drawn over the rest
    val labels = listOf(min, max) + ticks
    val style = MaterialTheme.typography.labelSmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant

    Layout(
        content = {
            labels.forEach { price ->
                Text(text = formatPrice(price), style = style, color = color, maxLines = 1)
            }

            Text(
                text = formatPrice(prices.last()),
                style = style,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier
                    .background(lineColor, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val width = placeables.maxOf { it.width }
        val height = constraints.maxHeight
        val scale = PriceChartScale(min = min, max = max, height = height.toFloat(), inset = MarkerInset.toPx())

        fun top(price: Double, labelHeight: Int): Int =
            (scale.y(price) - labelHeight / 2f).roundToInt().coerceIn(0, (height - labelHeight).coerceAtLeast(0))

        layout(width, height) {
            val pill = placeables.last()
            val pillTop = top(prices.last(), pill.height)
            val taken = mutableListOf(pillTop until pillTop + pill.height)

            labels.forEachIndexed { index, price ->
                val label = placeables[index]
                val labelTop = top(price, label.height)
                val span = labelTop until labelTop + label.height

                if (taken.none { it.first <= span.last && span.first <= it.last }) {
                    label.placeRelative(x = 0, y = labelTop)
                    taken += span
                }
            }

            pill.placeRelative(x = 0, y = pillTop)
        }
    }
}

/** A few of the [times] spread along the bottom of the chart, each under the point it belongs to. */
@Composable
private fun TimeAxis(
    times: List<Long>,
    formatTime: (Long) -> String,
    modifier: Modifier = Modifier,
) {
    val indices = remember(times) { timeAxisIndices(times.size) }

    Layout(
        content = {
            indices.forEach { index ->
                Text(
                    text = formatTime(times[index]),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val width = constraints.maxWidth
        val lineWidth = lineWidth(width.toFloat())

        layout(width, placeables.maxOfOrNull { it.height } ?: 0) {
            var end = Int.MIN_VALUE

            placeables.forEachIndexed { position, label ->
                val center = indices[position] * lineWidth / times.lastIndex
                val x = (center - label.width / 2f).roundToInt().coerceIn(0, (width - label.width).coerceAtLeast(0))

                // labels squeezed too close together would run into each other
                if (x >= end) {
                    label.placeRelative(x = x, y = 0)
                    end = x + label.width + AxisGap.roundToPx()
                }
            }
        }
    }
}

private fun indexAt(x: Float, width: Float, lastIndex: Int): Int =
    (x / width * lastIndex).roundToInt().coerceIn(0, lastIndex)

private fun Modifier.alignedAt(fraction: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val width = constraints.maxWidth

    layout(width, placeable.height) {
        val x = (fraction * lineWidth(width.toFloat()) - placeable.width / 2f).roundToInt()
            .coerceIn(0, (width - placeable.width).coerceAtLeast(0))

        placeable.place(x, 0)
    }
}
