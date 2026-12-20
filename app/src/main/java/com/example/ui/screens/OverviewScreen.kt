package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinanceFormatters
import com.example.data.FinanceTransaction
import com.example.data.FinancialAccount
import com.example.data.StockQuote
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.SpendingDonutChart
import com.example.ui.components.TransactionRowCard
import com.example.ui.components.accountTypeIcon
import com.example.ui.components.parseAccountColor
import com.example.ui.theme.AmountDisplayStyle
import com.example.ui.theme.AmountMediumStyle
import com.example.ui.theme.AmountSmallStyle
import com.example.ui.theme.LedgerlyThemeTokens
import com.example.viewmodel.FinanceDashboardData
import com.example.viewmodel.MarketUiState

@Composable
fun OverviewScreen(
    data: FinanceDashboardData,
    displayName: String,
    marketState: MarketUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenProfile: () -> Unit,
    onAddAccount: () -> Unit,
    onEditAccount: (FinancialAccount) -> Unit,
    onAddTransaction: () -> Unit,
    onEditTransaction: (FinanceTransaction) -> Unit,
    onSeeAllTransactions: () -> Unit,
    onSeeAllMarkets: () -> Unit,
    onSelectStock: (StockQuote) -> Unit,
    onRetryMarkets: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstName = displayName.trim().substringBefore(" ").ifBlank { "there" }
    val initials = displayName
        .trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "L" }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Greeting Header + Profile Avatar
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome back, $firstName",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${data.accounts.size} account${if (data.accounts.size == 1) "" else "s"} synced",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Surface(
                    onClick = onOpenProfile,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("profile_settings_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Month Switcher
        item(key = "month_switcher") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonthSelectorBar(
                    monthKey = data.selectedMonthKey,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                )
                val netPositive = data.monthlyNetCents >= 0L
                val tokens = LedgerlyThemeTokens.colors
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (netPositive) tokens.incomeContainer else tokens.expenseContainer,
                ) {
                    Text(
                        text = "Net ${FinanceFormatters.formatCents(data.monthlyNetCents, data.currencyCode, showPlusSign = true)}",
                        style = AmountSmallStyle,
                        color = if (netPositive) tokens.income else tokens.expense,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Hero Net Worth Card
        item(key = "hero_net_worth") {
            NetWorthHeroCard(
                totalNetWorthCents = data.totalNetWorthCents,
                monthlyIncomeCents = data.monthlyIncomeCents,
                monthlyExpenseCents = data.monthlyExpenseCents,
                currencyCode = data.currencyCode,
            )
        }

        // Accounts Carousel
        item(key = "accounts_section") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.label_accounts),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    TextButton(
                        onClick = onAddAccount,
                        modifier = Modifier.testTag("add_account_text_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.action_add_account))
                    }
                }

                if (data.accounts.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = "Add your first account",
                        subtitle = "Track checking, savings, cards, or cash wallets so every transaction updates your net worth automatically.",
                        actionLabel = stringResource(R.string.action_add_account),
                        actionTestTag = "empty_add_account_button",
                        onAction = onAddAccount,
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(data.accounts, key = { it.id }) { account ->
                            AccountCardItem(
                                account = account,
                                currencyCode = data.currencyCode,
                                onClick = { onEditAccount(account) },
                            )
                        }
                        item(key = "add_account_tile") {
                            Surface(
                                onClick = onAddAccount,
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .width(140.dp)
                                    .height(126.dp)
                                    .testTag("add_account_card"),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(14.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = stringResource(R.string.action_add_account),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "New Account",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Yahoo Finance Watchlist Strip
        item(key = "watchlist_preview") {
            WatchlistPreviewSection(
                marketState = marketState,
                onSeeAllMarkets = onSeeAllMarkets,
                onSelectStock = onSelectStock,
                onRetry = onRetryMarkets,
            )
        }

        // Spending Breakdown Donut Card
        item(key = "spending_breakdown") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.label_spending_breakdown),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Icon(
                            imageVector = Icons.Rounded.PieChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    if (data.spendingByCategory.isEmpty()) {
                        Text(
                            text = "No expenses logged for ${FinanceFormatters.formatMonthLabel(data.selectedMonthKey)} yet. Tap + to record spending.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        SpendingDonutChart(
                            items = data.spendingByCategory,
                            totalExpenseCents = data.monthlyExpenseCents,
                            currencyCode = data.currencyCode,
                        )
                    }
                }
            }
        }

        // Recent Transactions Header
        item(key = "recent_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.label_recent_activity),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (data.allTransactions.isNotEmpty()) {
                    TextButton(
                        onClick = onSeeAllTransactions,
                        modifier = Modifier.testTag("see_all_transactions_button"),
                    ) {
                        Text(text = stringResource(R.string.label_see_all))
                    }
                }
            }
        }

        val recentList = data.monthTransactions.take(5)
        if (recentList.isEmpty()) {
            item(key = "recent_empty") {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No activity this month",
                    subtitle = "Record an expense or paycheck to see your cash flow and spending breakdown update live.",
                    actionLabel = stringResource(R.string.action_add_transaction),
                    actionTestTag = "empty_add_transaction_button",
                    onAction = onAddTransaction,
                )
            }
        } else {
            items(recentList, key = { it.id }) { tx ->
                TransactionRowCard(
                    transaction = tx,
                    currencyCode = data.currencyCode,
                    onClick = { onEditTransaction(tx) },
                )
            }
        }
    }
}

