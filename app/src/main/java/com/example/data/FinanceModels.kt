package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Currency
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class SupportedCurrency(val code: String, val symbol: String, val label: String) {
    USD("USD", "$", "US Dollar"),
    EUR("EUR", "€", "Euro"),
    GBP("GBP", "£", "British Pound"),
    CAD("CAD", "CA$", "Canadian Dollar"),
    AUD("AUD", "A$", "Australian Dollar"),
    JPY("JPY", "¥", "Japanese Yen"),
    CHF("CHF", "CHF", "Swiss Franc"),
    INR("INR", "₹", "Indian Rupee"),
    BRL("BRL", "R$", "Brazilian Real");

    companion object {
        fun fromWire(raw: String?): SupportedCurrency =
            entries.firstOrNull { it.code == raw } ?: USD
    }
}

enum class AccountType(val label: String, val defaultHex: String) {
    CHECKING("Checking", "#0B4F3E"),
    SAVINGS("Savings", "#1A7A5E"),
    CREDIT("Credit Card", "#9C3D3D"),
    CASH("Cash Wallet", "#A67322"),
    INVESTMENT("Investments", "#275B7A");

    companion object {
        fun fromWire(raw: String?): AccountType =
            entries.firstOrNull { it.name == raw } ?: CHECKING
    }
}

