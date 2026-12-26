package com.ivzb.urgat.data.marketPrice

import com.ivzb.urgat.di.ApplicationScope
import com.ivzb.urgat.di.IoDispatcher
import com.ivzb.urgat.util.Logger
import com.ivzb.urgat.util.TimeProvider
import com.ivzb.urgat.util.Tracker
import com.ivzb.urgat.util.normalizeInstrument
import java.io.IOException
import java.math.BigDecimal
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

class YahooFinanceMarketPriceRepository @Inject constructor(
    @IoDispatcher private val dispatcher: CoroutineDispatcher,
    private val api: YahooFinanceApi,
    private val logger: Logger,
    private val timeProvider: TimeProvider,
    @ApplicationScope private val scope: CoroutineScope,
) : MarketPriceRepository {

    private val _refreshFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val refreshFlow: Flow<Unit> = _refreshFlow.asSharedFlow()

    /** Fetched prices, kept until [clearCache]. Only ever holds successful fetches. */
    private val cache = ConcurrentHashMap<String, Deferred<MarketPrice?>>()

    private val historyCache = ConcurrentHashMap<String, Deferred<PriceHistory?>>()

    /** Keys which failed recently, so they are not asked for again on every single update. */
    private val failures = ConcurrentHashMap<String, Failure>()

    @Volatile
    private var fetchedAt: Long? = null

    override val lastFetchedAt: Long? get() = fetchedAt

    override suspend fun fetchPrice(symbol: String): MarketPrice? {
        val symbol = normalizeInstrument(symbol.uppercase())

        return fetchCached(key = symbol, cache = cache) {
            val result = api.fetch(symbol).chart.result.first()
            val meta = result.meta
            val closes = result.closes()

            MarketPrice(
                symbol = symbol,
                description = meta.shortName,
                price = BigDecimal(meta.regularMarketPrice),
                currency = meta.currency,
                previousClosePrice = BigDecimal(
                    meta.chartPreviousClose ?: throw SerializationException("Field 'chartPreviousClose' is required")
                ),
                pricePrecision = meta.priceHint,
                priceHistory = closes.prices,
                priceHistoryTimes = closes.times,
            ).also {
                fetchedAt = timeProvider.currentTimeMillis()
                logger.debug("market price fetched: $it")
            }
        }
    }

    override suspend fun fetchPriceHistory(symbol: String, range: PriceHistoryRange): PriceHistory? {
        if (range == PriceHistoryRange.DAY) {
            return fetchPrice(symbol)?.let { marketPrice ->
                PriceHistory(
                    range = range,
                    prices = marketPrice.priceHistory,
                    baseline = marketPrice.previousClosePrice.toDouble(),
                    times = marketPrice.priceHistoryTimes,
                )
            }
        }

        val symbol = normalizeInstrument(symbol.uppercase())

        return fetchCached(key = historyKey(symbol, range), cache = historyCache) {
            val result = api.fetch(symbol, interval = range.interval, range = range.range).chart.result.first()
            val closes = result.closes()

            PriceHistory(
                range = range,
                prices = closes.prices,
                baseline = result.meta.chartPreviousClose ?: closes.prices.firstOrNull(),
                times = closes.times,
            ).also {
                logger.debug("price history fetched: $symbol ${range.range} ${it.prices.size} prices")
            }
        }
    }

    private fun YahooFinanceResponse.Result.closes(): Closes {
        val closes = indicators?.quote?.firstOrNull()?.close.orEmpty()
        val points = closes.mapIndexedNotNull { index, close -> close?.let { index to it } }

        return Closes(
            prices = points.map { (_, close) -> close },
            times = if (timestamp.size == closes.size) {
                points.map { (index, _) -> timestamp[index] * MILLIS_PER_SECOND }
            } else {
                emptyList()
            },
        )
    }

    private class Closes(val prices: List<Double>, val times: List<Long>)

    private fun historyKey(symbol: String, range: PriceHistoryRange): String = "$symbol ${range.name}"

    private suspend fun <T : Any> fetchCached(
        key: String,
        cache: ConcurrentHashMap<String, Deferred<T?>>,
        fetch: suspend () -> T,
    ): T? {
        if (isBackingOff(key)) {
            logger.debug("market price fetch skipped while backing off: $key")
            return null
        }

        val attempt = cache.getOrPut(key) {
            scope.async {
                withContext(dispatcher) {
                    try {
                        fetch()
                    } catch (e: IOException) {
                        onFetchFailed(key, e)
                    } catch (e: HttpException) {
                        onFetchFailed(key, e)
                    } catch (e: SerializationException) {
                        onFetchFailed(key, e)
                    } catch (e: NoSuchElementException) {
                        onFetchFailed(key, e)
                    } catch (e: NumberFormatException) {
                        onFetchFailed(key, e)
                    }
                }
            }
        }

        val fetched = attempt.await()

        if (fetched == null) {
            // a failure must never stay in the cache - it would turn one unreachable moment into
            // a permanently wrong widget which only a manual refresh could ever clear.
            // only this exact attempt is dropped, a newer one may already be in flight
            cache.remove(key, attempt)
            recordFailure(key)
        } else {
            failures.remove(key)
        }

        return fetched
    }

    private fun onFetchFailed(key: String, e: Exception): Nothing? {
        logger.debug("market price fetch failed: $key")
        Tracker.error(e)
        return null
    }

    override suspend fun clearCache() {
        cache.clear()
        historyCache.clear()
        // an explicit refresh means "try right now", so the backoff goes with it
        failures.clear()
        _refreshFlow.emit(Unit)
    }

    /**
     * Whether [key] failed recently enough that it is not worth asking again yet.
     *
     * Without this a dropped connection would be retried on every widget update and every
     * database change, which is the sort of burst that earns a rate limit.
     */
    private fun isBackingOff(key: String): Boolean {
        val failure = failures[key] ?: return false

        return timeProvider.currentTimeMillis() - failure.at < backoffMillis(failure.count)
    }

    private fun recordFailure(key: String) {
        failures.compute(key) { _, previous ->
            Failure(
                count = (previous?.count ?: 0) + 1,
                at = timeProvider.currentTimeMillis(),
            )
        }
    }

    /**
     * Doubles per consecutive failure, capped well below the widget update period so a background
     * update always ends up retrying and the data heals itself without anyone tapping anything.
     */
    private fun backoffMillis(failures: Int): Long {
        val doublings = (failures - 1).coerceIn(0, MAX_BACKOFF_DOUBLINGS)

        return (INITIAL_BACKOFF_MILLIS shl doublings).coerceAtMost(MAX_BACKOFF_MILLIS)
    }

    private data class Failure(

        /** How many times in a row the symbol failed. */
        val count: Int,

        /** When it last did. */
        val at: Long,
    )

    companion object {

        internal const val INITIAL_BACKOFF_MILLIS = 30_000L

        /** Comfortably under the widget's 30 minute update period. */
        internal const val MAX_BACKOFF_MILLIS = 10 * 60_000L

        /** Only guards the shift from overflowing, [MAX_BACKOFF_MILLIS] is the real limit. */
        private const val MAX_BACKOFF_DOUBLINGS = 10

        private const val MILLIS_PER_SECOND = 1000L

    }

}
