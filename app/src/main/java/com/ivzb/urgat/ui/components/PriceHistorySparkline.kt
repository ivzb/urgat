package com.ivzb.urgat.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivzb.urgat.ui.theme.UrgatTheme
import kotlin.math.roundToInt

private val StrokeWidth = 1.5.dp

@Composable
internal fun PriceHistorySparkline(
    prices: List<Double>,
    times: List<Long>,
    baseline: Double?,
    lineColor: Color,
    formatPrice: (Double) -> String,
    formatTime: (Long) -> String,
    modifier: Modifier = Modifier,
) {
    var selectedIndex by remember(prices) { mutableStateOf<Int?>(null) }

    Box(
        modifier = modifier
            .pointerInput(prices) {
                detectTapGestures { offset ->
                    val index = indexAt(offset.x, size.width, prices.lastIndex)
                    selectedIndex = index.takeUnless { it == selectedIndex }
                }
            }
            .pointerInput(prices) {
                detectHorizontalDragGestures(
                    onDragStart = { offset -> selectedIndex = indexAt(offset.x, size.width, prices.lastIndex) },
                ) { change, _ ->
                    selectedIndex = indexAt(change.position.x, size.width, prices.lastIndex)
                }
            },
    ) {
        Sparkline(
            prices = prices,
            baseline = baseline,
            lineColor = lineColor,
            strokeWidth = StrokeWidth,
            modifier = Modifier.matchParentSize(),
        )

        val index = selectedIndex ?: return@Box

        SelectionMarker(
            prices = prices,
            baseline = baseline,
            index = index,
            dotColor = lineColor,
            modifier = Modifier.matchParentSize(),
        )

        Text(
            text = listOfNotNull(
                formatPrice(prices[index]),
                times.getOrNull(index)?.let(formatTime),
            ).joinToString(separator = " · "),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier
                .alignedAt(fraction = index.toFloat() / prices.lastIndex)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun SelectionMarker(
    prices: List<Double>,
    baseline: Double?,
    index: Int,
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.outline

    Canvas(modifier = modifier) {
        val points = sparklinePoints(
            prices = prices,
            baseline = baseline,
            width = size.width,
            height = size.height,
            inset = StrokeWidth.toPx(),
        ) ?: return@Canvas

        val x = points.xs[index]

        drawLine(
            color = lineColor,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = 1.dp.toPx(),
        )
        drawCircle(
            color = dotColor,
            radius = 4.dp.toPx(),
            center = Offset(x, points.ys[index]),
        )
    }
}

private fun indexAt(x: Float, width: Int, lastIndex: Int): Int =
    (x / width * lastIndex).roundToInt().coerceIn(0, lastIndex)

private fun Modifier.alignedAt(fraction: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val width = constraints.maxWidth

    layout(width, placeable.height) {
        val x = (fraction * width - placeable.width / 2f).roundToInt()
            .coerceIn(0, (width - placeable.width).coerceAtLeast(0))

        placeable.place(x, 0)
    }
}

@Preview
@DarkModePreview
@Composable
private fun PriceHistorySparklinePreview() {
    UrgatTheme {
        Surface {
            PriceHistorySparkline(
                prices = listOf(100.0, 101.5, 100.8, 102.3, 103.1, 102.6, 104.0),
                times = emptyList(),
                baseline = 101.0,
                lineColor = Color(0xFF4CAF50),
                formatPrice = { "%.2f".format(it) },
                formatTime = { it.toString() },
                modifier = Modifier.size(240.dp, 96.dp),
            )
        }
    }
}
