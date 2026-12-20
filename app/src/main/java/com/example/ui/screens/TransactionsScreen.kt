package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FinanceCategory
import com.example.data.FinanceFormatters
import com.example.data.FinanceTransaction
import com.example.data.TransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.TransactionRowCard
import com.example.ui.components.categoryIcon
import com.example.ui.theme.AmountSmallStyle
import com.example.ui.theme.LedgerlyThemeTokens
import com.example.viewmodel.FinanceDashboardData
import com.example.viewmodel.TransactionFilter

@Composable
fun TransactionsScreen(
    data: FinanceDashboardData,
    searchQuery: String,
    selectedFilter: TransactionFilter,
    selectedCategory: FinanceCategory?,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (TransactionFilter) -> Unit,
    onCategoryChange: (FinanceCategory?) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddTransaction: () -> Unit,
    onEditTransaction: (FinanceTransaction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val grouped = remember(data.filteredTransactions) {
        data.filteredTransactions.groupBy { FinanceFormatters.formatDayHeader(it.occurredAtMillis) }
    }
    val filteredInflow = remember(data.filteredTransactions) {
        data.filteredTransactions
            .filter { it.resolvedType() == TransactionType.INCOME }
            .sumOf { it.amountCents }
    }
    val filteredOutflow = remember(data.filteredTransactions) {
        data.filteredTransactions
            .filter { it.resolvedType() == TransactionType.EXPENSE }
            .sumOf { it.amountCents }
    }
    val tokens = LedgerlyThemeTokens.colors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "ledger_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.nav_transactions),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                MonthSelectorBar(
                    monthKey = data.selectedMonthKey,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                )
            }
        }

        // Search Bar
        item(key = "search_bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.label_search_transactions),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.testTag("clear_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transaction_search_input"),
            )
        }

        // Type Filter Chips
        item(key = "type_chips") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TransactionFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(text = filter.label) },
                        modifier = Modifier.testTag("tx_filter_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        // Category Filter Chips
        item(key = "category_chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "cat_all") {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onCategoryChange(null) },
                        label = { Text("All Categories") },
                        modifier = Modifier.testTag("cat_filter_all"),
                    )
                }
                items(FinanceCategory.entries, key = { it.name }) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            onCategoryChange(if (selectedCategory == category) null else category)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = categoryIcon(category),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(category.label) },
                        modifier = Modifier.testTag("cat_filter_${category.name.lowercase()}"),
                    )
                }
            }
        }

        // Summary Strip
        item(key = "summary_strip") {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SummaryMetric(
                        label = "Inflow",
                        value = FinanceFormatters.formatCompactCents(filteredInflow, data.currencyCode),
                        color = tokens.income,
                    )
                    SummaryMetric(
                        label = "Outflow",
                        value = FinanceFormatters.formatCompactCents(filteredOutflow, data.currencyCode),
                        color = tokens.expense,
                    )
                    val net = filteredInflow - filteredOutflow
                    SummaryMetric(
                        label = "Net",
                        value = FinanceFormatters.formatCompactCents(net, data.currencyCode),
                        color = if (net >= 0L) MaterialTheme.colorScheme.primary else tokens.expense,
                    )
                }
            }
        }

        if (grouped.isEmpty()) {
            item(key = "tx_empty") {
                Spacer(modifier = Modifier.height(8.dp))
                val hasActiveFilters = searchQuery.isNotBlank() || selectedFilter != TransactionFilter.ALL || selectedCategory != null
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = if (hasActiveFilters) "No matching entries" else "Your ledger is clear",
                    subtitle = if (hasActiveFilters) {
                        "Try adjusting your search or clearing the category filter to view all entries for this month."
                    } else {
                        "Log expenses and income to build a searchable timeline of your financial life."
                    },
                    actionLabel = if (hasActiveFilters) "Clear Filters" else stringResource(R.string.action_add_transaction),
                    actionTestTag = if (hasActiveFilters) "clear_filters_button" else "ledger_empty_add_tx",
                    onAction = {
                        if (hasActiveFilters) {
                            onSearchQueryChange("")
                            onFilterChange(TransactionFilter.ALL)
                            onCategoryChange(null)
                        } else {
                            onAddTransaction()
                        }
                    },
                )
            }
        } else {
            grouped.forEach { (dayHeader, entries) ->
                item(key = "day_header_$dayHeader") {
                    Text(
                        text = dayHeader,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                    )
                }
                items(entries, key = { it.id }) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        currencyCode = data.currencyCode,
                        onClick = { onEditTransaction(tx) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = AmountSmallStyle,
            color = color,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
