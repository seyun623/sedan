package com.moneyflow.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.BudgetEntity
import com.moneyflow.data.model.CategoryBudgetEntity
import com.moneyflow.data.model.RecurringTransactionEntity
import com.moneyflow.data.model.SavingGoalEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
  @Query("SELECT * FROM accounts ORDER BY isFavorite DESC, id ASC")
  fun observeAll(): Flow<List<AccountEntity>>

  @Query("SELECT * FROM accounts ORDER BY isFavorite DESC, id ASC")
  suspend fun getAll(): List<AccountEntity>

  @Query("SELECT * FROM accounts WHERE id = :id")
  fun observeById(id: Long): Flow<AccountEntity?>

  @Query("SELECT * FROM accounts WHERE id = :id")
  suspend fun getById(id: Long): AccountEntity?

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(account: AccountEntity): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertAll(accounts: List<AccountEntity>): List<Long>

  @Update
  suspend fun update(account: AccountEntity)

  @Query("UPDATE accounts SET isFavorite = NOT isFavorite WHERE id = :accountId")
  suspend fun toggleFavorite(accountId: Long)

  @Query("UPDATE accounts SET balance = balance + :delta WHERE id = :accountId")
  suspend fun adjustBalance(accountId: Long, delta: Long)

  @Delete
  suspend fun delete(account: AccountEntity)

  @Query("SELECT COUNT(*) FROM accounts")
  suspend fun count(): Int
}

@Dao
interface TransactionDao {
  @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY timestamp DESC, id DESC")
  fun observeAll(): Flow<List<TransactionEntity>>

  @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND timestamp BETWEEN :start AND :end ORDER BY timestamp DESC, id DESC")
  fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>>

  @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY timestamp DESC, id DESC LIMIT :limit")
  fun observeRecent(limit: Int): Flow<List<TransactionEntity>>

  @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND (accountId = :accountId OR toAccountId = :accountId) ORDER BY timestamp DESC, id DESC")
  fun observeByAccount(accountId: Long): Flow<List<TransactionEntity>>

  /** One-shot read of every live record (not the shared live list, which can lag a just-committed write). */
  @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY timestamp DESC, id DESC")
  suspend fun getAllLive(): List<TransactionEntity>

  @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND timestamp BETWEEN :start AND :end ORDER BY timestamp DESC, id DESC")
  suspend fun getBetween(start: Long, end: Long): List<TransactionEntity>

  /** Parts of a split installment purchase (dedupKey = group or group#n). */
  @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND (dedupKey = :group OR dedupKey LIKE :group || '#%') ORDER BY timestamp")
  suspend fun getInstallmentGroup(group: String): List<TransactionEntity>

  /** Category change only (no balance effect). */
  @Query("UPDATE transactions SET category = :category WHERE id IN (:ids)")
  suspend fun setCategory(ids: List<Long>, category: String)

  @Query("SELECT MIN(timestamp) FROM transactions WHERE deletedAt IS NULL")
  suspend fun earliestTimestamp(): Long?

  @Query("SELECT * FROM transactions WHERE id = :id")
  suspend fun getById(id: Long): TransactionEntity?

  @Query("SELECT * FROM transactions WHERE id = :id")
  fun observeById(id: Long): Flow<TransactionEntity?>

  @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :accountId OR toAccountId = :accountId")
  suspend fun countByAccount(accountId: Long): Int

  /** Records not in the trash (what the user is told about when deleting an account). */
  @Query("SELECT COUNT(*) FROM transactions WHERE (accountId = :accountId OR toAccountId = :accountId) AND deletedAt IS NULL")
  suspend fun countLiveByAccount(accountId: Long): Int

  @Query("SELECT * FROM transactions WHERE accountId = :accountId OR toAccountId = :accountId")
  suspend fun getByAccount(accountId: Long): List<TransactionEntity>

  @Query("SELECT * FROM transactions WHERE goalId = :goalId")
  suspend fun getByGoal(goalId: Long): List<TransactionEntity>

  /** 살아 있거나 휴지통에 있는 내역, 또는 휴지통에서 완전히 지운 내역([com.moneyflow.data.model.PurgedKeyEntity])의 수. */
  @Query("SELECT (SELECT COUNT(*) FROM transactions WHERE dedupKey = :key) + (SELECT COUNT(*) FROM purged_keys WHERE dedupKey = :key)")
  suspend fun countByDedupKey(key: String): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPurgedKeys(keys: List<com.moneyflow.data.model.PurgedKeyEntity>)

