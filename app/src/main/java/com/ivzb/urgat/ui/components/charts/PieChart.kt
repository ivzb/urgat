package com.ivzb.urgat.ui.components.charts

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import com.ivzb.urgat.R
import com.ivzb.urgat.ui.components.DarkModePreview
import com.ivzb.urgat.ui.theme.UrgatTheme
import com.ivzb.urgat.ui.theme.dataColor
import java.lang.Math.toDegrees
import kotlin.math.absoluteValue
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

private const val FULL_CIRCLE_DEGREES = 360f
private const val QUARTER_CIRCLE_DEGREES = 90f

@Composable
fun PieChart(
    data: List<PieChartItem>,

    defaultText: AnnotatedString,

    modifier: Modifier = Modifier,
    textFontWeight: FontWeight? = null,
    textStyle: TextStyle,

    /** Hoisted selection, identified by [PieChartItem.title], so it can be shared between charts. */
    selectedTitle: String? = null,
    onSelectedTitleChanged: ((String?) -> Unit)? = null,
) {
    val total = data.map { it.value.absoluteValue }.sum()
    val strokeWidthDp = dimensionResource(R.dimen.pie_chart_stroke_width)
    val strokeWidth = with(LocalDensity.current) { strokeWidthDp.toPx() }

    val sliceAngles = remember(data) { mutableListOf<PieChartSliceAngle>() }
    val internalSelectedTitle = rememberSaveable { mutableStateOf<String?>(null) }

    // the selection is kept by title, so it survives data changes, like switching between tabs,
    // and falls back to no selection when the title is missing from the current data
    val currentTitle = if (onSelectedTitleChanged != null) selectedTitle else internalSelectedTitle.value
    val selectedIndex = data.indexOfFirst { it.title == currentTitle }.takeIf { it >= 0 }

    val currentTitleUpdated by rememberUpdatedState(currentTitle)
    val onSelectedTitleChangedUpdated by rememberUpdatedState(onSelectedTitleChanged)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f),
    ) {

        // read in the draw phase only, so the selection animation redraws instead of recomposing
        val offsets = data.mapIndexed { index, _ ->
            val isSelected = selectedIndex == index && data.size > 1
            animateFloatAsState(targetValue = if (isSelected) 50f else 0f)
        }

        PieChartCanvas(
            data = data,
            total = total,
            strokeWidth = strokeWidth,
            offsets = offsets,
            sliceAngles = sliceAngles,
            onSliceClick = {
                val title = data[it.index].title
                val newTitle = if (currentTitleUpdated == title) null else title
                val onSelected = onSelectedTitleChangedUpdated

                if (onSelected != null) {
                    onSelected(newTitle)
                } else {
                    internalSelectedTitle.value = newTitle
                }
            },
        )

        PieChartCenterText(
            data = data,
            total = total,
            selectedIndex = selectedIndex,
            defaultText = defaultText,
            textStyle = textStyle,
            textFontWeight = textFontWeight,
        )
    }
}

@Composable
private fun PieChartCanvas(
    data: List<PieChartItem>,
    total: Float,
    strokeWidth: Float,
    offsets: List<State<Float>>,
    sliceAngles: MutableList<PieChartSliceAngle>,
    onSliceClick: (PieChartSliceAngle) -> Unit,
) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(data) {
                detectTapGestures { tapOffset ->
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val dx = tapOffset.x - center.x
                    val dy = tapOffset.y - center.y

                    val distance = hypot(dx, dy)
                    val outerRadius = min(size.width, size.height) / 2f
                    val innerRadius = outerRadius - strokeWidth

                    if (distance !in innerRadius..outerRadius) {
                        return@detectTapGestures
                    }

                    var angle = toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()

                    if (angle < 0f) {
                        angle += FULL_CIRCLE_DEGREES
                    }

                    val adjustedAngle = (angle + QUARTER_CIRCLE_DEGREES) % FULL_CIRCLE_DEGREES

                    val tappedSlice = sliceAngles.firstOrNull {
                        adjustedAngle in it.start..(it.start + it.sweep)
                    }

                    tappedSlice?.let(onSliceClick)
                }
            }
    ) {

        drawPieSlices(
            data = data,
            total = total,
            strokeWidth = strokeWidth,
            offsets = offsets,
            sliceAngles = sliceAngles,
        )
    }
}

private fun DrawScope.drawPieSlices(
    data: List<PieChartItem>,
    total: Float,
    strokeWidth: Float,
    offsets: List<State<Float>>,
    sliceAngles: MutableList<PieChartSliceAngle>,
) {

    sliceAngles.clear()

    var startAngle = -QUARTER_CIRCLE_DEGREES

    data.forEachIndexed { index, item ->
        val sweepAngle = (item.value.absoluteValue / total) * FULL_CIRCLE_DEGREES
        sliceAngles += PieChartSliceAngle(
            index = index,
            start = startAngle + QUARTER_CIRCLE_DEGREES,
            sweep = sweepAngle
        )

        val halfStroke = strokeWidth / 2
        val diameter = size.minDimension - strokeWidth
        val offset = offsets[index].value

        val rad = Math.toRadians((startAngle + sweepAngle / 2).toDouble())
        val dx = (offset * kotlin.math.cos(rad)).toFloat()
        val dy = (offset * kotlin.math.sin(rad)).toFloat()

        drawArc(
            color = dataColor(index),
            startAngle = startAngle,
            sweepAngle = sweepAngle,
            useCenter = false,
            topLeft = Offset(halfStroke, halfStroke) + Offset(dx, dy),
            size = Size(diameter, diameter),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )

        startAngle += sweepAngle
    }
}

@Composable
private fun PieChartCenterText(
    data: List<PieChartItem>,
    total: Float,
    selectedIndex: Int?,
    defaultText: AnnotatedString,
    textStyle: TextStyle,
    textFontWeight: FontWeight?,
) {
    val centerText = remember(selectedIndex, defaultText, data) {
        if (selectedIndex == null) {
            defaultText
        } else {
            val item = data[selectedIndex]
            val percentage = (item.value.absoluteValue / total) * 100f

            buildAnnotatedString {
                append(item.title)
                append(" (%.1f%%)".format(percentage))
                appendLine()

                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(item.total)
                }
            }
        }
    }

    Text(
        text = centerText,
        style = textStyle,
        fontWeight = textFontWeight,
        textAlign = TextAlign.Center,
    )
}

data class PieChartItem(
    val value: Float,
    val title: String,
    val total: AnnotatedString,
)

private data class PieChartSliceAngle(
    val index: Int,
    val start: Float,
    val sweep: Float
)

@Preview
@DarkModePreview
@Composable
private fun PieChartPreview() {
    UrgatTheme {
        PieChart(
            data = listOf(
                PieChartItem(45f, "18-34", AnnotatedString("45%")),
                PieChartItem(25f, "35-49", AnnotatedString("25%")),
                PieChartItem(20f, "50-64", AnnotatedString("20%")),
                PieChartItem(10f, "65+", AnnotatedString("10%")),
            ),
            defaultText = buildAnnotatedString {
                append("Expenses:\n")

                withStyle(SpanStyle(color = Color.Red)) {
                    append("222")
                }
            },
            textStyle = TextStyle.Default,
            modifier = Modifier,
        )
    }
}
