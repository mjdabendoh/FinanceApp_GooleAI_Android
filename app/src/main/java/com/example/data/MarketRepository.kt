package com.example.data

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

enum class MarketRange(
    val label: String,
    val apiRange: String,
    val apiInterval: String,
) {
    ONE_DAY("1D", "1d", "5m"),
    FIVE_DAYS("5D", "5d", "30m"),
    ONE_MONTH("1M", "1mo", "1d"),
    THREE_MONTHS("3M", "3mo", "1d"),
    ONE_YEAR("1Y", "1y", "1wk"),
}

data class PricePoint(
    val epochSeconds: Long,
    val price: Double,
)

data class StockQuote(
    val symbol: String,
    val companyName: String,
    val exchangeName: String,
    val currency: String,
    val price: Double,
    val referenceClose: Double,
    val changeAmount: Double,
    val changePercent: Double,
    val dayHigh: Double?,
    val dayLow: Double?,
    val fiftyTwoWeekHigh: Double?,
    val fiftyTwoWeekLow: Double?,
    val volume: Long?,
    val marketTimeEpochSeconds: Long?,
    val pricePoints: List<PricePoint>,
    val range: MarketRange,
) {
    val positive: Boolean get() = changeAmount >= 0.0
}

class MarketRepository(
    private val primaryApi: YahooFinanceApi = createApi(PRIMARY_BASE_URL),
    private val backupApi: YahooFinanceApi = createApi(BACKUP_BASE_URL),
) {
    suspend fun fetchTrackedShares(range: MarketRange): Result<List<StockQuote>> =
        withContext(Dispatchers.IO) {
            try {
                val results = coroutineScope {
                    TRACKED_SYMBOLS.map { symbol ->
                        async { fetchSingleShareInternal(symbol, range) }
                    }.awaitAll()
                }
                val quotes = results.mapNotNull { it.getOrNull() }
                if (quotes.isEmpty()) {
                    val firstErr = results.firstNotNullOfOrNull { it.exceptionOrNull() }
                    Result.failure(firstErr ?: IllegalStateException("Unable to load market data from Yahoo Finance."))
                } else {
                    Result.success(quotes)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchShare(symbol: String, range: MarketRange): Result<StockQuote> =
        withContext(Dispatchers.IO) {
            fetchSingleShareInternal(symbol, range)
        }

    private suspend fun fetchSingleShareInternal(
        symbol: String,
        range: MarketRange,
    ): Result<StockQuote> {
        return try {
            val response = try {
                primaryApi.getChart(
                    symbol = symbol,
                    range = range.apiRange,
                    interval = range.apiInterval,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                backupApi.getChart(
                    symbol = symbol,
                    range = range.apiRange,
                    interval = range.apiInterval,
                )
            }

            val body = response.chart
            val chartError = body?.error
            if (chartError != null) {
                return Result.failure(
                    IllegalStateException(chartError.description ?: chartError.code ?: "Yahoo Finance error")
                )
            }
            val result = body?.result?.firstOrNull()
                ?: return Result.failure(IllegalStateException("No market data returned for $symbol"))
            val meta = result.meta
                ?: return Result.failure(IllegalStateException("Missing quote metadata for $symbol"))

            val timestamps = result.timestamp.orEmpty()
            val series = result.indicators?.quote?.firstOrNull()
            val closes = series?.close.orEmpty()
            val points = buildList {
                val count = minOf(timestamps.size, closes.size)
                for (i in 0 until count) {
                    val closePrice = closes[i]
                    if (closePrice != null && closePrice.isFinite()) {
                        add(PricePoint(epochSeconds = timestamps[i], price = closePrice))
                    }
                }
            }

            val currentPrice = meta.regularMarketPrice
                ?: points.lastOrNull()?.price
                ?: return Result.failure(IllegalStateException("Missing price for $symbol"))

            val baseline = when (range) {
                MarketRange.ONE_DAY -> meta.chartPreviousClose ?: meta.previousClose ?: points.firstOrNull()?.price ?: currentPrice
                else -> meta.chartPreviousClose ?: points.firstOrNull()?.price ?: currentPrice
            }

            val changeAmount = currentPrice - baseline
            val changePercent = if (baseline > 0.0) (changeAmount / baseline) * 100.0 else 0.0

            val resolvedSymbol = meta.symbol?.uppercase(Locale.US) ?: symbol
            val companyName = meta.shortName?.takeIf { it.isNotBlank() }
                ?: meta.longName?.takeIf { it.isNotBlank() }
                ?: DEFAULT_COMPANY_NAMES[resolvedSymbol]
                ?: resolvedSymbol

            val exchangeLabel = when (meta.exchangeName?.uppercase(Locale.US)) {
                "NMS", "NGM", "NCM" -> "NASDAQ"
                "NYQ" -> "NYSE"
                null, "" -> "NASDAQ"
                else -> meta.exchangeName
            }

            val computedHigh = meta.regularMarketDayHigh ?: series?.high?.filterNotNull()?.maxOrNull()
            val computedLow = meta.regularMarketDayLow ?: series?.low?.filterNotNull()?.minOrNull()

            Result.success(
                StockQuote(
                    symbol = resolvedSymbol,
                    companyName = companyName,
                    exchangeName = exchangeLabel,
                    currency = meta.currency ?: "USD",
                    price = currentPrice,
                    referenceClose = baseline,
                    changeAmount = changeAmount,
                    changePercent = changePercent,
                    dayHigh = computedHigh,
                    dayLow = computedLow,
                    fiftyTwoWeekHigh = meta.fiftyTwoWeekHigh,
                    fiftyTwoWeekLow = meta.fiftyTwoWeekLow,
                    volume = meta.regularMarketVolume ?: series?.volume?.filterNotNull()?.lastOrNull(),
                    marketTimeEpochSeconds = meta.regularMarketTime,
                    pricePoints = points,
                    range = range,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private const val PRIMARY_BASE_URL = "https://query1.finance.yahoo.com/"
        private const val BACKUP_BASE_URL = "https://query2.finance.yahoo.com/"

        val TRACKED_SYMBOLS = listOf("AAPL", "MSFT", "NVDA", "GOOGL")

        private val DEFAULT_COMPANY_NAMES = mapOf(
            "AAPL" to "Apple Inc.",
            "MSFT" to "Microsoft Corp.",
            "NVDA" to "NVIDIA Corp.",
            "GOOGL" to "Alphabet Inc.",
        )

        private fun createApi(baseUrl: String): YahooFinanceApi {
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header(
                            "User-Agent",
                            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                        )
                        .header("Accept", "application/json")
                        .build()
                    chain.proceed(request)
                }
                .build()

            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(YahooFinanceApi::class.java)
        }
    }
}

object MarketFormatters {
    fun formatPrice(price: Double, currencyCode: String = "USD"): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale.US)
        try {
            formatter.currency = Currency.getInstance(currencyCode)
        } catch (_: Exception) {
            formatter.currency = Currency.getInstance("USD")
        }
        return formatter.format(price)
    }

    fun formatSignedChange(amount: Double, currencyCode: String = "USD"): String {
        val absFormatted = formatPrice(abs(amount), currencyCode)
        return if (amount >= 0.0) "+$absFormatted" else "-$absFormatted"
    }

    fun formatSignedPercent(percent: Double): String {
        val sign = if (percent >= 0.0) "+" else "-"
        return String.format(Locale.US, "%s%.2f%%", sign, abs(percent))
    }

    fun formatVolume(volume: Long?): String {
        if (volume == null || volume <= 0L) return "—"
        return when {
            volume >= 1_000_000_000L -> String.format(Locale.US, "%.2fB", volume / 1_000_000_000.0)
            volume >= 1_000_000L -> String.format(Locale.US, "%.2fM", volume / 1_000_000.0)
            volume >= 1_000L -> String.format(Locale.US, "%.1fK", volume / 1_000.0)
            else -> volume.toString()
        }
    }
}
