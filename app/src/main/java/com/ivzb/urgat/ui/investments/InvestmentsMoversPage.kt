package com.ivzb.urgat.ui.investments

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import com.ivzb.urgat.R
import com.ivzb.urgat.data.investment.InvestmentAsset
import com.ivzb.urgat.data.investment.InvestmentMover
import com.ivzb.urgat.data.investment.InvestmentMovers
import com.ivzb.urgat.data.marketPrice.PriceHistory
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import com.ivzb.urgat.ui.components.DarkModePreview
import com.ivzb.urgat.ui.components.EmptyState
import com.ivzb.urgat.ui.components.FilteringUiInfo
import com.ivzb.urgat.ui.components.ListItem
import com.ivzb.urgat.ui.components.PreviewPriceHistory
import com.ivzb.urgat.ui.theme.UrgatTheme
import com.ivzb.urgat.util.UNKNOWN
import com.ivzb.urgat.util.annotateFinance
import com.ivzb.urgat.util.formatCurrency
import com.ivzb.urgat.util.formatPnL
import com.ivzb.urgat.util.formatPrice
import java.math.BigDecimal

/**
 * Assets from the biggest winner to the biggest loser over the selected range, under the chart of
 * the whole portfolio - or of the asset whose name is [selectedAssetName], picked by tapping it.
 */
@Composable
internal fun MoversPage(
    movers: InvestmentMovers,
    onRangeChange: (PriceHistoryRange) -> Unit,

    selectedAssetName: String?,
    onMoverClick: (String) -> Unit,

    filteringUiInfo: FilteringUiInfo,
    onResetFilters: () -> Unit,

    listState: LazyListState,
    onListStateChanged: (LazyListState) -> Unit,
) {

    LaunchedEffect(Unit) {
        onListStateChanged(listState)
    }

    if (movers.movers.isEmpty() && !movers.isLoading) {
        EmptyState(
            filteringUiInfo = filteringUiInfo,
            onButtonClick = { onResetFilters() },
        )

        return
    }

    // a mover filtered out of the list falls back to the portfolio
    val selectedMover = movers.movers.firstOrNull { it.asset.name == selectedAssetName }

    LazyColumn(
        contentPadding = PaddingValues(
            horizontal = dimensionResource(R.dimen.content_padding_horizontal),
            vertical = dimensionResource(R.dimen.content_padding_vertical),
        ),
        state = listState,
        modifier = Modifier.fillMaxSize(),
    ) {

        item(key = PERFORMANCE_KEY) {
            Column {
                if (selectedMover != null) {
                    MoverPerformance(
                        mover = selectedMover,
                        range = movers.range,
                        isLoading = movers.isLoading,
                        onRangeChange = onRangeChange,
                    )
                } else {
                    PortfolioPerformance(
                        movers = movers,
                        onRangeChange = onRangeChange,
                    )
                }
            }
        }

        itemsIndexed(
            items = movers.movers,
            key = { _, mover -> mover.asset.id },
        ) { index, mover ->
            MoverItem(
                mover = mover,
                colorIndex = index,
                onClick = { onMoverClick(mover.asset.name) },
            )
        }
    }
}

/** The worth of the whole portfolio over the selected range, along with its change. */
@Composable
private fun PortfolioPerformance(
    movers: InvestmentMovers,
    onRangeChange: (PriceHistoryRange) -> Unit,
) {
    val value = movers.value

    PreviewPriceHistory(
        range = movers.range,
        priceHistory = movers.performance,
        isLoading = movers.isLoading,
        marketPrice = if (value != null && movers.currency != null) value.formatPrice(movers.currency, digits = PRICE_DIGITS) else UNKNOWN,
        price = value,
        previousClose = movers.performance?.baseline?.toBigDecimal(),
        digits = PRICE_DIGITS,
        onRangeChange = onRangeChange,
    )
}

private const val PERFORMANCE_KEY = "performance"
private const val PRICE_DIGITS = 2

/** The worth of a single [mover]'s holding over the selected [range], titled with its name. */
@Composable
private fun MoverPerformance(
    mover: InvestmentMover,
    range: PriceHistoryRange,
    isLoading: Boolean,
    onRangeChange: (PriceHistoryRange) -> Unit,
) {
    val asset = mover.asset

    Text(
        text = asset.name,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = dimensionResource(R.dimen.vertical_margin)),
    )

    PreviewPriceHistory(
        range = range,
        priceHistory = mover.performance,
        isLoading = isLoading,
        marketPrice = if (asset.isMarketPriceStale) UNKNOWN else asset.marketPrice.formatPrice(asset.currency.formatCurrency(), digits = PRICE_DIGITS),
        price = asset.marketPrice.takeUnless { asset.isMarketPriceStale },
        previousClose = mover.change?.let { asset.marketPrice - it },
        digits = PRICE_DIGITS,
        onRangeChange = onRangeChange,
    )
}

@Composable
private fun MoverItem(
    mover: InvestmentMover,
    colorIndex: Int,
    onClick: () -> Unit,
) {
    ListItem(
        textLeft = mover.asset.name,
        subTextLeft = mover.asset.category,

        textRight = mover.asset.formatMarketPrice(),
        subTextRight = annotateMoverChange(mover),

        colorIndex = colorIndex,

        onClick = onClick,
    )
}

private fun annotateMoverChange(mover: InvestmentMover): AnnotatedString {
    val change = mover.change ?: return AnnotatedString(UNKNOWN)

    val amount = "${change.formatPnL(withPercentageSign = false)} ${mover.asset.currency.formatCurrency()}"
    val text = mover.changePercentage?.let { "$amount (${it.formatPnL()})" } ?: amount

    return annotateFinance(text = text, amount = change)
}

@Preview
@DarkModePreview
@Composable
private fun MoversPagePreview() {
    fun asset(name: String, marketPrice: String) = InvestmentAsset(
        id = name,
        name = name,
        category = "Stocks",
        shares = BigDecimal.ONE,
        costPrice = BigDecimal("100"),
        marketPrice = BigDecimal(marketPrice),
        currency = "USD",
        totals = listOf(),
        investments = listOf(),
    )

    UrgatTheme {
        MoversPage(
            movers = InvestmentMovers(
                range = PriceHistoryRange.WEEK,
                movers = listOf(
                    InvestmentMover(asset("NVDA", "1250"), BigDecimal("84.2"), BigDecimal("7.22")),
                    InvestmentMover(asset("AAPL", "830"), BigDecimal("3.1"), BigDecimal("0.37")),
                    InvestmentMover(asset("TSLA", "410"), BigDecimal("-25.6"), BigDecimal("-5.88")),
                ),
                value = BigDecimal("2490"),
                currency = "USD",
                performance = PriceHistory(
                    range = PriceHistoryRange.WEEK,
                    prices = listOf(2428.3, 2441.0, 2419.5, 2455.2, 2462.8, 2478.1, 2490.0),
                    baseline = 2428.3,
                    times = List(7) { 1_764_547_200_000 + it * 24 * 60 * 60 * 1000L },
                ),
            ),
            onRangeChange = {},
            selectedAssetName = null,
            onMoverClick = {},
            filteringUiInfo = InvestmentsFilteringUiInfo(),
            onResetFilters = {},
            listState = LazyListState(),
            onListStateChanged = {},
        )
    }
}