  @Query("DELETE FROM purged_keys WHERE purgedAt < :cutoff")
  suspend fun deletePurgedKeysBefore(cutoff: Long): Int

  @Query("SELECT dedupKey FROM transactions WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff AND dedupKey IS NOT NULL")
  suspend fun deletedKeysBefore(cutoff: Long): List<String>

  /** Auto-captured candidates around a time, used for cross-source duplicate detection. */
  @Query(
    """
    SELECT * FROM transactions
    WHERE type = :type AND amount = :amount
      AND timestamp BETWEEN :from AND :to
      AND source IN ('NOTIFICATION', 'SMS')
      AND deletedAt IS NULL
    """
  )
  suspend fun findAutoCapturedNear(type: TransactionType, amount: Long, from: Long, to: Long): List<TransactionEntity>

  /** '중복 같아요'로 표시된 살아 있는 자동 기록 (먼저 기록된 쪽은 [TransactionEntity.dupOfId]). */
  @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND dupOfId IS NOT NULL ORDER BY timestamp DESC, id DESC")
  fun observeSuspectedDuplicates(): Flow<List<TransactionEntity>>

  /** '둘 다 맞아요': 표시를 지운다 (다시 표시되지 않는다: 표시는 기록하는 순간에만 붙는다). */
  @Query("UPDATE transactions SET dupOfId = NULL WHERE id = :id")
  suspend fun clearDupOf(id: Long)

  /** The record [id] went to the trash: nothing is '중복 같아요' with it any more. */
  @Query("UPDATE transactions SET dupOfId = NULL WHERE dupOfId = :id")
  suspend fun clearDupOfPointingTo(id: Long)

  /** Existing transactions of an account in a time range (duplicate check for card imports). */
  @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND accountId = :accountId AND timestamp BETWEEN :from AND :to")
  suspend fun getForAccountBetween(accountId: Long, from: Long, to: Long): List<TransactionEntity>

  /** Purchases of an account already moved to the trash in a time range (a cancellation already applied). */
  @Query("SELECT * FROM transactions WHERE deletedAt IS NOT NULL AND accountId = :accountId AND type = 'EXPENSE' AND amount = :amount AND timestamp BETWEEN :from AND :to")
  suspend fun getTrashedExpensesForAccount(accountId: Long, amount: Long, from: Long, to: Long): List<TransactionEntity>

  /** Original purchase candidates for a cancellation (most recent first). */
  @Query(
    """
    SELECT * FROM transactions
    WHERE type = 'EXPENSE' AND amount = :amount AND timestamp BETWEEN :from AND :to AND deletedAt IS NULL
    ORDER BY timestamp DESC
    """
  )
  suspend fun findExpensesForCancel(amount: Long, from: Long, to: Long): List<TransactionEntity>

  /**
   * Category last used for this merchant/sender (memo starting with it), so a category the user
   * corrected once is reused for later auto-captured payments from the same place.
   */
  @Query(
    """
    SELECT category FROM transactions
    WHERE deletedAt IS NULL AND type = :type AND (memo = :merchant OR memo LIKE :merchant || ' (%' OR memo LIKE :merchant || ' · %')
    ORDER BY timestamp DESC, id DESC LIMIT 1
    """
  )
  suspend fun lastCategoryFor(type: TransactionType, merchant: String): String?

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(tx: TransactionEntity): Long

  @Update
  suspend fun update(tx: TransactionEntity)

  @Delete
  suspend fun delete(tx: TransactionEntity)

  @Query("UPDATE transactions SET accountName = :name WHERE accountId = :accountId")
  suspend fun renameAccount(accountId: Long, name: String)

  @Query("UPDATE transactions SET toAccountName = :name WHERE toAccountId = :accountId")
  suspend fun renameToAccount(accountId: Long, name: String)

  @Query("SELECT COUNT(*) FROM transactions WHERE deletedAt IS NULL")
  suspend fun count(): Int

  // ---- 휴지통 ----
  @Query("SELECT * FROM transactions WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id DESC")
  fun observeDeleted(): Flow<List<TransactionEntity>>

  @Query("SELECT * FROM transactions WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff")
  suspend fun getDeletedBefore(cutoff: Long): List<TransactionEntity>

  @Query("DELETE FROM transactions WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff")
  suspend fun purgeDeletedBefore(cutoff: Long): Int

  /** Recent names used for 더치페이 (newest first). */
  @Query("SELECT splitPeople FROM transactions WHERE splitPeople IS NOT NULL AND splitPeople != '' ORDER BY timestamp DESC LIMIT 30")
  suspend fun recentSplitPeople(): List<String>
}