enum class TransactionType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income");

    companion object {
        fun fromWire(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class FinanceCategory(
    val label: String,
    val forExpense: Boolean,
    val forIncome: Boolean,
    val accentHex: Long,
) {
    HOUSING("Housing", true, false, 0xFF0B4F3EL),
    FOOD("Food & Dining", true, false, 0xFFD97736L),
    TRANSPORT("Transport", true, false, 0xFF2B6CB0L),
    UTILITIES("Utilities", true, false, 0xFF5A67D8L),
    HEALTH("Health", true, false, 0xFFD64545L),
    SHOPPING("Shopping", true, false, 0xFFB83280L),
    ENTERTAINMENT("Entertainment", true, false, 0xFF7C4DFFL),
    EDUCATION("Education", true, false, 0xFF00897BL),
    TRAVEL("Travel", true, false, 0xFF0288D1L),
    SAVINGS("Savings", true, true, 0xFFC98A2EL),
    SALARY("Salary", false, true, 0xFF0F9D76L),
    FREELANCE("Freelance", false, true, 0xFF1F7A8CL),
    INVESTMENTS("Dividends", false, true, 0xFF2E7D32L),
    GIFT("Gift & Bonus", false, true, 0xFFAD5D1EL),
    OTHER("Other", true, true, 0xFF607D8BL);

    companion object {
        val expenseCategories: List<FinanceCategory> = entries.filter { it.forExpense }
        val incomeCategories: List<FinanceCategory> = entries.filter { it.forIncome }

        fun fromWire(raw: String?): FinanceCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class GoalIconType(val label: String) {
    EMERGENCY("Emergency Fund"),
    TRAVEL("Travel"),
    HOME("Home"),
    CAR("Vehicle"),
    EDUCATION("Education"),
    TECH("Tech Upgrade"),
    RETIREMENT("Retirement"),
    OTHER("Custom Goal");

    companion object {
        fun fromWire(raw: String?): GoalIconType =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val currencyCode: String = SupportedCurrency.USD.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FinancialAccount(
    @DocumentId val id: String = "",
    val name: String = "",
    val accountType: String = AccountType.CHECKING.name,
    val balanceCents: Long = 0L,
    val colorHex: String = AccountType.CHECKING.defaultHex,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedType(): AccountType = AccountType.fromWire(accountType)
}

@Keep
@IgnoreExtraProperties
data class FinanceTransaction(
    @DocumentId val id: String = "",
    val title: String = "",
    val amountCents: Long = 0L,
    val txType: String = TransactionType.EXPENSE.name,
    val category: String = FinanceCategory.OTHER.name,
    val accountId: String = "",
    val accountName: String = "",
    val monthKey: String = "",
    val dayOfMonth: Long = 1L,
    val note: String? = null,
    val occurredAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedType(): TransactionType = TransactionType.fromWire(txType)
    fun resolvedCategory(): FinanceCategory = FinanceCategory.fromWire(category)
}

@Keep
@IgnoreExtraProperties
data class CategoryBudget(
    @DocumentId val id: String = "",
    val category: String = FinanceCategory.FOOD.name,
    val monthKey: String = "",
    val limitCents: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedCategory(): FinanceCategory = FinanceCategory.fromWire(category)
}

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val name: String = "",
    val targetCents: Long = 0L,
    val savedCents: Long = 0L,
    val iconKey: String = GoalIconType.EMERGENCY.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedIcon(): GoalIconType = GoalIconType.fromWire(iconKey)
    fun progressFraction(): Float {
        if (targetCents <= 0L) return 0f
        return (savedCents.toFloat() / targetCents.toFloat()).coerceIn(0f, 1f)
    }
}

object FinanceFormatters {
    const val MAX_CENTS: Long = 100_000_000_000L

    fun formatCents(
        cents: Long,
        currencyCode: String = SupportedCurrency.USD.code,
        showPlusSign: Boolean = false,
    ): String {
        val supported = SupportedCurrency.fromWire(currencyCode)
        val formatter = NumberFormat.getCurrencyInstance(Locale.US)
        try {
            formatter.currency = Currency.getInstance(supported.code)
        } catch (_: Exception) {
            formatter.currency = Currency.getInstance("USD")
        }
        val major = abs(cents) / 100.0
        val formatted = formatter.format(major)
        return when {
            cents < 0L -> "-$formatted"
            showPlusSign && cents > 0L -> "+$formatted"
            else -> formatted
        }
    }

    fun formatCompactCents(
        cents: Long,
        currencyCode: String = SupportedCurrency.USD.code,
    ): String {
        val supported = SupportedCurrency.fromWire(currencyCode)
        val absMajor = abs(cents) / 100.0
        val prefix = if (cents < 0L) "-${supported.symbol}" else supported.symbol
        return when {
            absMajor >= 1_000_000.0 -> String.format(Locale.US, "%s%.1fM", prefix, absMajor / 1_000_000.0)
            absMajor >= 10_000.0 -> String.format(Locale.US, "%s%.1fk", prefix, absMajor / 1_000.0)
            else -> formatCents(cents, currencyCode)
        }
    }

    fun parseCurrencyInputToCents(input: String, allowNegative: Boolean = false): Long? {
        val cleaned = input.trim().replace(",", "").replace("$", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (!allowNegative && value < 0.0) return null
        val cents = (value * 100.0).roundToLong()
        if (cents < -MAX_CENTS || cents > MAX_CENTS) return null
        return cents
    }

    fun centsToEditableString(cents: Long): String {
        return String.format(Locale.US, "%.2f", cents / 100.0)
    }

    fun currentMonthKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun currentDayOfMonth(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return cal.get(Calendar.DAY_OF_MONTH).toLong()
    }

    fun monthKeyAndDayFromMillis(millis: Long): Pair<String, Long> {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH).toLong()
        return String.format(Locale.US, "%04d-%02d", year, month) to day
    }

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)) - 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return monthKey
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: return monthKey) - 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
    }

    fun formatDayHeader(occurredAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (occurredAtMillis <= 0L) return "Recent"
        val dateCal = Calendar.getInstance().apply { timeInMillis = occurredAtMillis }
        val todayCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return when {
            isSameDay(dateCal, todayCal) -> "Today"
            isSameDay(dateCal, yesterdayCal) -> "Yesterday"
            else -> SimpleDateFormat("EEE, MMM d", Locale.US).format(Date(occurredAtMillis))
        }
    }

    fun remainingDaysInMonth(monthKey: String, nowMillis: Long = System.currentTimeMillis()): Int {
        val currentKey = currentMonthKey(nowMillis)
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return 1
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: return 1) - 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return if (monthKey == currentKey) {
            val today = currentDayOfMonth(nowMillis).toInt()
            (maxDay - today + 1).coerceAtLeast(1)
        } else {
            maxDay
        }
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}
