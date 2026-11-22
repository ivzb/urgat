package com.ivzb.urgat.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.ivzb.urgat.R
import kotlinx.coroutines.launch

/**
 * A [HorizontalPager] with a selector for its pages (e.g. months or years).
 *
 * On short and wide windows (e.g. phones in landscape) the selector is a vertical rail on the
 * start side, leaving more vertical space for the content, otherwise it's a tab row on top.
 */
@Composable
fun GroupedPager(
    titles: List<String>,
    pagerState: PagerState,
    modifier: Modifier = Modifier,
    pageContent: @Composable (pageIndex: Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val onSelect: (Int) -> Unit = { index ->
        scope.launch { pagerState.animateScrollToPage(index) }
    }

    val pager = @Composable {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { pageIndex ->
            pageContent(pageIndex)
        }
    }

    if (isRailLayout()) {
        Row(modifier = modifier.fillMaxSize()) {
            GroupedPagerRail(titles, pagerState.currentPage, onSelect)
            VerticalDivider()
            pager()
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            GroupedPagerTabRow(titles, pagerState.currentPage, onSelect)
            pager()
        }
    }
}

@Composable
private fun isRailLayout(): Boolean {
    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass

    return windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) &&
        !windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
}

@Composable
private fun GroupedPagerTabRow(
    titles: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    PrimaryScrollableTabRow(
        selectedTabIndex = selectedIndex,
        edgePadding = 0.dp,
    ) {
        titles.forEachIndexed { index, title ->
            Tab(
                text = {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                selected = selectedIndex == index,
                onClick = { onSelect(index) },
            )
        }
    }
}

@Composable
private fun GroupedPagerRail(
    titles: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val railState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)

    // keep the selected item visible when the page is changed by swiping
    LaunchedEffect(selectedIndex) {
        val layoutInfo = railState.layoutInfo
        val isVisible = layoutInfo.visibleItemsInfo.any { item ->
            item.index == selectedIndex &&
                item.offset >= layoutInfo.viewportStartOffset &&
                item.offset + item.size <= layoutInfo.viewportEndOffset
        }

        if (!isVisible) {
            railState.animateScrollToItem(selectedIndex)
        }
    }

    LazyColumn(
        state = railState,
        contentPadding = PaddingValues(vertical = dimensionResource(R.dimen.vertical_margin)),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .width(RailWidth)
            .fillMaxHeight()
            .selectableGroup(),
    ) {
        itemsIndexed(titles) { index, title ->
            GroupedPagerRailItem(
                text = title,
                selected = selectedIndex == index,
                onClick = { onSelect(index) },
            )
        }
    }
}

@Composable
private fun GroupedPagerRailItem(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        selected = selected,
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .height(40.dp),
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val RailWidth = 160.dp
