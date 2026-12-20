package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountType
import com.example.data.CategoryBudget
import com.example.data.FinanceCategory
import com.example.data.FinanceFormatters
import com.example.data.FinanceRepository
import com.example.data.FinanceTransaction
import com.example.data.FinancialAccount
import com.example.data.GoalIconType
import com.example.data.SavingsGoal
import com.example.data.SupportedCurrency
import com.example.data.TransactionType
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TransactionFilter(val label: String) {
    ALL("All"),
    EXPENSE("Expenses"),
    INCOME("Income"),
}

data class CategorySpending(
    val category: FinanceCategory,
    val amountCents: Long,
    val shareFraction: Float,
)

data class BudgetProgressItem(
    val budget: CategoryBudget,
    val category: FinanceCategory,
    val spentCents: Long,
    val limitCents: Long,
    val ratio: Float,
)

data class FinanceDashboardData(
    val profile: UserProfile?,
    val currencyCode: String,
    val selectedMonthKey: String,
    val accounts: List<FinancialAccount>,
    val allTransactions: List<FinanceTransaction>,
    val monthTransactions: List<FinanceTransaction>,
    val filteredTransactions: List<FinanceTransaction>,
    val budgets: List<BudgetProgressItem>,
    val goals: List<SavingsGoal>,
    val totalNetWorthCents: Long,
    val monthlyIncomeCents: Long,
    val monthlyExpenseCents: Long,
    val monthlyNetCents: Long,
    val spendingByCategory: List<CategorySpending>,
    val totalBudgetLimitCents: Long,
    val totalBudgetSpentCents: Long,
    val totalSavedGoalsCents: Long,
    val totalTargetGoalsCents: Long,
)

