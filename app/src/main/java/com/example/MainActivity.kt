package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutGoogle
import com.example.data.CategoryBudget
import com.example.data.FinanceRepository
import com.example.data.FinanceTransaction
import com.example.data.FinancialAccount
import com.example.data.SavingsGoal
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.MarketsScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.sheets.AccountEditorSheet
import com.example.ui.sheets.BudgetEditorSheet
import com.example.ui.sheets.GoalDepositDialog
import com.example.ui.sheets.GoalEditorSheet
import com.example.ui.sheets.ProfileSettingsSheet
import com.example.ui.sheets.StockDetailSheet
import com.example.ui.sheets.TransactionEditorSheet
import com.example.ui.theme.LedgerlyTheme
import com.example.viewmodel.FinanceViewModel
import com.example.viewmodel.MarketUiState
import com.example.viewmodel.MarketViewModel
import com.example.viewmodel.UiState
import kotlin.math.roundToLong
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LedgerlyTheme {
                AppContent()
            }
        }
    }
}

private enum class LedgerlyTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    OVERVIEW(R.string.nav_overview, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_overview"),
    TRANSACTIONS(R.string.nav_transactions, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_transactions"),
    MARKETS(R.string.nav_markets, Icons.AutoMirrored.Rounded.ShowChart, Icons.AutoMirrored.Outlined.ShowChart, "nav_markets"),
    BUDGETS(R.string.nav_budgets, Icons.Rounded.PieChart, Icons.Outlined.PieChart, "nav_budgets"),
    GOALS(R.string.nav_goals, Icons.Rounded.Savings, Icons.Outlined.Savings, "nav_goals"),
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            MainLedgerlyShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "Member",
                userEmail = user.email,
            )
        }
    }
}

