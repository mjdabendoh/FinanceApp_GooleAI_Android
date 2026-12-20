package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountType
import com.example.data.CategoryBudget
import com.example.data.FinanceCategory
import com.example.data.FinanceFormatters
import com.example.data.FinanceTransaction
import com.example.data.FinancialAccount
import com.example.data.GoalIconType
import com.example.data.SavingsGoal
import com.example.data.SupportedCurrency
import com.example.data.TransactionType
import com.example.ui.components.AccountSwatchHexes
import com.example.ui.components.categoryIcon
import com.example.ui.components.goalIcon
import com.example.ui.components.parseAccountColor
import com.example.ui.theme.AmountMediumStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorSheet(
    existing: FinanceTransaction?,
    accounts: List<FinancialAccount>,
    currencyCode: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        amountCents: Long,
        txType: TransactionType,
        category: FinanceCategory,
        account: FinancialAccount?,
        note: String?,
        occurredAtMillis: Long,
    ) -> Unit,
    onDelete: (() -> Unit)? = null,
    prefillTitle: String? = null,
    prefillAmountCents: Long? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currency = SupportedCurrency.fromWire(currencyCode)

    var txType by remember(existing) {
        mutableStateOf(existing?.resolvedType() ?: TransactionType.EXPENSE)
    }
    var title by remember(existing, prefillTitle) {
        mutableStateOf(existing?.title ?: prefillTitle.orEmpty())
    }
    var amountText by remember(existing, prefillAmountCents) {
        mutableStateOf(
            when {
                existing != null -> FinanceFormatters.centsToEditableString(existing.amountCents)
                prefillAmountCents != null -> FinanceFormatters.centsToEditableString(prefillAmountCents)
                else -> ""
            }
        )
    }
    var selectedCategory by remember(existing, prefillTitle) {
        mutableStateOf(
            existing?.resolvedCategory()
                ?: if (prefillTitle != null) FinanceCategory.SAVINGS else FinanceCategory.FOOD
        )
    }
    var selectedAccountId by remember(existing, accounts) {
        mutableStateOf(existing?.accountId ?: accounts.firstOrNull()?.id.orEmpty())
    }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var occurredMillis by remember(existing) {
        mutableLongStateOf(existing?.occurredAtMillis?.takeIf { it > 0L } ?: System.currentTimeMillis())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val availableCategories = remember(txType) {
        if (txType == TransactionType.EXPENSE) {
            FinanceCategory.expenseCategories
        } else {
            FinanceCategory.incomeCategories
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (existing == null) "Record Transaction" else "Edit Transaction",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Expense / Income Toggle
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TransactionType.entries.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = txType == type,
                        onClick = {
                            txType = type
                            val validForType = if (type == TransactionType.EXPENSE) {
                                FinanceCategory.expenseCategories
                            } else {
                                FinanceCategory.incomeCategories
                            }
                            if (selectedCategory !in validForType) {
                                selectedCategory = validForType.first()
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = TransactionType.entries.size,
                        ),
                        modifier = Modifier.testTag("tx_type_${type.name.lowercase()}"),
                    ) {
                        Text(text = type.label)
                    }
                }
            }

            // Amount Input
            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    validationError = null
                },
                label = { Text("Amount (${currency.code})") },
                prefix = { Text(text = "${currency.symbol} ", style = AmountMediumStyle) },
                textStyle = AmountMediumStyle,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_amount_input"),
            )

            // Title Input
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it.take(100)
                    validationError = null
                },
                label = { Text("Merchant or description") },
                placeholder = { Text(if (txType == TransactionType.EXPENSE) "e.g., Trader Joe's" else "e.g., Monthly Salary") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_title_input"),
            )

            // Category Picker
            Text(
                text = "Category",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableCategories, key = { it.name }) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        leadingIcon = {
                            Icon(
                                imageVector = categoryIcon(cat),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("tx_cat_${cat.name.lowercase()}"),
                    )
                }
            }

            // Account Picker
            if (accounts.isNotEmpty()) {
                Text(
                    text = "Account",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "acc_none") {
                        FilterChip(
                            selected = selectedAccountId.isEmpty(),
                            onClick = { selectedAccountId = "" },
                            label = { Text("Unassigned") },
                        )
                    }
                    items(accounts, key = { it.id }) { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = { selectedAccountId = acc.id },
                            label = { Text(acc.name) },
                            modifier = Modifier.testTag("tx_acc_${acc.id}"),
                        )
                    }
                }
            }

            // Quick Date Picker
            Text(
                text = "Date",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val now = remember { System.currentTimeMillis() }
            val dayMs = 86_400_000L
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = FinanceFormatters.formatDayHeader(occurredMillis, now) == "Today",
                    onClick = { occurredMillis = now },
                    label = { Text("Today") },
                )
                FilterChip(
                    selected = FinanceFormatters.formatDayHeader(occurredMillis, now) == "Yesterday",
                    onClick = { occurredMillis = now - dayMs },
                    label = { Text("Yesterday") },
                )
                FilterChip(
                    selected = FinanceFormatters.formatDayHeader(occurredMillis, now) !in setOf("Today", "Yesterday"),
                    onClick = { occurredMillis = now - (3 * dayMs) },
                    label = {
                        val label = FinanceFormatters.formatDayHeader(occurredMillis, now)
                        Text(if (label in setOf("Today", "Yesterday")) "3 days ago" else label)
                    },
                )
            }

            // Optional Note
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(240) },
                label = { Text("Note (optional)") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_note_input"),
            )

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (existing != null && onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        enabled = !isSaving,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("delete_transaction_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                        )
                    }
                }
                Button(
                    onClick = {
                        val cents = FinanceFormatters.parseCurrencyInputToCents(amountText, allowNegative = false)
                        when {
                            cents == null || cents < 1L -> validationError = "Enter an amount greater than 0."
                            title.trim().isEmpty() -> validationError = "Enter a merchant or description."
                            else -> {
                                val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId }
                                onSave(
                                    title.trim(),
                                    cents,
                                    txType,
                                    selectedCategory,
                                    selectedAccount,
                                    note.trim().takeIf { it.isNotEmpty() },
                                    occurredMillis,
                                )
                            }
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("save_transaction_button"),
                ) {
                    Text(text = if (existing == null) "Save Entry" else "Update Entry")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountEditorSheet(
    existing: FinancialAccount?,
    currencyCode: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, type: AccountType, balanceCents: Long, colorHex: String) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currency = SupportedCurrency.fromWire(currencyCode)

    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var accountType by remember(existing) { mutableStateOf(existing?.resolvedType() ?: AccountType.CHECKING) }
    var balanceText by remember(existing) {
        mutableStateOf(
            if (existing != null) FinanceFormatters.centsToEditableString(existing.balanceCents) else "0.00"
        )
    }
    var selectedHex by remember(existing) {
        mutableStateOf(existing?.colorHex ?: AccountSwatchHexes.first())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (existing == null) "Add Account" else "Edit Account",
                style = MaterialTheme.typography.headlineSmall,
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(60)
                    validationError = null
                },
                label = { Text("Account Name") },
                placeholder = { Text("e.g., Everyday Checking") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_name_input"),
            )

            Text(
                text = "Account Type",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AccountType.entries, key = { it.name }) { type ->
                    FilterChip(
                        selected = accountType == type,
                        onClick = {
                            accountType = type
                            if (existing == null) selectedHex = type.defaultHex
                        },
                        label = { Text(type.label) },
                        modifier = Modifier.testTag("account_type_${type.name.lowercase()}"),
                    )
                }
            }

            OutlinedTextField(
                value = balanceText,
                onValueChange = {
                    balanceText = it
                    validationError = null
                },
                label = { Text("Current Balance (${currency.code})") },
                supportingText = { Text("Use a negative value for credit card balances owed.") },
                prefix = { Text("${currency.symbol} ", style = AmountMediumStyle) },
                textStyle = AmountMediumStyle,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_balance_input"),
            )

            Text(
                text = "Card Accent",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountSwatchHexes.forEach { hex ->
                    val swatchColor = parseAccountColor(hex, MaterialTheme.colorScheme.primary)
                    val isSelected = selectedHex.equals(hex, ignoreCase = true)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape,
                            )
                            .semantics { contentDescription = "Select accent color $hex" }
                            .clickable(role = Role.RadioButton) { selectedHex = hex },
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (existing != null && onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        enabled = !isSaving,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("delete_account_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                        )
                    }
                }
                Button(
                    onClick = {
                        val cents = FinanceFormatters.parseCurrencyInputToCents(balanceText, allowNegative = true)
                        when {
                            name.trim().isEmpty() -> validationError = "Enter an account name."
                            cents == null -> validationError = "Enter a valid balance amount."
                            else -> onSave(name.trim(), accountType, cents, selectedHex)
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("save_account_button"),
                ) {
                    Text(text = if (existing == null) "Create Account" else "Save Changes")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetEditorSheet(
    existing: CategoryBudget?,
    monthKey: String,
    currencyCode: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (category: FinanceCategory, limitCents: Long) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currency = SupportedCurrency.fromWire(currencyCode)

    var selectedCategory by remember(existing) {
        mutableStateOf(existing?.resolvedCategory() ?: FinanceCategory.FOOD)
    }
    var limitText by remember(existing) {
        mutableStateOf(
            if (existing != null) FinanceFormatters.centsToEditableString(existing.limitCents) else ""
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (existing == null) "Set Category Budget" else "Edit ${existing.resolvedCategory().label} Budget",
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = "Applies to ${FinanceFormatters.formatMonthLabel(monthKey)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (existing == null) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FinanceCategory.expenseCategories, key = { it.name }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            leadingIcon = {
                                Icon(
                                    imageVector = categoryIcon(cat),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(cat.label) },
                            modifier = Modifier.testTag("budget_cat_${cat.name.lowercase()}"),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = limitText,
                onValueChange = {
                    limitText = it
                    validationError = null
                },
                label = { Text("Monthly Limit (${currency.code})") },
                prefix = { Text("${currency.symbol} ", style = AmountMediumStyle) },
                textStyle = AmountMediumStyle,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_limit_input"),
            )

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (existing != null && onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        enabled = !isSaving,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("delete_budget_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                        )
                    }
                }
                Button(
                    onClick = {
                        val cents = FinanceFormatters.parseCurrencyInputToCents(limitText, allowNegative = false)
                        if (cents == null || cents < 1L) {
                            validationError = "Enter a monthly limit greater than 0."
                        } else {
                            onSave(selectedCategory, cents)
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("save_budget_button"),
                ) {
                    Text(text = "Save Budget")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalEditorSheet(
    existing: SavingsGoal?,
    currencyCode: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, targetCents: Long, savedCents: Long, icon: GoalIconType) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currency = SupportedCurrency.fromWire(currencyCode)

    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var targetText by remember(existing) {
        mutableStateOf(
            if (existing != null) FinanceFormatters.centsToEditableString(existing.targetCents) else ""
        )
    }
    var savedText by remember(existing) {
        mutableStateOf(
            if (existing != null) FinanceFormatters.centsToEditableString(existing.savedCents) else "0.00"
        )
    }
    var iconType by remember(existing) {
        mutableStateOf(existing?.resolvedIcon() ?: GoalIconType.EMERGENCY)
    }
    var validationError by remember { mutableStateOf<String?>(null) }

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (existing == null) "Create Savings Goal" else "Edit Savings Goal",
                style = MaterialTheme.typography.headlineSmall,
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(80)
                    validationError = null
                },
                label = { Text("Goal Name") },
                placeholder = { Text("e.g., 6-Month Emergency Fund") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_name_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = targetText,
                    onValueChange = {
                        targetText = it
                        validationError = null
                    },
                    label = { Text("Target") },
                    prefix = { Text("${currency.symbol} ", style = AmountMediumStyle) },
                    textStyle = AmountMediumStyle,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("goal_target_input"),
                )
                OutlinedTextField(
                    value = savedText,
                    onValueChange = {
                        savedText = it
                        validationError = null
                    },
                    label = { Text("Saved") },
                    prefix = { Text("${currency.symbol} ", style = AmountMediumStyle) },
                    textStyle = AmountMediumStyle,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("goal_saved_input"),
                )
            }

            Text(
                text = "Goal Theme",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GoalIconType.entries, key = { it.name }) { type ->
                    FilterChip(
                        selected = iconType == type,
                        onClick = { iconType = type },
                        leadingIcon = {
                            Icon(
                                imageVector = goalIcon(type),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(type.label) },
                    )
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (existing != null && onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        enabled = !isSaving,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("delete_goal_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                        )
                    }
                }
                Button(
                    onClick = {
                        val target = FinanceFormatters.parseCurrencyInputToCents(targetText, allowNegative = false)
                        val saved = FinanceFormatters.parseCurrencyInputToCents(savedText.ifBlank { "0" }, allowNegative = false)
                        when {
                            name.trim().isEmpty() -> validationError = "Enter a goal name."
                            target == null || target < 1L -> validationError = "Enter a target greater than 0."
                            saved == null || saved < 0L -> validationError = "Saved amount cannot be negative."
                            else -> onSave(name.trim(), target, saved, iconType)
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("save_goal_button"),
                ) {
                    Text(text = if (existing == null) "Create Goal" else "Save Goal")
                }
            }
        }
    }
}

@Composable
fun GoalDepositDialog(
    goal: SavingsGoal,
    currencyCode: String,
    onDismiss: () -> Unit,
    onDeposit: (Long) -> Unit,
) {
    val currency = SupportedCurrency.fromWire(currencyCode)
    var amountText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to ${goal.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        error = null
                    },
                    label = { Text("Deposit Amount (${currency.code})") },
                    prefix = { Text("${currency.symbol} ", style = AmountMediumStyle) },
                    textStyle = AmountMediumStyle,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_deposit_input"),
                )
                if (error != null) {
                    Text(
                        text = error ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cents = FinanceFormatters.parseCurrencyInputToCents(amountText, allowNegative = false)
                    if (cents == null || cents < 1L) {
                        error = "Enter an amount greater than 0."
                    } else {
                        onDeposit(cents)
                    }
                },
                modifier = Modifier.testTag("confirm_deposit_button"),
            ) {
                Text("Add Funds")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileSettingsSheet(
    displayName: String,
    email: String?,
    currentCurrencyCode: String,
    onSelectCurrency: (SupportedCurrency) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                Text(
                    text = displayName.ifBlank { "Ledgerly Member" },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!email.isNullOrBlank()) {
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider()

            Text(
                text = stringResource(R.string.label_currency_preference),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SupportedCurrency.entries.forEach { currency ->
                    FilterChip(
                        selected = currentCurrencyCode == currency.code,
                        onClick = { onSelectCurrency(currency) },
                        label = { Text("${currency.symbol} ${currency.code}") },
                        modifier = Modifier.testTag("currency_${currency.code.lowercase()}"),
                    )
                }
            }

            HorizontalDivider()

            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.action_sign_out))
            }
        }
    }
}