class FinanceViewModel(
    private val repository: FinanceRepository,
    private val currentUserId: String,
    private val initialDisplayName: String,
) : ViewModel() {

    private val _selectedMonthKey = MutableStateFlow(FinanceFormatters.currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _txFilter = MutableStateFlow(TransactionFilter.ALL)
    val txFilter: StateFlow<TransactionFilter> = _txFilter.asStateFlow()

    private val _categoryFilter = MutableStateFlow<FinanceCategory?>(null)
    val categoryFilter: StateFlow<FinanceCategory?> = _categoryFilter.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            val result = repository.ensureUserProfile(currentUserId, initialDisplayName)
            result.onFailure { error ->
                Log.w(TAG, "Failed to initialize user profile", error)
            }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    private val profileState = repository.observeUserProfile(currentUserId).toUiStateFlow("profile")
    private val accountsState = repository.observeAccounts(currentUserId).toUiStateFlow("accounts")
    private val transactionsState = repository.observeTransactions(currentUserId).toUiStateFlow("transactions")
    private val budgetsState = repository.observeBudgets(currentUserId).toUiStateFlow("budgets")
    private val goalsState = repository.observeGoals(currentUserId).toUiStateFlow("goals")

    private val filtersFlow = combine(
        _selectedMonthKey,
        _searchQuery,
        _txFilter,
        _categoryFilter,
    ) { month, query, txFilter, catFilter ->
        FilterParams(month, query, txFilter, catFilter)
    }

    val uiState: StateFlow<UiState<FinanceDashboardData>> = combine(
        combine(profileState, accountsState, transactionsState, budgetsState, goalsState) { p, a, t, b, g ->
            StreamBundle(p, a, t, b, g)
        },
        filtersFlow,
    ) { bundle, filters ->
        val errors = listOfNotNull(
            (bundle.accounts as? UiState.Error)?.message,
            (bundle.transactions as? UiState.Error)?.message,
            (bundle.budgets as? UiState.Error)?.message,
            (bundle.goals as? UiState.Error)?.message,
        )
        if (errors.isNotEmpty()) {
            return@combine UiState.Error(errors.first())
        }
        val stillLoading = bundle.accounts is UiState.Loading ||
            bundle.transactions is UiState.Loading ||
            bundle.budgets is UiState.Loading ||
            bundle.goals is UiState.Loading
        if (stillLoading) {
            return@combine UiState.Loading
        }

        val profile = (bundle.profile as? UiState.Success)?.data
        val accounts = (bundle.accounts as UiState.Success).data
        val transactions = (bundle.transactions as UiState.Success).data
        val budgets = (bundle.budgets as UiState.Success).data
        val goals = (bundle.goals as UiState.Success).data
        val currencyCode = profile?.currencyCode ?: SupportedCurrency.USD.code

        val monthTx = transactions.filter { it.monthKey == filters.monthKey }
        val monthlyIncome = monthTx
            .filter { it.resolvedType() == TransactionType.INCOME }
            .sumOf { it.amountCents }
        val monthlyExpense = monthTx
            .filter { it.resolvedType() == TransactionType.EXPENSE }
            .sumOf { it.amountCents }

        val queryLower = filters.searchQuery.trim().lowercase()
        val filteredTx = monthTx.filter { tx ->
            val matchesType = when (filters.txFilter) {
                TransactionFilter.ALL -> true
                TransactionFilter.EXPENSE -> tx.resolvedType() == TransactionType.EXPENSE
                TransactionFilter.INCOME -> tx.resolvedType() == TransactionType.INCOME
            }
            val matchesCategory = filters.categoryFilter == null || tx.resolvedCategory() == filters.categoryFilter
            val matchesQuery = queryLower.isEmpty() ||
                tx.title.lowercase().contains(queryLower) ||
                tx.accountName.lowercase().contains(queryLower) ||
                tx.resolvedCategory().label.lowercase().contains(queryLower) ||
                (tx.note?.lowercase()?.contains(queryLower) == true)
            matchesType && matchesCategory && matchesQuery
        }

        val expenseByCategoryMap = monthTx
            .filter { it.resolvedType() == TransactionType.EXPENSE }
            .groupBy { it.resolvedCategory() }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }

        val spendingBreakdown = expenseByCategoryMap.entries
            .sortedByDescending { it.value }
            .map { (cat, sum) ->
                val share = if (monthlyExpense > 0L) sum.toFloat() / monthlyExpense.toFloat() else 0f
                CategorySpending(category = cat, amountCents = sum, shareFraction = share)
            }

        val monthBudgets = budgets
            .filter { it.monthKey == filters.monthKey }
            .map { budget ->
                val cat = budget.resolvedCategory()
                val spent = expenseByCategoryMap[cat] ?: 0L
                val ratio = if (budget.limitCents > 0L) spent.toFloat() / budget.limitCents.toFloat() else 0f
                BudgetProgressItem(
                    budget = budget,
                    category = cat,
                    spentCents = spent,
                    limitCents = budget.limitCents,
                    ratio = ratio,
                )
            }
            .sortedByDescending { it.ratio }

        val totalNetWorth = accounts.sumOf { it.balanceCents }
        val totalBudgetLimit = monthBudgets.sumOf { it.limitCents }
        val totalBudgetSpent = monthBudgets.sumOf { it.spentCents }
        val totalSavedGoals = goals.sumOf { it.savedCents }
        val totalTargetGoals = goals.sumOf { it.targetCents }

        UiState.Success(
            FinanceDashboardData(
                profile = profile,
                currencyCode = currencyCode,
                selectedMonthKey = filters.monthKey,
                accounts = accounts,
                allTransactions = transactions,
                monthTransactions = monthTx,
                filteredTransactions = filteredTx,
                budgets = monthBudgets,
                goals = goals,
                totalNetWorthCents = totalNetWorth,
                monthlyIncomeCents = monthlyIncome,
                monthlyExpenseCents = monthlyExpense,
                monthlyNetCents = monthlyIncome - monthlyExpense,
                spendingByCategory = spendingBreakdown,
                totalBudgetLimitCents = totalBudgetLimit,
                totalBudgetSpentCents = totalBudgetSpent,
                totalSavedGoalsCents = totalSavedGoals,
                totalTargetGoalsCents = totalTargetGoals,
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
    )

    // --- FILTER CONTROLS ---

    fun previousMonth() {
        _selectedMonthKey.value = FinanceFormatters.shiftMonthKey(_selectedMonthKey.value, -1)
    }

    fun nextMonth() {
        _selectedMonthKey.value = FinanceFormatters.shiftMonthKey(_selectedMonthKey.value, 1)
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateTransactionFilter(filter: TransactionFilter) {
        _txFilter.value = filter
    }

    fun updateCategoryFilter(category: FinanceCategory?) {
        _categoryFilter.value = category
    }

    // --- MUTATIONS ---

    fun updateCurrency(currency: SupportedCurrency) {
        runMutation("Currency updated to ${currency.code}") {
            repository.updateCurrency(currentUserId, currency)
        }
    }

    fun addAccount(
        name: String,
        accountType: AccountType,
        balanceCents: Long,
        colorHex: String,
        onComplete: () -> Unit = {},
    ) {
        runMutation("Account added", onComplete) {
            repository.addAccount(currentUserId, name, accountType, balanceCents, colorHex)
        }
    }

    fun updateAccount(
        accountId: String,
        name: String,
        accountType: AccountType,
        balanceCents: Long,
        colorHex: String,
        onComplete: () -> Unit = {},
    ) {
        runMutation("Account updated", onComplete) {
            repository.updateAccount(currentUserId, accountId, name, accountType, balanceCents, colorHex)
        }
    }

    fun deleteAccount(accountId: String, onComplete: () -> Unit = {}) {
        runMutation("Account removed", onComplete) {
            repository.deleteAccount(currentUserId, accountId)
        }
    }

    fun addTransaction(
        title: String,
        amountCents: Long,
        txType: TransactionType,
        category: FinanceCategory,
        account: FinancialAccount?,
        note: String?,
        occurredAtMillis: Long,
        onComplete: () -> Unit = {},
    ) {
        runMutation("Transaction recorded", onComplete) {
            repository.addTransaction(
                userId = currentUserId,
                title = title,
                amountCents = amountCents,
                txType = txType,
                category = category,
                account = account,
                note = note,
                occurredAtMillis = occurredAtMillis,
            )
        }
    }

    fun updateTransaction(
        existing: FinanceTransaction,
        title: String,
        amountCents: Long,
        txType: TransactionType,
        category: FinanceCategory,
        account: FinancialAccount?,
        note: String?,
        occurredAtMillis: Long,
        onComplete: () -> Unit = {},
    ) {
        runMutation("Transaction updated", onComplete) {
            repository.updateTransaction(
                userId = currentUserId,
                existing = existing,
                title = title,
                amountCents = amountCents,
                txType = txType,
                category = category,
                account = account,
                note = note,
                occurredAtMillis = occurredAtMillis,
            )
        }
    }

    fun deleteTransaction(existing: FinanceTransaction, onComplete: () -> Unit = {}) {
        runMutation("Transaction deleted", onComplete) {
            repository.deleteTransaction(currentUserId, existing)
        }
    }

    fun saveBudget(
        category: FinanceCategory,
        limitCents: Long,
        onComplete: () -> Unit = {},
    ) {
        val monthKey = _selectedMonthKey.value
        runMutation("Budget saved for ${category.label}", onComplete) {
            repository.upsertBudget(currentUserId, monthKey, category, limitCents)
        }
    }

    fun deleteBudget(budgetId: String, onComplete: () -> Unit = {}) {
        runMutation("Budget removed", onComplete) {
            repository.deleteBudget(currentUserId, budgetId)
        }
    }

    fun addGoal(
        name: String,
        targetCents: Long,
        savedCents: Long,
        iconType: GoalIconType,
        onComplete: () -> Unit = {},
    ) {
        runMutation("Savings goal created", onComplete) {
            repository.addGoal(currentUserId, name, targetCents, savedCents, iconType)
        }
    }

    fun updateGoal(
        goalId: String,
        name: String,
        targetCents: Long,
        savedCents: Long,
        iconType: GoalIconType,
        onComplete: () -> Unit = {},
    ) {
        runMutation("Savings goal updated", onComplete) {
            repository.updateGoal(currentUserId, goalId, name, targetCents, savedCents, iconType)
        }
    }

    fun contributeToGoal(goalId: String, deltaCents: Long, onComplete: () -> Unit = {}) {
        runMutation("Deposit added to goal", onComplete) {
            repository.contributeToGoal(currentUserId, goalId, deltaCents)
        }
    }

    fun deleteGoal(goalId: String, onComplete: () -> Unit = {}) {
        runMutation("Savings goal removed", onComplete) {
            repository.deleteGoal(currentUserId, goalId)
        }
    }

    private fun runMutation(
        successMessage: String,
        onComplete: () -> Unit = {},
        block: suspend () -> Result<Unit>,
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val result = block()
                result.onSuccess {
                    _snackbarEvents.tryEmit(successMessage)
                    onComplete()
                }.onFailure { error ->
                    _snackbarEvents.tryEmit(error.localizedMessage ?: "Unable to save changes.")
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    private data class StreamBundle(
        val profile: UiState<UserProfile?>,
        val accounts: UiState<List<FinancialAccount>>,
        val transactions: UiState<List<FinanceTransaction>>,
        val budgets: UiState<List<CategoryBudget>>,
        val goals: UiState<List<SavingsGoal>>,
    )

    private data class FilterParams(
        val monthKey: String,
        val searchQuery: String,
        val txFilter: TransactionFilter,
        val categoryFilter: FinanceCategory?,
    )

    private companion object {
        const val TAG = "FinanceViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
