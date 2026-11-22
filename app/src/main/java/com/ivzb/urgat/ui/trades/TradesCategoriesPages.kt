package com.ivzb.urgat.ui.trades

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.ivzb.urgat.R
import com.ivzb.urgat.data.trade.Trade
import com.ivzb.urgat.data.trade.TradeCategory
import com.ivzb.urgat.domain.trades.GroupedTradeCategories
import com.ivzb.urgat.ui.components.ChartListLayout
import com.ivzb.urgat.ui.components.EmptyState
import com.ivzb.urgat.ui.components.FilteringUiInfo
import com.ivzb.urgat.ui.components.GroupedPager
import com.ivzb.urgat.ui.components.ListItem
import com.ivzb.urgat.ui.components.charts.PieChart
import com.ivzb.urgat.ui.components.charts.PieChartItem
import com.ivzb.urgat.util.annotateChart
import com.ivzb.urgat.util.annotateTradesTotals
import com.ivzb.urgat.util.isFirst
import com.ivzb.urgat.util.isLast
import com.ivzb.urgat.util.paddingIf
import com.ivzb.urgat.util.rememberLazyListStates

@Composable
internal fun GroupedCategoriesPage(
    categories: List<GroupedTradeCategories>,
    filteringUiInfo: FilteringUiInfo,
    expandedCategoryIds: Set<String>,
    onCategoryClick: (String) -> Unit,
    onTradeClick: (Trade) -> Unit,
    onResetFilters: () -> Unit,
    onListStateChanged: (LazyListState) -> Unit,
) {
    val pagerState = rememberPagerState { categories.size }
    val nestedListStates = rememberLazyListStates(categories.size)

    if (categories.isEmpty()) {
        EmptyState(
            filteringUiInfo = filteringUiInfo,
            onButtonClick = { onResetFilters() },
        )
        return
    }

    GroupedPager(
        titles = categories.map { it.group },
        pagerState = pagerState,
    ) { pageIndex ->

        val category = categories[pageIndex]

        CategoriesPage(
            group = category.group,
            total = annotateTradesTotals(category.total),

            categories = category.items,
            expandedCategoryIds = expandedCategoryIds,

            filteringUiInfo = filteringUiInfo,
            onResetFilters = onResetFilters,

            onCategoryClick = onCategoryClick,
            onTradeClick = onTradeClick,

            listState = nestedListStates[pageIndex],
            onListStateChanged = onListStateChanged,
        )
    }
}

@Composable
internal fun CategoriesPage(
    group: String,
    total: AnnotatedString?,

    categories: List<TradeCategory>,
    expandedCategoryIds: Set<String>,

    filteringUiInfo: FilteringUiInfo,
    onResetFilters: () -> Unit,

    onCategoryClick: (String) -> Unit,
    onTradeClick: (Trade) -> Unit,

    listState: LazyListState,
    onListStateChanged: (LazyListState) -> Unit,
) {

    LaunchedEffect(Unit) {
        onListStateChanged(listState)
    }

    if (categories.isEmpty()) {
        EmptyState(
            filteringUiInfo = filteringUiInfo,
            onButtonClick = { onResetFilters() },
        )
        return
    }

    ChartListLayout(
        chart = { modifier ->
            CategoriesChart(
                group = group,
                total = total,
                categories = categories,
                modifier = modifier,
            )
        },
        listState = listState,
    ) {

        categoryItems(
            categories = categories,
            expandedCategoryIds = expandedCategoryIds,
            onCategoryClick = onCategoryClick,
            onTradeClick = onTradeClick,
        )
    }
}

@Composable
private fun CategoriesChart(
    group: String,
    total: AnnotatedString?,
    categories: List<TradeCategory>,
    modifier: Modifier = Modifier,
) {
    val data = categories.map {
        PieChartItem(
            value = it.trades.sumOf { it.amount }.toFloat(),
            title = it.name,
            total = annotateTradesTotals(it.totals),
        )
    }
    val defaultText = annotateChart(group, total)

    PieChart(
        data = data,
        defaultText = defaultText,
        textStyle = MaterialTheme.typography.titleLarge,
        modifier = modifier,
    )
}

private fun LazyListScope.categoryItems(
    categories: List<TradeCategory>,
    expandedCategoryIds: Set<String>,
    onCategoryClick: (String) -> Unit,
    onTradeClick: (Trade) -> Unit,
) {
    categories.forEachIndexed { index, category ->
        item(key = category.id) {
            CategoryItem(
                category = category,
                colorIndex = index,
                onClick = { onCategoryClick(category.id) },
            )
        }

        val isExpanded = expandedCategoryIds.contains(category.id)

        if (isExpanded) {
            subTrades(category.trades, onTradeClick)
        }
    }
}

private fun LazyListScope.subTrades(
    trades: List<Trade>,
    onTradeClick: (Trade) -> Unit,
) {
    itemsIndexed(
        trades,
        key = { _, trade -> trade.id },
    ) { index, trade ->

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = dimensionResource(R.dimen.horizontal_margin))
                .paddingIf(
                    condition = index.isFirst(),
                    top = dimensionResource(R.dimen.expanded_group_vertical_margin)
                )
                .paddingIf(
                    condition = index.isLast(trades.size),
                    bottom = dimensionResource(R.dimen.expanded_group_vertical_margin)
                ),
            shadowElevation = 2.dp,
        ) {

            TradeItem(
                trade = trade,
                onTradeClick = onTradeClick,
            )
        }
    }
}

@Composable
private fun CategoryItem(
    category: TradeCategory,
    colorIndex: Int,
    onClick: () -> Unit,
) {

    ListItem(
        textLeft = category.name,
        subTextRight = annotateTradesTotals(category.totals),
        colorIndex = colorIndex,
        onClick = onClick,
    )
}
