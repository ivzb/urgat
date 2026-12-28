package com.ivzb.urgat.domain.investment

import com.ivzb.urgat.data.forex.FakeForexRepository
import com.ivzb.urgat.data.investment.Investment
import com.ivzb.urgat.data.investment.InvestmentAsset
import com.ivzb.urgat.data.investment.InvestmentMovers
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import com.ivzb.urgat.domain.marketPrice.FakeGetPriceHistoryUseCase
import com.ivzb.urgat.util.Async
import java.math.BigDecimal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveInvestmentMoversUseCaseTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var fakeObserveInvestmentAssetsUseCase: FakeObserveInvestmentAssetsUseCase
    private lateinit var fakeGetPriceHistoryUseCase: FakeGetPriceHistoryUseCase
    private lateinit var fakeForexRepository: FakeForexRepository

    private lateinit var useCase: DefaultObserveInvestmentMoversUseCase

    // day: 100 * -1 / 9 = -11.11 USD, all time: +20 USD
    private val loser = asset("LOSER", marketPrice = "100", costPrice = "80", priceChange = "-1")

    // day: 50 * 2 / 12 = 8.33 USD, all time: -10 USD
    private val winner = asset("WINNER", marketPrice = "50", costPrice = "60", priceChange = "2")

    // day: 100 * 1 / 11 = 9.09 EUR = 18.18 USD
    private val euroWinner = asset("EURO", marketPrice = "100", costPrice = "100", priceChange = "1", currency = "EUR")

    private val stale = asset("STALE", marketPrice = "10", costPrice = "10", priceChange = "5", isStale = true)

    @Before
    fun setup() {
        fakeObserveInvestmentAssetsUseCase = FakeObserveInvestmentAssetsUseCase()
        fakeGetPriceHistoryUseCase = FakeGetPriceHistoryUseCase()
        fakeForexRepository = FakeForexRepository().apply { rates["EURUSD"] = BigDecimal("2") }

        useCase = DefaultObserveInvestmentMoversUseCase(
            fakeObserveInvestmentAssetsUseCase,
            fakeGetPriceHistoryUseCase,
            fakeForexRepository,
            dispatcher = testDispatcher,
        )

        fakeObserveInvestmentAssetsUseCase.emit(Async.Success(listOf(stale, loser, winner, euroWinner)))
    }

    @Test
    fun `day movers are ordered by money gained in a common currency with unknown last`() = runTest(testDispatcher) {
        val movers = movers(PriceHistoryRange.DAY)

        assertEquals(listOf("EURO", "WINNER", "LOSER", "STALE"), movers.movers.map { it.asset.name })
        assertEquals(0, BigDecimal("8.33").compareTo(movers.movers[1].change!!.setScale(2, java.math.RoundingMode.HALF_UP)))
        assertNull(movers.movers.last().change)
    }

    @Test
    fun `portfolio performance sums the holdings in the common currency`() = runTest(testDispatcher) {
        fakeGetPriceHistoryUseCase.times = listOf(1L, 2L)

        val movers = movers(PriceHistoryRange.DAY)

        // the stale asset is left out: 100 + 50 + 100 EUR * 2
        assertEquals(0, BigDecimal("350").compareTo(movers.value))
        assertEquals("USD", movers.currency)
        // the fake history doubles, so the portfolio was worth half as much at its start
        assertEquals(listOf(175.0, 350.0), movers.performance?.prices)
        // measured against the sum of the day changes: -11.11 + 8.33 + 18.18
        assertEquals(350 - 15.40, movers.performance?.baseline ?: 0.0, 0.01)
    }

    @Test
    fun `each mover carries the performance of its own holding`() = runTest(testDispatcher) {
        fakeGetPriceHistoryUseCase.times = listOf(1L, 2L)

        val movers = movers(PriceHistoryRange.DAY).movers.associateBy { it.asset.name }

        // in the asset's own currency, measured against its day change: 100 - (-11.11)
        val loser = movers.getValue("LOSER").performance
        assertEquals(listOf(50.0, 100.0), loser?.prices)
        assertEquals(111.11, loser?.baseline ?: 0.0, 0.01)
        assertEquals(listOf(50.0, 100.0), movers.getValue("EURO").performance?.prices)
        assertNull(movers.getValue("STALE").performance)
    }

    @Test
    fun `all time movers are ordered by unrealised pnl`() = runTest(testDispatcher) {
        val movers = movers(PriceHistoryRange.ALL_TIME)

        assertNull(movers.performance)

        assertEquals(listOf("LOSER", "EURO", "WINNER", "STALE"), movers.movers.map { it.asset.name })
        assertEquals(0, BigDecimal("20").compareTo(movers.movers.first().change))
    }

    @Test
    fun `other ranges show loading until the price histories are fetched`() = runTest(testDispatcher) {
        val emissions = useCase(flowOf(""), flowOf(""), flowOf(PriceHistoryRange.WEEK))
            .take(2)
            .toList()
            .map { (it as Async.Success).data }

        assertTrue(emissions[0].isLoading)
        assertEquals(false, emissions[1].isLoading)
        // the fake history starts at 1, so the change is measured from 1 to the current price
        assertEquals(listOf("EURO", "LOSER", "WINNER", "STALE"), emissions[1].movers.map { it.asset.name })
        assertEquals(setOf("LOSER", "WINNER", "EURO"), fakeGetPriceHistoryUseCase.calls.map { it.first }.toSet())
    }

    private suspend fun movers(range: PriceHistoryRange): InvestmentMovers =
        (useCase(flowOf(""), flowOf(""), flowOf(range)).first { (it as Async.Success).data.isLoading.not() } as Async.Success).data

    private fun asset(
        name: String,
        marketPrice: String,
        costPrice: String,
        priceChange: String,
        currency: String = "USD",
        isStale: Boolean = false,
    ): InvestmentAsset {
        val investment = Investment(
            id = name,
            name = name,
            shares = BigDecimal.ONE,
            costPrice = BigDecimal(costPrice),
            marketPrice = BigDecimal(marketPrice),
            category = "Stocks",
            currency = currency,
            date = 0,
            isDeleted = false,
            createdAt = 0,
            isMarketPriceStale = isStale,
            previousClosePrice = BigDecimal("10"),
            priceChange = BigDecimal(priceChange),
        )

        return InvestmentAsset(
            id = name,
            name = name,
            category = "Stocks",
            shares = BigDecimal.ONE,
            costPrice = BigDecimal(costPrice),
            marketPrice = BigDecimal(marketPrice),
            currency = currency,
            totals = listOf(),
            investments = listOf(investment),
        )
    }

}
