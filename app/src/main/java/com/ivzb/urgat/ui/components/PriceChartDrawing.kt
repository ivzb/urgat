package com.ivzb.urgat.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

private val StrokeWidth = 2.5.dp

// room around the last price's marker, so its halo is never clipped
internal val MarkerInset = 12.dp

private val GridSpacing = 16.dp

private const val FILL_ALPHA = 0.28f
private const val GRID_ALPHA = 0.35f
private const val PRICE_LINE_ALPHA = 0.6f
private const val HALO_ALPHA = 0.15f
private const val HALO_RING_ALPHA = 0.35f

internal data class PriceChartColors(
    val line: Color,
    val grid: Color,
    val selection: Color,
    val surface: Color,
)

/** How wide the line itself is, leaving room for the last price's marker at its end. */
internal fun Density.lineWidth(width: Float): Float = width - MarkerInset.toPx()

/**
 * The [prices] as a line over a dotted grid with a fading fill below it, a dashed line at the last
 * price which ends in a haloed marker, and the point at [selectedIndex] picked out, if any.
 */
internal fun DrawScope.drawPriceChart(
    prices: List<Double>,
    selectedIndex: Int?,
    colors: PriceChartColors,
) {
    drawDotGrid(color = colors.grid.copy(alpha = GRID_ALPHA))

    val scale = PriceChartScale.of(prices, height = size.height, inset = MarkerInset.toPx())
    val width = lineWidth(size.width)
    val strokeWidth = StrokeWidth.toPx()

    drawLineWithFill(
        prices = downsample(prices, maxPoints = (width / strokeWidth).toInt()),
        scale = scale,
        width = width,
        color = colors.line,
        strokeWidth = strokeWidth,
    )

    val lastY = scale.y(prices.last())

    drawDashedHorizontalLine(
        y = lastY,
        color = colors.line.copy(alpha = PRICE_LINE_ALPHA),
        strokeWidth = 1.dp.toPx(),
        dashLength = 4.dp.toPx(),
    )

    drawLastPriceMarker(center = Offset(width, lastY), color = colors.line)

    selectedIndex?.let { index ->
        drawSelection(
            center = Offset(index * width / prices.lastIndex, scale.y(prices[index])),
            colors = colors,
        )
    }
}

private fun DrawScope.drawDotGrid(color: Color) {
    val spacing = GridSpacing.toPx()
    val (width, height) = size
    val points = buildList {
        var y = spacing / 2

        while (y < height) {
            var x = spacing / 2

            while (x < width) {
                add(Offset(x, y))
                x += spacing
            }

            y += spacing
        }
    }

    drawPoints(points = points, pointMode = PointMode.Points, color = color, strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
}

private fun DrawScope.drawLineWithFill(
    prices: List<Double>,
    scale: PriceChartScale,
    width: Float,
    color: Color,
    strokeWidth: Float,
) {
    val step = width / prices.lastIndex
    val line = Path().apply {
        moveTo(0f, scale.y(prices.first()))

        for (index in 1..prices.lastIndex) {
            lineTo(index * step, scale.y(prices[index]))
        }
    }

    val fill = Path().apply {
        addPath(line)
        lineTo(width, size.height)
        lineTo(0f, size.height)
        close()
    }

    drawPath(
        path = fill,
        brush = Brush.verticalGradient(
            colors = listOf(color.copy(alpha = FILL_ALPHA), Color.Transparent),
            startY = 0f,
            endY = size.height,
        ),
    )

    drawPath(
        path = line,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawLastPriceMarker(center: Offset, color: Color) {
    val haloRadius = MarkerInset.toPx() - 1.dp.toPx()

    drawCircle(color = color.copy(alpha = HALO_ALPHA), radius = haloRadius, center = center)
    drawCircle(
        color = color.copy(alpha = HALO_RING_ALPHA),
        radius = haloRadius,
        center = center,
        style = Stroke(width = 1.5.dp.toPx()),
    )
    drawCircle(color = color, radius = 5.dp.toPx(), center = center)
}

private fun DrawScope.drawSelection(center: Offset, colors: PriceChartColors) {
    drawLine(
        color = colors.selection,
        start = Offset(center.x, 0f),
        end = Offset(center.x, size.height),
        strokeWidth = 1.dp.toPx(),
    )
    drawCircle(color = colors.surface, radius = 6.dp.toPx(), center = center)
    drawCircle(color = colors.line, radius = 4.dp.toPx(), center = center)
}