@Composable
private fun MainLedgerlyShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FinanceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FinanceViewModel(
                    repository = FinanceRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName,
                )
            }
        }
    )

    val marketViewModel: MarketViewModel = viewModel(
        key = "markets_$currentUserId",
        factory = viewModelFactory {
            initializer { MarketViewModel() }
        },
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val txFilter by viewModel.txFilter.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.categoryFilter.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val marketState by marketViewModel.marketState.collectAsStateWithLifecycle()
    val selectedMarketRange by marketViewModel.selectedRange.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(LedgerlyTab.OVERVIEW) }
    var showProfileSheet by remember { mutableStateOf(false) }

    // Sheet states
    var showTxSheet by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<FinanceTransaction?>(null) }
    var txPrefillTitle by remember { mutableStateOf<String?>(null) }
    var txPrefillAmountCents by remember { mutableStateOf<Long?>(null) }

    var selectedStockSymbol by remember { mutableStateOf<String?>(null) }

    var showAccountSheet by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<FinancialAccount?>(null) }

    var showBudgetSheet by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<CategoryBudget?>(null) }

    var showGoalSheet by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var depositTargetGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    BackHandler(enabled = selectedTab != LedgerlyTab.OVERVIEW) {
        selectedTab = LedgerlyTab.OVERVIEW
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            LedgerlyTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = { Text(text = stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.tag),
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (uiState is UiState.Success && (selectedTab == LedgerlyTab.OVERVIEW || selectedTab == LedgerlyTab.TRANSACTIONS)) {
                        FloatingActionButton(
                            onClick = {
                                editingTx = null
                                txPrefillTitle = null
                                txPrefillAmountCents = null
                                showTxSheet = true
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("add_transaction_fab"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.action_add_transaction),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            LedgerlyTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = { Text(text = stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.tag),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        val contentModifier = Modifier.widthIn(max = 840.dp)
                        when (val state = uiState) {
                            is UiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        CircularProgressIndicator()
                                        Text(
                                            text = "Syncing your ledger…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            is UiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(28.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Text(
                                            text = "Unable to sync financial data",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                        Button(
                                            onClick = {
                                                signOutGoogle(credentialManager, scope)
                                            },
                                            modifier = Modifier.testTag("error_sign_out_button"),
                                        ) {
                                            Text(text = stringResource(R.string.action_sign_out))
                                        }
                                    }
                                }
                            }

                            is UiState.Success -> {
                                val data = state.data
                                when (selectedTab) {
                                    LedgerlyTab.OVERVIEW -> OverviewScreen(
                                        data = data,
                                        displayName = data.profile?.displayName?.ifBlank { userDisplayName } ?: userDisplayName,
                                        marketState = marketState,
                                        onPreviousMonth = viewModel::previousMonth,
                                        onNextMonth = viewModel::nextMonth,
                                        onOpenProfile = { showProfileSheet = true },
                                        onAddAccount = {
                                            editingAccount = null
                                            showAccountSheet = true
                                        },
                                        onEditAccount = { acc ->
                                            editingAccount = acc
                                            showAccountSheet = true
                                        },
                                        onAddTransaction = {
                                            editingTx = null
                                            txPrefillTitle = null
                                            txPrefillAmountCents = null
                                            showTxSheet = true
                                        },
                                        onEditTransaction = { tx ->
                                            editingTx = tx
                                            txPrefillTitle = null
                                            txPrefillAmountCents = null
                                            showTxSheet = true
                                        },
                                        onSeeAllTransactions = {
                                            selectedTab = LedgerlyTab.TRANSACTIONS
                                        },
                                        onSeeAllMarkets = {
                                            selectedTab = LedgerlyTab.MARKETS
                                        },
                                        onSelectStock = { quote ->
                                            selectedStockSymbol = quote.symbol
                                        },
                                        onRetryMarkets = marketViewModel::refresh,
                                        modifier = contentModifier,
                                    )

                                    LedgerlyTab.TRANSACTIONS -> TransactionsScreen(
                                        data = data,
                                        searchQuery = searchQuery,
                                        selectedFilter = txFilter,
                                        selectedCategory = categoryFilter,
                                        onSearchQueryChange = viewModel::updateSearchQuery,
                                        onFilterChange = viewModel::updateTransactionFilter,
                                        onCategoryChange = viewModel::updateCategoryFilter,
                                        onPreviousMonth = viewModel::previousMonth,
                                        onNextMonth = viewModel::nextMonth,
                                        onAddTransaction = {
                                            editingTx = null
                                            txPrefillTitle = null
                                            txPrefillAmountCents = null
                                            showTxSheet = true
                                        },
                                        onEditTransaction = { tx ->
                                            editingTx = tx
                                            txPrefillTitle = null
                                            txPrefillAmountCents = null
                                            showTxSheet = true
                                        },
                                        modifier = contentModifier,
                                    )

                                    LedgerlyTab.MARKETS -> MarketsScreen(
                                        marketState = marketState,
                                        selectedRange = selectedMarketRange,
                                        onSelectRange = marketViewModel::selectRange,
                                        onRefresh = marketViewModel::refresh,
                                        onSelectStock = { quote ->
                                            selectedStockSymbol = quote.symbol
                                        },
                                        modifier = contentModifier,
                                    )

                                    LedgerlyTab.BUDGETS -> BudgetsScreen(
                                        data = data,
                                        onPreviousMonth = viewModel::previousMonth,
                                        onNextMonth = viewModel::nextMonth,
                                        onAddBudget = {
                                            editingBudget = null
                                            showBudgetSheet = true
                                        },
                                        onEditBudget = { budget ->
                                            editingBudget = budget
                                            showBudgetSheet = true
                                        },
                                        modifier = contentModifier,
                                    )

                                    LedgerlyTab.GOALS -> GoalsScreen(
                                        data = data,
                                        onAddGoal = {
                                            editingGoal = null
                                            showGoalSheet = true
                                        },
                                        onEditGoal = { goal ->
                                            editingGoal = goal
                                            showGoalSheet = true
                                        },
                                        onQuickDeposit = { goal, delta ->
                                            viewModel.contributeToGoal(goal.id, delta)
                                        },
                                        onCustomDeposit = { goal ->
                                            depositTargetGoal = goal
                                        },
                                        modifier = contentModifier,
                                    )
                                }

                                // --- MODAL SHEETS & DIALOGS ---

                                if (showTxSheet) {
                                    val target = editingTx
                                    TransactionEditorSheet(
                                        existing = target,
                                        accounts = data.accounts,
                                        currencyCode = data.currencyCode,
                                        isSaving = isSaving,
                                        prefillTitle = txPrefillTitle,
                                        prefillAmountCents = txPrefillAmountCents,
                                        onDismiss = {
                                            showTxSheet = false
                                            txPrefillTitle = null
                                            txPrefillAmountCents = null
                                        },
                                        onSave = { title, amountCents, txType, category, account, note, occurredAtMillis ->
                                            if (target == null) {
                                                viewModel.addTransaction(
                                                    title = title,
                                                    amountCents = amountCents,
                                                    txType = txType,
                                                    category = category,
                                                    account = account,
                                                    note = note,
                                                    occurredAtMillis = occurredAtMillis,
                                                    onComplete = {
                                                        showTxSheet = false
                                                        txPrefillTitle = null
                                                        txPrefillAmountCents = null
                                                    },
                                                )
                                            } else {
                                                viewModel.updateTransaction(
                                                    existing = target,
                                                    title = title,
                                                    amountCents = amountCents,
                                                    txType = txType,
                                                    category = category,
                                                    account = account,
                                                    note = note,
                                                    occurredAtMillis = occurredAtMillis,
                                                    onComplete = { showTxSheet = false },
                                                )
                                            }
                                        },
                                        onDelete = if (target != null) {
                                            {
                                                viewModel.deleteTransaction(
                                                    existing = target,
                                                    onComplete = { showTxSheet = false },
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                }

                                val activeStockSymbol = selectedStockSymbol
                                val activeStockQuote = (marketState as? MarketUiState.Success)
                                    ?.quotes
                                    ?.firstOrNull { it.symbol == activeStockSymbol }
                                if (activeStockQuote != null) {
                                    StockDetailSheet(
                                        quote = activeStockQuote,
                                        selectedRange = selectedMarketRange,
                                        onSelectRange = marketViewModel::selectRange,
                                        onRecordTrade = { quote ->
                                            selectedStockSymbol = null
                                            editingTx = null
                                            txPrefillTitle = "Buy 1 ${quote.symbol}"
                                            txPrefillAmountCents = (quote.price * 100.0).roundToLong().coerceAtLeast(1L)
                                            showTxSheet = true
                                        },
                                        onDismiss = { selectedStockSymbol = null },
                                    )
                                }

                                if (showAccountSheet) {
                                    val target = editingAccount
                                    AccountEditorSheet(
                                        existing = target,
                                        currencyCode = data.currencyCode,
                                        isSaving = isSaving,
                                        onDismiss = { showAccountSheet = false },
                                        onSave = { name, type, balanceCents, colorHex ->
                                            if (target == null) {
                                                viewModel.addAccount(
                                                    name = name,
                                                    accountType = type,
                                                    balanceCents = balanceCents,
                                                    colorHex = colorHex,
                                                    onComplete = { showAccountSheet = false },
                                                )
                                            } else {
                                                viewModel.updateAccount(
                                                    accountId = target.id,
                                                    name = name,
                                                    accountType = type,
                                                    balanceCents = balanceCents,
                                                    colorHex = colorHex,
                                                    onComplete = { showAccountSheet = false },
                                                )
                                            }
                                        },
                                        onDelete = if (target != null) {
                                            {
                                                viewModel.deleteAccount(
                                                    accountId = target.id,
                                                    onComplete = { showAccountSheet = false },
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                }

                                if (showBudgetSheet) {
                                    val target = editingBudget
                                    BudgetEditorSheet(
                                        existing = target,
                                        monthKey = data.selectedMonthKey,
                                        currencyCode = data.currencyCode,
                                        isSaving = isSaving,
                                        onDismiss = { showBudgetSheet = false },
                                        onSave = { category, limitCents ->
                                            viewModel.saveBudget(
                                                category = category,
                                                limitCents = limitCents,
                                                onComplete = { showBudgetSheet = false },
                                            )
                                        },
                                        onDelete = if (target != null) {
                                            {
                                                viewModel.deleteBudget(
                                                    budgetId = target.id,
                                                    onComplete = { showBudgetSheet = false },
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                }

                                if (showGoalSheet) {
                                    val target = editingGoal
                                    GoalEditorSheet(
                                        existing = target,
                                        currencyCode = data.currencyCode,
                                        isSaving = isSaving,
                                        onDismiss = { showGoalSheet = false },
                                        onSave = { name, targetCents, savedCents, icon ->
                                            if (target == null) {
                                                viewModel.addGoal(
                                                    name = name,
                                                    targetCents = targetCents,
                                                    savedCents = savedCents,
                                                    iconType = icon,
                                                    onComplete = { showGoalSheet = false },
                                                )
                                            } else {
                                                viewModel.updateGoal(
                                                    goalId = target.id,
                                                    name = name,
                                                    targetCents = targetCents,
                                                    savedCents = savedCents,
                                                    iconType = icon,
                                                    onComplete = { showGoalSheet = false },
                                                )
                                            }
                                        },
                                        onDelete = if (target != null) {
                                            {
                                                viewModel.deleteGoal(
                                                    goalId = target.id,
                                                    onComplete = { showGoalSheet = false },
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                }

                                val depositGoal = depositTargetGoal
                                if (depositGoal != null) {
                                    GoalDepositDialog(
                                        goal = depositGoal,
                                        currencyCode = data.currencyCode,
                                        onDismiss = { depositTargetGoal = null },
                                        onDeposit = { delta ->
                                            viewModel.contributeToGoal(
                                                goalId = depositGoal.id,
                                                deltaCents = delta,
                                                onComplete = { depositTargetGoal = null },
                                            )
                                        },
                                    )
                                }

                                if (showProfileSheet) {
                                    ProfileSettingsSheet(
                                        displayName = data.profile?.displayName?.ifBlank { userDisplayName } ?: userDisplayName,
                                        email = userEmail,
                                        currentCurrencyCode = data.currencyCode,
                                        onSelectCurrency = { currency ->
                                            viewModel.updateCurrency(currency)
                                        },
                                        onSignOut = {
                                            showProfileSheet = false
                                            signOutGoogle(credentialManager, scope)
                                        },
                                        onDismiss = { showProfileSheet = false },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
