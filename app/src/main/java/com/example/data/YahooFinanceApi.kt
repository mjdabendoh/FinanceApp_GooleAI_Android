package com.example.data

import androidx.annotation.Keep
import com.squareup.moshi.Json
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface YahooFinanceApi {
    @GET("v8/finance/chart/{symbol}")
    suspend fun getChart(
        @Path("symbol") symbol: String,
        @Query("range") range: String,
        @Query("interval") interval: String,
    ): YahooChartResponse
}

@Keep
data class YahooChartResponse(
    @Json(name = "chart") val chart: YahooChartBody? = null,
)

@Keep
data class YahooChartBody(
    @Json(name = "result") val result: List<YahooChartResult>? = null,
    @Json(name = "error") val error: YahooChartError? = null,
)

@Keep
data class YahooChartError(
    @Json(name = "code") val code: String? = null,
    @Json(name = "description") val description: String? = null,
)

@Keep
data class YahooChartResult(
    @Json(name = "meta") val meta: YahooChartMeta? = null,
    @Json(name = "timestamp") val timestamp: List<Long>? = null,
    @Json(name = "indicators") val indicators: YahooChartIndicators? = null,
)

@Keep
data class YahooChartMeta(
    @Json(name = "currency") val currency: String? = null,
    @Json(name = "symbol") val symbol: String? = null,
    @Json(name = "exchangeName") val exchangeName: String? = null,
    @Json(name = "shortName") val shortName: String? = null,
    @Json(name = "longName") val longName: String? = null,
    @Json(name = "regularMarketPrice") val regularMarketPrice: Double? = null,
    @Json(name = "chartPreviousClose") val chartPreviousClose: Double? = null,
    @Json(name = "previousClose") val previousClose: Double? = null,
    @Json(name = "regularMarketDayHigh") val regularMarketDayHigh: Double? = null,
    @Json(name = "regularMarketDayLow") val regularMarketDayLow: Double? = null,
    @Json(name = "regularMarketVolume") val regularMarketVolume: Long? = null,
    @Json(name = "fiftyTwoWeekHigh") val fiftyTwoWeekHigh: Double? = null,
    @Json(name = "fiftyTwoWeekLow") val fiftyTwoWeekLow: Double? = null,
    @Json(name = "regularMarketTime") val regularMarketTime: Long? = null,
)

@Keep
data class YahooChartIndicators(
    @Json(name = "quote") val quote: List<YahooQuoteSeries>? = null,
)

@Keep
data class YahooQuoteSeries(
    @Json(name = "open") val open: List<Double?>? = null,
    @Json(name = "high") val high: List<Double?>? = null,
    @Json(name = "low") val low: List<Double?>? = null,
    @Json(name = "close") val close: List<Double?>? = null,
    @Json(name = "volume") val volume: List<Long?>? = null,
)
