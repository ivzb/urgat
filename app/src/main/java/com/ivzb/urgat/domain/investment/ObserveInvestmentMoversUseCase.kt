package com.ivzb.urgat.domain.investment

import com.ivzb.urgat.data.forex.ForexRepository
import com.ivzb.urgat.data.investment.InvestmentAsset
import com.ivzb.urgat.data.investment.InvestmentMover
import com.ivzb.urgat.data.investment.InvestmentMovers
import com.ivzb.urgat.data.marketPrice.PriceHistory
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import com.ivzb.urgat.data.marketPrice.changeOver
import com.ivzb.urgat.di.DefaultDispatcher
import com.ivzb.urgat.domain.marketPrice.GetPriceHistoryUseCase
import com.ivzb.urgat.util.Async
import com.ivzb.urgat.util.calculatePnL
import com.ivzb.urgat.util.formatCurrency
import com.ivzb.urgat.util.isZero
import java.math.BigDecimal
import java.math.MathContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.transformLatest

interface ObserveInvestmentMoversUseCase {

    operator fun invoke(
        searchQueryFlow: Flow<String>,
        filterTypeFlow: Flow<String>,
        rangeFlow: Flow<PriceHistoryRange>,
    ): Flow<Async<InvestmentMovers>>

}

/**
 * Orders the assets by the money their current holding gained or lost over the selected range,
 * along with the performance of the whole portfolio over it.
 *
 * The day is measured from the previous close, all time is the unrealised P&L and every other
 * range is measured from the start of the quote's price history. The histories have to be fetched
 * first, so a loading [InvestmentMovers] is emitted meanwhile (rather than [Async.Loading], which
 * would put the whole screen into its loading state).
 *
 * Amounts in different currencies are only comparable once converted to a common one - the
 * currency most assets are in. Assets which can't be converted are still ordered by their own
 * amount, but left out of the portfolio's performance.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DefaultObserveInvestmentMoversUseCase @Inject constructor(
    private val observeInvestmentAssetsUseCase: ObserveInvestmentAssetsUseCase,
    private val getPriceHistoryUseCase: GetPriceHistoryUseCase,
    private val forexRepository: ForexRepository,
    @DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) : ObserveInvestmentMoversUseCase {

    override fun invoke(
        searchQueryFlow: Flow<String>,
        filterTypeFlow: Flow<String>,
        rangeFlow: Flow<PriceHistoryRange>,
    ): Flow<Async<InvestmentMovers>> {
        var latest: InvestmentMovers? = null

        return combine(
            observeInvestmentAssetsUseCase(searchQueryFlow = searchQueryFlow, dateRangeFlow = null, filterTypeFlow = filterTypeFlow, sortTypeFlow = null, limitFlow = null),
            rangeFlow,
            ::Pair,
        ).transformLatest { (assets, range) ->
            when (assets) {
                Async.Loading -> emit(Async.Loading)

                Async.Error -> emit(Async.Error)

                is Async.Success -> {
                    // what is shown for the same range stays while it is refreshed
                    val shown = latest?.takeIf { it.range == range } ?: InvestmentMovers(range = range)
                    emit(Async.Success(shown.copy(isLoading = true)))

                    val movers = movers(assets.data, range)
                    latest = movers
                    emit(Async.Success(movers))
                }
            }
        }.flowOn(dispatcher)
    }

    private suspend fun movers(assets: List<InvestmentAsset>, range: PriceHistoryRange): InvestmentMovers {
        val currency = assets
            .groupingBy { it.currency.formatCurrency() }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key

        val performances = coroutineScope {
            assets.map { asset -> async { performance(asset, range, currency) } }.awaitAll()
        }

        // the portfolio is made of the holdings whose current worth is known in the common currency
        val holdings = performances.mapNotNull { performance ->
            performance.rate
                ?.takeUnless { performance.mover.asset.isMarketPriceStale }
                ?.let { rate -> performance to rate }
        }
        val value = holdings.takeIf { it.isNotEmpty() }?.sumOf { (performance, rate) -> performance.mover.asset.marketPrice * rate }
        val change = holdings.sumOf { (performance, rate) -> (performance.mover.change ?: BigDecimal.ZERO) * rate }

        return InvestmentMovers(
            range = range,
            movers = performances
                .sortedWith(compareByDescending(nullsFirst()) { it.comparableChange })
                .map { it.mover },
            value = value,
            currency = currency,
            performance = value?.let {
                portfolioHistory(
                    range = range,
                    holdings = holdings.map { (performance, rate) ->
                        PortfolioHolding(performance.mover.asset.marketPrice * rate, performance.history)
                    },
                    baseline = (value - change).toDouble(),
                )
            },
        )
    }

    private suspend fun performance(asset: InvestmentAsset, range: PriceHistoryRange, currency: String?): AssetPerformance {
        val history = if (asset.isMarketPriceStale) null else getPriceHistoryUseCase(asset.name, range)

        val rate = currency?.let { runCatching { forexRepository.convert(BigDecimal.ONE, asset.currency, it) }.getOrNull() }

        val mover = mover(asset, range, history)

        return AssetPerformance(mover = mover.withPerformance(range, history), history = history, rate = rate)
    }

    /** The worth of the [InvestmentMover]'s holding over the [range], drawn the same as the portfolio's. */
    private fun InvestmentMover.withPerformance(range: PriceHistoryRange, history: PriceHistory?): InvestmentMover {
        if (asset.isMarketPriceStale) return this

        return copy(
            performance = portfolioHistory(
                range = range,
                holdings = listOf(PortfolioHolding(asset.marketPrice, history)),
                baseline = change?.let { (asset.marketPrice - it).toDouble() },
            ),
        )
    }

    private fun mover(asset: InvestmentAsset, range: PriceHistoryRange, history: PriceHistory?): InvestmentMover {
        if (asset.isMarketPriceStale) return InvestmentMover(asset)

        if (range == PriceHistoryRange.ALL_TIME) {
            return InvestmentMover(
                asset = asset,
                change = asset.marketPrice - asset.costPrice,
                changePercentage = asset.unrealisedPnL,
            )
        }

        val quote = asset.investments.firstOrNull { it.previousClosePrice != null }
        val previousClose = quote?.previousClosePrice
        val price = quote?.priceChange?.let { previousClose?.plus(it) }

        val priceChange = history.changeOver(range, price, previousClose)
            ?.takeUnless { it.baseline.isZero() || (it.baseline + it.amount).isZero() }

        return InvestmentMover(
            asset = asset,
            // the price move applied to the holding's current value
            change = priceChange?.let { (asset.marketPrice * it.amount).divide(it.baseline + it.amount, MathContext.DECIMAL64) },
            changePercentage = priceChange?.let { calculatePnL(it.baseline, it.baseline + it.amount) },
        )
    }

    /** An asset's [mover] with the [history] of its quote and the [rate] to the common currency. */
    private class AssetPerformance(
        val mover: InvestmentMover,
        val history: PriceHistory?,
        val rate: BigDecimal?,
    ) {
        val comparableChange: BigDecimal?
            get() = mover.change?.let { change -> rate?.let { change * it } ?: change }
    }

}
