package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun accountsCol(uid: String) = userDoc(uid).collection("accounts")
    private fun transactionsCol(uid: String) = userDoc(uid).collection("transactions")
    private fun budgetsCol(uid: String) = userDoc(uid).collection("budgets")
    private fun goalsCol(uid: String) = userDoc(uid).collection("goals")

    // --- REALTIME STREAMS ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeAccounts(userId: String): Flow<List<FinancialAccount>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/accounts"
        emitAll(
            accountsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FinancialAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.balanceCents }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<FinanceTransaction>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/transactions"
        emitAll(
            transactionsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FinanceTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<FinanceTransaction> { it.occurredAtMillis }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeBudgets(userId: String): Flow<List<CategoryBudget>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/budgets"
        emitAll(
            budgetsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CategoryBudget::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.category }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeGoals(userId: String): Flow<List<SavingsGoal>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/goals"
        emitAll(
            goalsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavingsGoal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.progressFraction() }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        uid: String,
        operationType: OperationType,
        path: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    // --- USER PROFILE ---

    suspend fun ensureUserProfile(userId: String, rawDisplayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = userDoc(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = rawDisplayName.trim().ifBlank { "Member" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "currencyCode" to SupportedCurrency.USD.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCurrency(userId: String, currency: SupportedCurrency): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).update(
                mapOf(
                    "currencyCode" to currency.code,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ACCOUNTS ---

    suspend fun addAccount(
        userId: String,
        name: String,
        accountType: AccountType,
        balanceCents: Long,
        colorHex: String,
    ): Result<Unit> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || trimmedName.length > 60) {
            return Result.failure(IllegalArgumentException("Account name must be 1 to 60 characters."))
        }
        if (balanceCents !in -FinanceFormatters.MAX_CENTS..FinanceFormatters.MAX_CENTS) {
            return Result.failure(IllegalArgumentException("Balance is out of allowed range."))
        }
        val safeHex = if (HEX_REGEX.matches(colorHex)) colorHex else accountType.defaultHex
        var path = "users/$userId/accounts"
        return try {
            val uid = requireUserId(userId)
            val docRef = accountsCol(uid).document()
            path = docRef.path
            val payload = mapOf(
                "name" to trimmedName,
                "accountType" to accountType.name,
                "balanceCents" to balanceCents,
                "colorHex" to safeHex,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAccount(
        userId: String,
        accountId: String,
        name: String,
        accountType: AccountType,
        balanceCents: Long,
        colorHex: String,
    ): Result<Unit> {
        val trimmedName = name.trim()
        if (accountId.isBlank()) {
            return Result.failure(IllegalArgumentException("Account ID is missing."))
        }
        if (trimmedName.isEmpty() || trimmedName.length > 60) {
            return Result.failure(IllegalArgumentException("Account name must be 1 to 60 characters."))
        }
        if (balanceCents !in -FinanceFormatters.MAX_CENTS..FinanceFormatters.MAX_CENTS) {
            return Result.failure(IllegalArgumentException("Balance is out of allowed range."))
        }
        val safeHex = if (HEX_REGEX.matches(colorHex)) colorHex else accountType.defaultHex
        val path = "users/$userId/accounts/$accountId"
        return try {
            val uid = requireUserId(userId)
            accountsCol(uid).document(accountId).update(
                mapOf(
                    "name" to trimmedName,
                    "accountType" to accountType.name,
                    "balanceCents" to balanceCents,
                    "colorHex" to safeHex,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(userId: String, accountId: String): Result<Unit> {
        if (accountId.isBlank()) {
            return Result.failure(IllegalArgumentException("Account ID is missing."))
        }
        val path = "users/$userId/accounts/$accountId"
        return try {
            val uid = requireUserId(userId)
            accountsCol(uid).document(accountId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- TRANSACTIONS ---

    suspend fun addTransaction(
        userId: String,
        title: String,
        amountCents: Long,
        txType: TransactionType,
        category: FinanceCategory,
        account: FinancialAccount?,
        note: String?,
        occurredAtMillis: Long,
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty() || trimmedTitle.length > 100) {
            return Result.failure(IllegalArgumentException("Title must be 1 to 100 characters."))
        }
        if (amountCents < 1L || amountCents > FinanceFormatters.MAX_CENTS) {
            return Result.failure(IllegalArgumentException("Amount must be greater than zero."))
        }
        val trimmedNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(240)
        val safeMillis = occurredAtMillis.coerceIn(1L, 4_102_444_800_000L)
        val (monthKey, dayOfMonth) = FinanceFormatters.monthKeyAndDayFromMillis(safeMillis)
        val accountId = account?.id?.takeIf { ID_REGEX.matches(it) } ?: ""
        val accountName = account?.name?.trim()?.take(60) ?: ""

        var path = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            val txDoc = transactionsCol(uid).document()
            path = txDoc.path
            val payload = mutableMapOf<String, Any>(
                "title" to trimmedTitle,
                "amountCents" to amountCents,
                "txType" to txType.name,
                "category" to category.name,
                "accountId" to accountId,
                "accountName" to accountName,
                "monthKey" to monthKey,
                "dayOfMonth" to dayOfMonth,
                "occurredAtMillis" to safeMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (trimmedNote != null) {
                payload["note"] = trimmedNote
            }

            val batch = db.batch()
            batch.set(txDoc, payload)

            if (accountId.isNotEmpty()) {
                val accRef = accountsCol(uid).document(accountId)
                if (accRef.get().await().exists()) {
                    val delta = if (txType == TransactionType.INCOME) amountCents else -amountCents
                    batch.update(
                        accRef,
                        mapOf(
                            "balanceCents" to FieldValue.increment(delta),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        userId: String,
        existing: FinanceTransaction,
        title: String,
        amountCents: Long,
        txType: TransactionType,
        category: FinanceCategory,
        account: FinancialAccount?,
        note: String?,
        occurredAtMillis: Long,
    ): Result<Unit> {
        if (existing.id.isBlank()) {
            return Result.failure(IllegalArgumentException("Transaction ID is missing."))
        }
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty() || trimmedTitle.length > 100) {
            return Result.failure(IllegalArgumentException("Title must be 1 to 100 characters."))
        }
        if (amountCents < 1L || amountCents > FinanceFormatters.MAX_CENTS) {
            return Result.failure(IllegalArgumentException("Amount must be greater than zero."))
        }
        val trimmedNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(240)
        val safeMillis = occurredAtMillis.coerceIn(1L, 4_102_444_800_000L)
        val (monthKey, dayOfMonth) = FinanceFormatters.monthKeyAndDayFromMillis(safeMillis)
        val newAccountId = account?.id?.takeIf { ID_REGEX.matches(it) } ?: ""
        val newAccountName = account?.name?.trim()?.take(60) ?: ""

        val path = "users/$userId/transactions/${existing.id}"
        return try {
            val uid = requireUserId(userId)
            val txDoc = transactionsCol(uid).document(existing.id)
            val updates = mutableMapOf<String, Any?>(
                "title" to trimmedTitle,
                "amountCents" to amountCents,
                "txType" to txType.name,
                "category" to category.name,
                "accountId" to newAccountId,
                "accountName" to newAccountName,
                "monthKey" to monthKey,
                "dayOfMonth" to dayOfMonth,
                "occurredAtMillis" to safeMillis,
                "note" to (trimmedNote ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val batch = db.batch()
            batch.update(txDoc, updates)

            val oldSigned = if (existing.resolvedType() == TransactionType.INCOME) existing.amountCents else -existing.amountCents
            val newSigned = if (txType == TransactionType.INCOME) amountCents else -amountCents

            if (existing.accountId == newAccountId) {
                val netDelta = newSigned - oldSigned
                if (newAccountId.isNotEmpty() && netDelta != 0L) {
                    val accRef = accountsCol(uid).document(newAccountId)
                    if (accRef.get().await().exists()) {
                        batch.update(
                            accRef,
                            mapOf(
                                "balanceCents" to FieldValue.increment(netDelta),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                }
            } else {
                if (existing.accountId.isNotEmpty()) {
                    val oldRef = accountsCol(uid).document(existing.accountId)
                    if (oldRef.get().await().exists()) {
                        batch.update(
                            oldRef,
                            mapOf(
                                "balanceCents" to FieldValue.increment(-oldSigned),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                }
                if (newAccountId.isNotEmpty()) {
                    val newRef = accountsCol(uid).document(newAccountId)
                    if (newRef.get().await().exists()) {
                        batch.update(
                            newRef,
                            mapOf(
                                "balanceCents" to FieldValue.increment(newSigned),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, existing: FinanceTransaction): Result<Unit> {
        if (existing.id.isBlank()) {
            return Result.failure(IllegalArgumentException("Transaction ID is missing."))
        }
        val path = "users/$userId/transactions/${existing.id}"
        return try {
            val uid = requireUserId(userId)
            val txDoc = transactionsCol(uid).document(existing.id)
            val batch = db.batch()
            batch.delete(txDoc)

            if (existing.accountId.isNotEmpty()) {
                val accRef = accountsCol(uid).document(existing.accountId)
                if (accRef.get().await().exists()) {
                    val reverseDelta = if (existing.resolvedType() == TransactionType.INCOME) {
                        -existing.amountCents
                    } else {
                        existing.amountCents
                    }
                    batch.update(
                        accRef,
                        mapOf(
                            "balanceCents" to FieldValue.increment(reverseDelta),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- BUDGETS ---

    suspend fun upsertBudget(
        userId: String,
        monthKey: String,
        category: FinanceCategory,
        limitCents: Long,
    ): Result<Unit> {
        if (!category.forExpense) {
            return Result.failure(IllegalArgumentException("Budgets apply to expense categories only."))
        }
        if (!MONTH_REGEX.matches(monthKey)) {
            return Result.failure(IllegalArgumentException("Invalid month format."))
        }
        if (limitCents < 1L || limitCents > FinanceFormatters.MAX_CENTS) {
            return Result.failure(IllegalArgumentException("Budget limit must be greater than zero."))
        }
        val docId = "${monthKey}_${category.name}"
        val path = "users/$userId/budgets/$docId"
        return try {
            val uid = requireUserId(userId)
            val docRef = budgetsCol(uid).document(docId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "limitCents" to limitCents,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "category" to category.name,
                        "monthKey" to monthKey,
                        "limitCents" to limitCents,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit> {
        if (budgetId.isBlank()) {
            return Result.failure(IllegalArgumentException("Budget ID is missing."))
        }
        val path = "users/$userId/budgets/$budgetId"
        return try {
            val uid = requireUserId(userId)
            budgetsCol(uid).document(budgetId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SAVINGS GOALS ---

    suspend fun addGoal(
        userId: String,
        name: String,
        targetCents: Long,
        savedCents: Long,
        iconType: GoalIconType,
    ): Result<Unit> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || trimmedName.length > 80) {
            return Result.failure(IllegalArgumentException("Goal name must be 1 to 80 characters."))
        }
        if (targetCents < 1L || targetCents > FinanceFormatters.MAX_CENTS) {
            return Result.failure(IllegalArgumentException("Target must be greater than zero."))
        }
        if (savedCents < 0L || savedCents > FinanceFormatters.MAX_CENTS) {
            return Result.failure(IllegalArgumentException("Saved amount cannot be negative."))
        }
        var path = "users/$userId/goals"
        return try {
            val uid = requireUserId(userId)
            val docRef = goalsCol(uid).document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "name" to trimmedName,
                    "targetCents" to targetCents,
                    "savedCents" to savedCents,
                    "iconKey" to iconType.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGoal(
        userId: String,
        goalId: String,
        name: String,
        targetCents: Long,
        savedCents: Long,
        iconType: GoalIconType,
    ): Result<Unit> {
        if (goalId.isBlank()) {
            return Result.failure(IllegalArgumentException("Goal ID is missing."))
        }
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || trimmedName.length > 80) {
            return Result.failure(IllegalArgumentException("Goal name must be 1 to 80 characters."))
        }
        if (targetCents < 1L || targetCents > FinanceFormatters.MAX_CENTS) {
            return Result.failure(IllegalArgumentException("Target must be greater than zero."))
        }
        if (savedCents < 0L || savedCents > FinanceFormatters.MAX_CENTS) {
            return Result.failure(IllegalArgumentException("Saved amount cannot be negative."))
        }
        val path = "users/$userId/goals/$goalId"
        return try {
            val uid = requireUserId(userId)
            goalsCol(uid).document(goalId).update(
                mapOf(
                    "name" to trimmedName,
                    "targetCents" to targetCents,
                    "savedCents" to savedCents,
                    "iconKey" to iconType.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun contributeToGoal(
        userId: String,
        goalId: String,
        deltaCents: Long,
    ): Result<Unit> {
        if (goalId.isBlank()) {
            return Result.failure(IllegalArgumentException("Goal ID is missing."))
        }
        if (deltaCents < 1L || deltaCents > FinanceFormatters.MAX_CENTS) {
            return Result.failure(IllegalArgumentException("Contribution must be greater than zero."))
        }
        val path = "users/$userId/goals/$goalId"
        return try {
            val uid = requireUserId(userId)
            goalsCol(uid).document(goalId).update(
                mapOf(
                    "savedCents" to FieldValue.increment(deltaCents),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> {
        if (goalId.isBlank()) {
            return Result.failure(IllegalArgumentException("Goal ID is missing."))
        }
        val path = "users/$userId/goals/$goalId"
        return try {
            val uid = requireUserId(userId)
            goalsCol(uid).document(goalId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private companion object {
        val HEX_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
        val ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
        val MONTH_REGEX = Regex("^[0-9]{4}-[0-9]{2}$")
    }
}
