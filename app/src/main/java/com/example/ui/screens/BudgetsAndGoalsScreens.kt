package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CategoryBudget
import com.example.data.FinanceFormatters
import com.example.data.SavingsGoal
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.categoryIcon
import com.example.ui.components.goalIcon
import com.example.ui.theme.AmountDisplayStyle
import com.example.ui.theme.AmountMediumStyle
import com.example.ui.theme.AmountSmallStyle
import com.example.ui.theme.LedgerlyThemeTokens
import com.example.viewmodel.BudgetProgressItem
import com.example.viewmodel.FinanceDashboardData
import kotlin.math.roundToInt

@Composable
fun BudgetsScreen(
    data: FinanceDashboardData,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddBudget: () -> Unit,
    onEditBudget: (CategoryBudget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LedgerlyThemeTokens.colors
    val remainingCents = (data.totalBudgetLimitCents - data.totalBudgetSpentCents).coerceAtLeast(0L)
    val daysLeft = FinanceFormatters.remainingDaysInMonth(data.selectedMonthKey)
    val dailyAllowanceCents = if (daysLeft > 0) remainingCents / daysLeft else 0L
    val overallRatio = if (data.totalBudgetLimitCents > 0L) {
        (data.totalBudgetSpentCents.toFloat() / data.totalBudgetLimitCents.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedOverall by animateFloatAsState(
        targetValue = overallRatio,
        animationSpec = tween(550),
        label = "overall_budget_progress",
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "budgets_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.label_monthly_budgets),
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

        // Overall Utilization Card
        item(key = "budget_overview_card") {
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
                        Column {
                            Text(
                                text = "Budgeted Spending",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = FinanceFormatters.formatCents(data.totalBudgetSpentCents, data.currencyCode),
                                style = AmountDisplayStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (data.totalBudgetLimitCents > 0L) {
                            val over = data.totalBudgetSpentCents > data.totalBudgetLimitCents
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (over) tokens.expenseContainer else tokens.incomeContainer,
                            ) {
                                Text(
                                    text = if (over) {
                                        "Over by ${FinanceFormatters.formatCompactCents(data.totalBudgetSpentCents - data.totalBudgetLimitCents, data.currencyCode)}"
                                    } else {
                                        "${FinanceFormatters.formatCompactCents(dailyAllowanceCents, data.currencyCode)}/day left"
                                    },
                                    style = AmountSmallStyle,
                                    color = if (over) tokens.expense else tokens.income,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    val barColor = when {
                        data.totalBudgetLimitCents <= 0L -> MaterialTheme.colorScheme.primary
                        data.totalBudgetSpentCents >= data.totalBudgetLimitCents -> tokens.expense
                        overallRatio >= 0.78f -> tokens.gold
                        else -> tokens.income
                    }
                    LinearProgressIndicator(
                        progress = { animatedOverall },
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Limit: ${FinanceFormatters.formatCents(data.totalBudgetLimitCents, data.currencyCode)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$daysLeft day${if (daysLeft == 1) "" else "s"} remaining",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    FilledTonalButton(
                        onClick = onAddBudget,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_budget_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.action_set_budget))
                    }
                }
            }
        }

        if (data.budgets.isEmpty()) {
            item(key = "budgets_empty") {
                EmptyStateCard(
                    icon = Icons.Rounded.PieChart,
                    title = "No category budgets yet",
                    subtitle = "Set monthly limits for dining, groceries, housing, or shopping to get real-time progress alerts.",
                    actionLabel = stringResource(R.string.action_set_budget),
                    actionTestTag = "empty_set_budget_button",
                    onAction = onAddBudget,
                )
            }
        } else {
            items(data.budgets, key = { it.budget.id }) { item ->
                BudgetCategoryCard(
                    item = item,
                    currencyCode = data.currencyCode,
                    onClick = { onEditBudget(item.budget) },
                )
            }
        }
    }
}

@Composable
private fun BudgetCategoryCard(
    item: BudgetProgressItem,
    currencyCode: String,
    onClick: () -> Unit,
) {
    val tokens = LedgerlyThemeTokens.colors
    val accent = Color(item.category.accentHex)
    val animatedRatio by animateFloatAsState(
        targetValue = item.ratio.coerceIn(0f, 1f),
        animationSpec = tween(500),
        label = "budget_ratio_${item.budget.id}",
    )
    val statusColor = when {
        item.ratio >= 1f -> tokens.expense
        item.ratio >= 0.78f -> tokens.gold
        else -> tokens.income
    }
    val statusContainer = when {
        item.ratio >= 1f -> tokens.expenseContainer
        item.ratio >= 0.78f -> tokens.goldContainer
        else -> tokens.incomeContainer
    }
    val pct = (item.ratio * 100f).roundToInt()

    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("budget_card_${item.category.name.lowercase()}"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = categoryIcon(item.category),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.category.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val remaining = item.limitCents - item.spentCents
                    Text(
                        text = if (remaining >= 0L) {
                            "${FinanceFormatters.formatCents(remaining, currencyCode)} remaining"
                        } else {
                            "${FinanceFormatters.formatCents(-remaining, currencyCode)} over limit"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (remaining < 0L) tokens.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusContainer,
                ) {
                    Text(
                        text = "$pct%",
                        style = AmountSmallStyle,
                        color = statusColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { animatedRatio },
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = FinanceFormatters.formatCents(item.spentCents, currencyCode),
                    style = AmountSmallStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = FinanceFormatters.formatCents(item.limitCents, currencyCode),
                    style = AmountSmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun GoalsScreen(
    data: FinanceDashboardData,
    onAddGoal: () -> Unit,
    onEditGoal: (SavingsGoal) -> Unit,
    onQuickDeposit: (SavingsGoal, Long) -> Unit,
    onCustomDeposit: (SavingsGoal) -> Unit,
    modifier: Modifier = Modifier,
) {
    val overallGoalProgress = if (data.totalTargetGoalsCents > 0L) {
        (data.totalSavedGoalsCents.toFloat() / data.totalTargetGoalsCents.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "goals_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.label_savings_goals),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Button(
                    onClick = onAddGoal,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("add_goal_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.action_new_goal))
                }
            }
        }

        // Scenic Savings Hero Banner
        item(key = "goals_hero_banner") {
            val tokens = LedgerlyThemeTokens.colors
            Surface(
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_savings_banner_1797727475793),
                        contentDescription = stringResource(R.string.cd_savings_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        tokens.bannerScrimTop,
                                        tokens.bannerScrimBottom,
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "TOTAL SAVED ACROSS GOALS",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.onHeroMuted,
                        )
                        Column {
                            Text(
                                text = FinanceFormatters.formatCents(data.totalSavedGoalsCents, data.currencyCode),
                                style = AmountDisplayStyle,
                                color = tokens.onHero,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { overallGoalProgress },
                                color = tokens.bannerAccent,
                                trackColor = tokens.onHero.copy(alpha = 0.24f),
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Target: ${FinanceFormatters.formatCents(data.totalTargetGoalsCents, data.currencyCode)} (${(overallGoalProgress * 100).roundToInt()}%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.onHeroMuted,
                            )
                        }
                    }
                }
            }
        }

        if (data.goals.isEmpty()) {
            item(key = "goals_empty") {
                EmptyStateCard(
                    icon = Icons.Rounded.Savings,
                    title = "Start a savings vault",
                    subtitle = "Create dedicated goals for an emergency fund, travel, a home down payment, or future milestones.",
                    actionLabel = stringResource(R.string.action_new_goal),
                    actionTestTag = "empty_new_goal_button",
                    onAction = onAddGoal,
                )
            }
        } else {
            items(data.goals, key = { it.id }) { goal ->
                SavingsGoalCard(
                    goal = goal,
                    currencyCode = data.currencyCode,
                    onEdit = { onEditGoal(goal) },
                    onQuickDeposit = { delta -> onQuickDeposit(goal, delta) },
                    onCustomDeposit = { onCustomDeposit(goal) },
                )
            }
        }
    }
}

@Composable
private fun SavingsGoalCard(
    goal: SavingsGoal,
    currencyCode: String,
    onEdit: () -> Unit,
    onQuickDeposit: (Long) -> Unit,
    onCustomDeposit: () -> Unit,
) {
    val tokens = LedgerlyThemeTokens.colors
    val progress by animateFloatAsState(
        targetValue = goal.progressFraction(),
        animationSpec = tween(500),
        label = "goal_progress_${goal.id}",
    )
    val reached = goal.savedCents >= goal.targetCents && goal.targetCents > 0L

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("goal_card_${goal.id}"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(tokens.goldContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = goalIcon(goal.resolvedIcon()),
                        contentDescription = null,
                        tint = tokens.gold,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = goal.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (reached) {
                            "Goal reached"
                        } else {
                            "${FinanceFormatters.formatCents((goal.targetCents - goal.savedCents).coerceAtLeast(0L), currencyCode)} to go"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (reached) tokens.income else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_goal_${goal.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit ${goal.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = FinanceFormatters.formatCents(goal.savedCents, currencyCode),
                    style = AmountMediumStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "of ${FinanceFormatters.formatCents(goal.targetCents, currencyCode)} (${(goal.progressFraction() * 100).roundToInt()}%)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = if (reached) tokens.income else tokens.gold,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = { onQuickDeposit(2500L) },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("deposit_25_${goal.id}"),
                ) {
                    Text(text = "+25", style = AmountSmallStyle)
                }
                FilledTonalButton(
                    onClick = { onQuickDeposit(10000L) },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("deposit_100_${goal.id}"),
                ) {
                    Text(text = "+100", style = AmountSmallStyle)
                }
                OutlinedButton(
                    onClick = onCustomDeposit,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("deposit_custom_${goal.id}"),
                ) {
                    Text(text = "Custom", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
