package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MarketFormatters
import com.example.data.MarketRange
import com.example.data.PricePoint
import com.example.data.StockQuote
import com.example.ui.theme.AmountDisplayStyle
import com.example.ui.theme.AmountSmallStyle
import com.example.ui.theme.LedgerlyThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockDetailSheet(
    quote: StockQuote,
    selectedRange: MarketRange,
    onSelectRange: (MarketRange) -> Unit,
    onRecordTrade: (StockQuote) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tokens = LedgerlyThemeTokens.colors
    val trendColor = if (quote.positive) tokens.income else tokens.expense
    val trendContainer = if (quote.positive) tokens.incomeContainer else tokens.expenseContainer

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Ticker & Price Header
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = quote.symbol,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = "${quote.exchangeName} • ${quote.currency}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(
                    text = quote.companyName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = MarketFormatters.formatPrice(quote.price, quote.currency),
                        style = AmountDisplayStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = trendContainer,
                    ) {
                        Text(
                            text = "${MarketFormatters.formatSignedChange(quote.changeAmount, quote.currency)} (${MarketFormatters.formatSignedPercent(quote.changePercent)})",
                            style = AmountSmallStyle,
                            color = trendColor,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Full-width Interactive Area Chart
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val periodHigh = quote.pricePoints.maxOfOrNull { it.price }
                    val periodLow = quote.pricePoints.minOfOrNull { it.price }
                    if (periodHigh != null && periodLow != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${selectedRange.label} High ${MarketFormatters.formatPrice(periodHigh, quote.currency)}",
                                style = AmountSmallStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Low ${MarketFormatters.formatPrice(periodLow, quote.currency)}",
                                style = AmountSmallStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    StockDetailChart(
                        points = quote.pricePoints,
                        baselinePrice = quote.referenceClose,
                        lineColor = trendColor,
                        baselineColor = MaterialTheme.colorScheme.outline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(168.dp),
                    )
                }
            }

            // Range Switcher
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MarketRange.entries, key = { it.name }) { range ->
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { onSelectRange(range) },
                        label = { Text(range.label) },
                        modifier = Modifier.testTag("detail_range_${range.label.lowercase()}"),
                    )
                }
            }

            // Key Statistics Grid
            Text(
                text = "Key Market Stats",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatTile(
                        label = "Prev Close",
                        value = MarketFormatters.formatPrice(quote.referenceClose, quote.currency),
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "Volume",
                        value = MarketFormatters.formatVolume(quote.volume),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatTile(
                        label = "Day High",
                        value = quote.dayHigh?.let { MarketFormatters.formatPrice(it, quote.currency) } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "Day Low",
                        value = quote.dayLow?.let { MarketFormatters.formatPrice(it, quote.currency) } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatTile(
                        label = "52W High",
                        value = quote.fiftyTwoWeekHigh?.let { MarketFormatters.formatPrice(it, quote.currency) } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "52W Low",
                        value = quote.fiftyTwoWeekLow?.let { MarketFormatters.formatPrice(it, quote.currency) } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Button(
                onClick = { onRecordTrade(quote) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("log_stock_transaction_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Record ${quote.symbol} Trade in Ledger")
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = AmountSmallStyle,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun StockDetailChart(
    points: List<PricePoint>,
    baselinePrice: Double,
    lineColor: Color,
    baselineColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (points.size < 2 || size.width <= 0f || size.height <= 0f) return@Canvas
        val minP = minOf(points.minOf { it.price }, baselinePrice)
        val maxP = maxOf(points.maxOf { it.price }, baselinePrice)
        val span = (maxP - minP).takeIf { it > 0.0 } ?: 1.0
        val padY = size.height * 0.1f
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
        val stepX = size.width / (points.size - 1).coerceAtLeast(1)

        // Dashed baseline reference line
        val baseNorm = ((baselinePrice - minP) / span).toFloat().coerceIn(0f, 1f)
        val baseY = size.height - padY - (baseNorm * usableH)
        drawLine(
            color = baselineColor.copy(alpha = 0.65f),
            start = Offset(0f, baseY),
            end = Offset(size.width, baseY),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f),
        )

        val linePath = Path()
        val fillPath = Path()

        points.forEachIndexed { index, pt ->
            val x = index * stepX
            val norm = ((pt.price - minP) / span).toFloat()
            val y = size.height - padY - (norm * usableH)
            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (index == points.lastIndex) {
                fillPath.lineTo(x, size.height)
                fillPath.close()
            }
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    lineColor.copy(alpha = 0.25f),
                    lineColor.copy(alpha = 0.0f),
                )
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(
                width = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )

        val lastNorm = ((points.last().price - minP) / span).toFloat()
        val lastY = size.height - padY - (lastNorm * usableH)
        drawCircle(
            color = lineColor.copy(alpha = 0.25f),
            radius = 7.dp.toPx(),
            center = Offset(size.width, lastY),
        )
        drawCircle(
            color = lineColor,
            radius = 3.5.dp.toPx(),
            center = Offset(size.width, lastY),
        )
    }
}
