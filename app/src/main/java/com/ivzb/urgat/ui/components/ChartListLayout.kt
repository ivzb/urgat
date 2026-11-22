package com.ivzb.urgat.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.min
import androidx.window.core.layout.WindowSizeClass
import com.ivzb.urgat.R

/**
 * Shows a [chart] followed by a list of [items].
 *
 * When the window is wide enough (large screens, unfolded foldables), the chart and the list
 * are split into two columns, otherwise the chart scrolls as the first list item.
 */
@Composable
fun ChartListLayout(
    chart: @Composable (Modifier) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    items: LazyListScope.() -> Unit,
) {
    val horizontalMargin = dimensionResource(R.dimen.horizontal_margin)
    val verticalMargin = dimensionResource(R.dimen.vertical_margin)

    if (isTwoColumnLayout()) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = horizontalMargin, vertical = verticalMargin),
        ) {

            BoxWithConstraints(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                // keep the chart square and fully visible within the column
                chart(Modifier.size(min(maxWidth, maxHeight)))
            }

            Spacer(modifier = Modifier.width(horizontalMargin))

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                content = items,
            )
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = horizontalMargin, vertical = verticalMargin),
            state = listState,
            modifier = modifier.fillMaxSize(),
        ) {

            item {
                chart(Modifier)
            }

            item {
                Spacer(modifier = Modifier.height(verticalMargin))
            }

            items()
        }
    }
}

@Composable
private fun isTwoColumnLayout(): Boolean =
    currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