@Dao
interface BudgetDao {
  @Query("SELECT * FROM budgets ORDER BY monthKey")
  fun observeAllBudgets(): Flow<List<BudgetEntity>>

  @Query("SELECT * FROM category_budgets")
  fun observeAllCategoryBudgets(): Flow<List<CategoryBudgetEntity>>

  @Query("SELECT * FROM budgets WHERE monthKey = :monthKey")
  suspend fun getBudget(monthKey: String): BudgetEntity?

  /** Most recent budget at or before the given month (used to carry budgets forward). */
  @Query("SELECT * FROM budgets WHERE monthKey <= :monthKey ORDER BY monthKey DESC LIMIT 1")
  suspend fun getLatestBudgetUpTo(monthKey: String): BudgetEntity?

  @Query("SELECT * FROM category_budgets WHERE monthKey = :monthKey")
  fun observeCategoryBudgets(monthKey: String): Flow<List<CategoryBudgetEntity>>

  @Query("SELECT * FROM category_budgets WHERE monthKey = :monthKey")
  suspend fun getCategoryBudgets(monthKey: String): List<CategoryBudgetEntity>

  @Query("DELETE FROM budgets WHERE monthKey = :monthKey")
  suspend fun deleteBudget(monthKey: String)

  @Query("INSERT INTO budgets(monthKey, totalBudget) VALUES(:monthKey, :total) ON CONFLICT(monthKey) DO UPDATE SET totalBudget = excluded.totalBudget")
  suspend fun upsertBudget(monthKey: String, total: Long)

  @Query("DELETE FROM category_budgets WHERE monthKey = :monthKey")
  suspend fun clearCategoryBudgets(monthKey: String)

  @Upsert
  suspend fun upsertCategoryBudgets(items: List<CategoryBudgetEntity>)
}

@Dao
interface SavingGoalDao {
  @Query("SELECT * FROM saving_goals ORDER BY id ASC")
  fun observeAll(): Flow<List<SavingGoalEntity>>

  @Query("SELECT * FROM saving_goals WHERE id = :id")
  suspend fun getById(id: Long): SavingGoalEntity?

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(goal: SavingGoalEntity): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertAll(goals: List<SavingGoalEntity>)

  @Update
  suspend fun update(goal: SavingGoalEntity)

  @Query("UPDATE saving_goals SET currentAmount = currentAmount + :delta WHERE id = :goalId")
  suspend fun adjustAmount(goalId: Long, delta: Long)

  @Delete
  suspend fun delete(goal: SavingGoalEntity)
}

@Dao
interface RecurringTransactionDao {
  @Query("SELECT * FROM recurring_transactions ORDER BY dayOfMonth ASC, id ASC")
  fun observeAll(): Flow<List<RecurringTransactionEntity>>

  @Query("SELECT * FROM recurring_transactions WHERE isActive = 1 ORDER BY dayOfMonth ASC, id ASC")
  suspend fun getActive(): List<RecurringTransactionEntity>

  @Query("SELECT * FROM recurring_transactions WHERE id = :id")
  suspend fun getById(id: Long): RecurringTransactionEntity?

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(item: RecurringTransactionEntity): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertAll(items: List<RecurringTransactionEntity>)

  @Update
  suspend fun update(item: RecurringTransactionEntity)

  @Delete
  suspend fun delete(item: RecurringTransactionEntity)

  /**
   * Marks [monthKey] executed only if it has not been executed yet (compare-and-set).
   * Returns the number of rows changed: 1 means this caller owns the execution.
   */
  @Query(
    """
    UPDATE recurring_transactions SET lastExecutedMonth = :monthKey
    WHERE id = :id AND (lastExecutedMonth IS NULL OR lastExecutedMonth < :monthKey)
    """
  )
  suspend fun markExecutedIfNewer(id: Long, monthKey: String): Int

  @Query("UPDATE recurring_transactions SET isActive = :isActive WHERE id = :id")
  suspend fun setActive(id: Long, isActive: Boolean)

  @Query("UPDATE recurring_transactions SET accountName = :name WHERE accountId = :accountId")
  suspend fun renameAccount(accountId: Long, name: String)

  @Query("DELETE FROM recurring_transactions WHERE accountId = :accountId")
  suspend fun deleteByAccount(accountId: Long)

  @Query("SELECT COUNT(*) FROM recurring_transactions WHERE accountId = :accountId")
  suspend fun countByAccount(accountId: Long): Int
}
