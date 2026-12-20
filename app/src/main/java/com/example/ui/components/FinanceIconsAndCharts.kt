package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountType
import com.example.data.FinanceCategory
import com.example.data.FinanceFormatters
import com.example.data.FinanceTransaction
import com.example.data.GoalIconType
import com.example.data.TransactionType
import com.example.ui.theme.AmountMediumStyle
import com.example.ui.theme.AmountSmallStyle
import com.example.ui.theme.LedgerlyThemeTokens
import com.example.viewmodel.CategorySpending

val AccountSwatchHexes = listOf(
    "#0B4F3E",
    "#1A7A5E",
    "#275B7A",
    "#A67322",
    "#9C3D3D",
    "#4B5563",
)

fun parseAccountColor(hex: String, fallback: Color): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

fun categoryIcon(category: FinanceCategory): ImageVector = when (category) {
    FinanceCategory.HOUSING -> Icons.Rounded.Home
    FinanceCategory.FOOD -> Icons.Rounded.Restaurant
    FinanceCategory.TRANSPORT -> Icons.Rounded.DirectionsCar
    FinanceCategory.UTILITIES -> Icons.Rounded.ElectricBolt
    FinanceCategory.HEALTH -> Icons.Rounded.HealthAndSafety
    FinanceCategory.SHOPPING -> Icons.Rounded.ShoppingBag
    FinanceCategory.ENTERTAINMENT -> Icons.Rounded.Movie
    FinanceCategory.EDUCATION -> Icons.Rounded.School
    FinanceCategory.TRAVEL -> Icons.Rounded.Flight
    FinanceCategory.SAVINGS -> Icons.Rounded.Savings
    FinanceCategory.SALARY -> Icons.Rounded.Work
    FinanceCategory.FREELANCE -> Icons.Rounded.LaptopMac
    FinanceCategory.INVESTMENTS -> Icons.AutoMirrored.Rounded.TrendingUp
    FinanceCategory.GIFT -> Icons.Rounded.CardGiftcard
    FinanceCategory.OTHER -> Icons.Rounded.ReceiptLong
}

fun accountTypeIcon(type: AccountType): ImageVector = when (type) {
    AccountType.CHECKING -> Icons.Rounded.AccountBalance
    AccountType.SAVINGS -> Icons.Rounded.Savings
    AccountType.CREDIT -> Icons.Rounded.CreditCard
    AccountType.CASH -> Icons.Rounded.Payments
    AccountType.INVESTMENT -> Icons.AutoMirrored.Rounded.TrendingUp
}

fun goalIcon(type: GoalIconType): ImageVector = when (type) {
    GoalIconType.EMERGENCY -> Icons.Rounded.Shield
    GoalIconType.TRAVEL -> Icons.Rounded.Flight
    GoalIconType.HOME -> Icons.Rounded.Home
    GoalIconType.CAR -> Icons.Rounded.DirectionsCar
    GoalIconType.EDUCATION -> Icons.Rounded.School
    GoalIconType.TECH -> Icons.Rounded.Computer
    GoalIconType.RETIREMENT -> Icons.Rounded.Spa
    GoalIconType.OTHER -> Icons.Rounded.AccountBalanceWallet
}

@Composable
fun MonthSelectorBar(
    monthKey: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            IconButton(
                onClick = onPreviousMonth,
                modifier = Modifier.testTag("previous_month_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_previous_month),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = FinanceFormatters.formatMonthLabel(monthKey),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            IconButton(
                onClick = onNextMonth,
                modifier = Modifier.testTag("next_month_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.cd_next_month),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun SpendingDonutChart(
    items: List<CategorySpending>,
    totalExpenseCents: Long,
    currencyCode: String,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val animatedProgress by animateFloatAsState(
        targetValue = if (items.isEmpty()) 0f else 1f,
        animationSpec = tween(durationMillis = 650),
        label = "donut_progress",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(144.dp),
        ) {
            Canvas(modifier = Modifier.size(144.dp)) {
                val strokeWidth = 18.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )

                var startAngle = -90f
                items.take(6).forEach { slice ->
                    val rawSweep = (slice.shareFraction * 360f) * animatedProgress
                    val gap = if (items.size > 1) 4f else 0f
                    val sweep = (rawSweep - gap).coerceAtLeast(1.5f)
                    drawArc(
                        color = Color(slice.category.accentHex),
                        startAngle = startAngle + gap / 2f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                    startAngle += rawSweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Spent",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = FinanceFormatters.formatCompactCents(totalExpenseCents, currencyCode),
                    style = AmountMediumStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items.take(4).forEach { slice ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(slice.category.accentHex)),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = slice.category.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${(slice.shareFraction * 100).toInt()}%",
                        style = AmountSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (items.size > 4) {
                Text(
                    text = "+${items.size - 4} more categories",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    transaction: FinanceTransaction,
    currencyCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LedgerlyThemeTokens.colors
    val category = transaction.resolvedCategory()
    val isIncome = transaction.resolvedType() == TransactionType.INCOME
    val signedCents = if (isIncome) transaction.amountCents else -transaction.amountCents
    val amountColor = if (isIncome) tokens.income else MaterialTheme.colorScheme.onSurface
    val accentColor = Color(category.accentHex)

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("transaction_item_${transaction.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = categoryIcon(category),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                val subtitle = buildString {
                    append(category.label)
                    if (transaction.accountName.isNotBlank()) {
                        append(" • ")
                        append(transaction.accountName)
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!transaction.note.isNullOrBlank()) {
                    Text(
                        text = transaction.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FinanceFormatters.formatCents(
                        cents = signedCents,
                        currencyCode = currencyCode,
                        showPlusSign = isIncome,
                    ),
                    style = AmountMediumStyle,
                    color = amountColor,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = FinanceFormatters.formatDayHeader(transaction.occurredAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    actionTestTag: String = "empty_state_action",
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag(actionTestTag),
                ) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}
