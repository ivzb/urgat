package com.ivzb.urgat.data.marketPrice

import com.ivzb.urgat.util.FakeLogger
import com.ivzb.urgat.util.FakeTimeProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import java.math.BigDecimal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class YahooFinancePriceHistoryTest {

    private lateinit var api: YahooFinanceApi
    private lateinit var repository: YahooFinanceMarketPriceRepository

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        api = mockk()
        repository = YahooFinanceMarketPriceRepository(
            dispatcher = testDispatcher,
            api = api,
            logger = FakeLogger(),
            timeProvider = FakeTimeProvider(),
            scope = TestScope(testDispatcher),
        )
    }

    @Test
    fun `fetchPriceHistory requests the range's interval and maps the baseline`() = runTest(testDispatcher) {
        coEvery { api.fetch("AAPL", interval = "1d", range = "1y") } returns
            history(closes = listOf(150.0, null, 170.0), previousClose = 140.0, timestamps = listOf(10L, 20L, 30L))

        val result = requireNotNull(repository.fetchPriceHistory("aapl", PriceHistoryRange.YEAR))

        assertEquals(PriceHistoryRange.YEAR, result.range)
        assertEquals(listOf(150.0, 170.0), result.prices)
        assertEquals(listOf(10_000L, 30_000L), result.times)
        assertEquals(140.0, requireNotNull(result.baseline), 0.0)
    }

    @Test
    fun `fetchPriceHistory falls back to the first price without a previous close`() = runTest(testDispatcher) {
        coEvery { api.fetch("AAPL", interval = "1mo", range = "max") } returns
            history(closes = listOf(1.0, 2.0), previousClose = null)

        val result = requireNotNull(repository.fetchPriceHistory("AAPL", PriceHistoryRange.ALL_TIME))

        assertEquals(1.0, requireNotNull(result.baseline), 0.0)
    }

    @Test
    fun `fetchPriceHistory for a day reuses the cached quote`() = runTest(testDispatcher) {
        coEvery { api.fetch("AAPL") } returns response(price = 100.0, shortName = "Apple", previousClose = 98.0)

        repository.fetchPrice("AAPL")
        val result = requireNotNull(repository.fetchPriceHistory("AAPL", PriceHistoryRange.DAY))

        assertEquals(98.0, requireNotNull(result.baseline), 0.0)
        coVerify(exactly = 1) { api.fetch(any(), any(), any()) }
    }

    @Test
    fun `fetchPriceHistory caches per range until clearCache`() = runTest(testDispatcher) {
        coEvery { api.fetch("AAPL", interval = any(), range = any()) } returns
            history(closes = listOf(1.0, 2.0), previousClose = 1.0)

        repository.fetchPriceHistory("AAPL", PriceHistoryRange.WEEK)
        repository.fetchPriceHistory("AAPL", PriceHistoryRange.WEEK)
        repository.fetchPriceHistory("AAPL", PriceHistoryRange.MONTH)

        coVerify(exactly = 1) { api.fetch("AAPL", interval = "30m", range = "5d") }
        coVerify(exactly = 1) { api.fetch("AAPL", interval = "60m", range = "1mo") }

        repository.clearCache()
        repository.fetchPriceHistory("AAPL", PriceHistoryRange.WEEK)

        coVerify(exactly = 2) { api.fetch("AAPL", interval = "30m", range = "5d") }
    }

    @Test
    fun `fetchPriceHistory failure does not back off the quote`() = runTest(testDispatcher) {
        coEvery { api.fetch("AAPL", interval = "1d", range = "1y") } throws IOException("no connection")
        coEvery { api.fetch("AAPL") } returns response(price = 100.0, shortName = "Apple")

        assertNull(repository.fetchPriceHistory("AAPL", PriceHistoryRange.YEAR))

        assertEquals(BigDecimal("100"), requireNotNull(repository.fetchPrice("AAPL")).price)
    }

    private fun history(
        closes: List<Double?>,
        previousClose: Double?,
        timestamps: List<Long> = emptyList(),
    ) = YahooFinanceResponse(
        chart = YahooFinanceResponse.Chart(
            result = listOf(
                YahooFinanceResponse.Result(
                    timestamp = timestamps,
                    meta = YahooFinanceResponse.Meta(
                        regularMarketPrice = closes.filterNotNull().last(),
                        currency = "USD",
                        shortName = "Apple",
                        chartPreviousClose = previousClose,
                        priceHint = 2,
                    ),
                    indicators = YahooFinanceResponse.Indicators(
                        quote = listOf(YahooFinanceResponse.Quote(close = closes)),
                    ),
                )
            )
        )
    )

    private fun response(price: Double, shortName: String, previousClose: Double = price) = YahooFinanceResponse(
        chart = YahooFinanceResponse.Chart(
            result = listOf(
                YahooFinanceResponse.Result(
                    meta = YahooFinanceResponse.Meta(
                        regularMarketPrice = price,
                        currency = "USD",
                        shortName = shortName,
                        chartPreviousClose = previousClose,
                        priceHint = 2,
                    )
                )
            )
        )
    )
}