@Composable
private fun NetWorthHeroCard(
    totalNetWorthCents: Long,
    monthlyIncomeCents: Long,
    monthlyExpenseCents: Long,
    currencyCode: String,
) {
    val tokens = LedgerlyThemeTokens.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(
                Brush.linearGradient(
                    colors = listOf(tokens.heroStart, tokens.heroEnd),
                )
            )
            .drawBehind {
                val ringColor = Color.White.copy(alpha = 0.08f)
                drawCircle(
                    color = ringColor,
                    radius = size.minDimension * 0.72f,
                    center = Offset(size.width * 0.94f, size.height * 0.14f),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = size.minDimension * 0.48f,
                    center = Offset(size.width * 0.94f, size.height * 0.14f),
                )
            }
            .padding(22.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.label_net_worth),
                style = MaterialTheme.typography.labelLarge,
                color = tokens.onHeroMuted,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = FinanceFormatters.formatCents(totalNetWorthCents, currencyCode),
                style = AmountDisplayStyle,
                color = tokens.onHero,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("net_worth_amount"),
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HeroCashflowPill(
                    label = stringResource(R.string.label_income),
                    amount = FinanceFormatters.formatCompactCents(monthlyIncomeCents, currencyCode),
                    icon = Icons.Rounded.ArrowDownward,
                    iconTint = tokens.heroIncomeTint,
                    textColor = tokens.onHero,
                    labelColor = tokens.onHeroMuted,
                    modifier = Modifier.weight(1f),
                )
                HeroCashflowPill(
                    label = stringResource(R.string.label_expenses),
                    amount = FinanceFormatters.formatCompactCents(monthlyExpenseCents, currencyCode),
                    icon = Icons.Rounded.ArrowUpward,
                    iconTint = tokens.heroExpenseTint,
                    textColor = tokens.onHero,
                    labelColor = tokens.onHeroMuted,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HeroCashflowPill(
    label: String,
    amount: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    textColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.11f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor,
                )
                Text(
                    text = amount,
                    style = AmountSmallStyle,
                    color = textColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AccountCardItem(
    account: FinancialAccount,
    currencyCode: String,
    onClick: () -> Unit,
) {
    val accent = parseAccountColor(account.colorHex, MaterialTheme.colorScheme.primary)
    val type = account.resolvedType()
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .width(172.dp)
            .height(126.dp)
            .testTag("account_card_${account.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = accountTypeIcon(type),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = type.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column {
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = FinanceFormatters.formatCents(account.balanceCents, currencyCode),
                    style = AmountMediumStyle,
                    color = if (account.balanceCents < 0L) LedgerlyThemeTokens.colors.expense else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
