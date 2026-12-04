package com.moneyflow.data

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.DealKind
import com.moneyflow.data.model.MoneyOwner
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.BackupFormatException
import com.moneyflow.data.repository.BackupRepository
import com.moneyflow.data.repository.BudgetRepository
import com.moneyflow.data.repository.FamilyShareScope
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.RecurringRepository
import com.moneyflow.data.repository.SampleDataSeeder
import com.moneyflow.domain.backup.BackupCrypto
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The streamed backup writer/reader (3.5 perf) must keep the file readable by older app versions
 * (which parse it with `JSONObject`) and must read files written by older versions unchanged.
 */
@RunWith(RobolectricTestRunner::class)
class BackupFormatCompatTest {
  private val clock = FakeClock()
  private val pw = "가족비밀1234".toCharArray()
  private lateinit var db: AppDatabase
  private lateinit var repo: BackupRepository

  @Before fun setUp() = runBlocking {
    db = inMemoryDb()
    repo = BackupRepository(db, testSettingsRepository(), clock)
    val ledger = LedgerRepository(db, clock)
    val budgets = BudgetRepository(db)
    SampleDataSeeder(ledger, budgets, RecurringRepository(db, ledger, clock), clock).seed()
    val acc = ledger.getAccounts()
    // Awkward text and every nullable field set and unset.
    val tricky = listOf("따옴표 \" 역슬래시 \\ 슬래시 / 줄\n바꿈\t탭", "이모지 🍜☕️", "제어\u0001문자", "줄 구분  ", "</script>", "")
    db.backupDao().insertTransactions(tricky.mapIndexed { i, memo ->
      TransactionEntity(
        type = if (i % 2 == 0) TransactionType.EXPENSE else TransactionType.TRANSFER, amount = 1_000L * (i + 1) + Long.MAX_VALUE / 4,
        category = "기타", accountId = acc[0].id, accountName = memo, toAccountId = if (i % 2 == 1) acc[1].id else null,
        toAccountName = if (i % 2 == 1) acc[1].name else null, timestamp = clock.nowMillis() - i, memo = memo,
        source = TransactionSource.NOTIFICATION, dedupKey = if (i % 2 == 0) "k:$i:$memo" else null,
        owner = if (i % 3 == 0) MoneyOwner.PERSONAL else MoneyOwner.SHARED, dealKind = if (i == 1) DealKind.DUTCH else DealKind.NORMAL,
        splitPeople = if (i == 1) "지수,\"민준\"" else null, deletedAt = if (i == 2) clock.nowMillis() else null
      )
    })
  }

  @After fun tearDown() = db.close()

  /** Verbatim copy of the pre-3.5-perf `transactionJson` (what older versions wrote and read). */
  private fun legacyTransactionJson(t: TransactionEntity) = JSONObject()
    .put("id", t.id).put("type", t.type.name).put("amount", t.amount).put("category", t.category)
    .put("accountId", t.accountId).put("accountName", t.accountName)
    .put("toAccountId", t.toAccountId ?: JSONObject.NULL).put("toAccountName", t.toAccountName ?: JSONObject.NULL)
    .put("timestamp", t.timestamp).put("memo", t.memo).put("paymentMethod", t.paymentMethod)
    .put("isExcludedFromBudget", t.isExcludedFromBudget).put("source", t.source.name)
    .put("dedupKey", t.dedupKey ?: JSONObject.NULL).put("recurringId", t.recurringId ?: JSONObject.NULL)
    .put("goalId", t.goalId ?: JSONObject.NULL)
    .put("owner", t.owner.name).put("dealKind", t.dealKind.name)
    .put("splitPeople", t.splitPeople ?: JSONObject.NULL).put("deletedAt", t.deletedAt ?: JSONObject.NULL)

  private fun view(c: com.moneyflow.data.repository.BackupContent) = listOf(
    c.summary, c.deviceId, c.accounts, c.transactions, c.budgets, c.categoryBudgets, c.goals, c.recurring,
    c.cardProfiles, c.cardBenefits, c.categoryRules, c.userPrefs, c.familyScope, c.receivedDebtsInFile
  )
  private fun plain(file: ByteArray) = String(BackupCrypto.decrypt(file, pw), Charsets.UTF_8)
  private fun keys(o: JSONObject) = buildList { val k = o.keys(); while (k.hasNext()) add(k.next()) }
  private fun encrypt(o: JSONObject) = BackupCrypto.encrypt(o.toString().toByteArray(Charsets.UTF_8), pw)

  @Test fun newFile_parsesWithJsonObject_likeTheOldWriter() = runBlocking {
    val root = JSONObject(plain(repo.createBackup(pw, "t")))
    val txs = db.backupDao().transactions()
    val arr = root.getJSONArray("transactions")
    assertEquals(txs.size, arr.length())
    txs.forEachIndexed { i, t -> assertEquals(legacyTransactionJson(t).toString(), arr.getJSONObject(i).toString()) }
    assertEquals(
      listOf("deviceId", "format", "formatVersion", "dbVersion", "appVersion", "createdAt", "accounts", "transactions",
        "budgets", "categoryBudgets", "goals", "recurring", "cardProfiles", "cardBenefits", "categoryRules", "userPrefs"),
      keys(root)
    )
    val shared = JSONObject(plain(repo.createBackup(pw, "t", recordAsBackup = false, familyScope = FamilyShareScope.SHARED_ONLY)))
    assertEquals("familyScope", keys(shared).last())
    assertEquals(0, shared.getJSONArray("budgets").length())
  }

  @Test fun oldFile_readsTheSame() = runBlocking {
    val file = repo.createBackup(pw, "t")
    val legacy = JSONObject(plain(file)).put("transactions", JSONArray(db.backupDao().transactions().map(::legacyTransactionJson)))
    assertEquals(view(repo.readBackup(file, pw)), view(repo.readBackup(encrypt(legacy), pw)))
    assertEquals(db.backupDao().transactions(), repo.readBackup(encrypt(legacy), pw).transactions)
  }

  @Test fun headerAfterRecords_stillReads() = runBlocking {
    val file = repo.createBackup(pw, "t")
    val root = JSONObject(plain(file))
    val reordered = JSONObject().put("transactions", root.getJSONArray("transactions"))
    keys(root).filter { it != "transactions" }.forEach { reordered.put(it, root.get(it)) }
    assertEquals(view(repo.readBackup(file, pw)), view(repo.readBackup(encrypt(reordered), pw)))
  }

  @Test fun errors_keepTheirMessages() = runBlocking {
    val root = JSONObject(plain(repo.createBackup(pw, "t")))
    fun msg(o: ByteArray) = runCatching { repo.readBackup(o, pw) }.exceptionOrNull().let { (it as BackupFormatException).message }
    val broken = JSONObject(root.toString()).apply { getJSONArray("transactions").getJSONObject(0).remove("amount") }
    assertEquals("백업 파일 형식이 올바르지 않아요.", msg(encrypt(broken)))
    val newer = JSONObject(broken.toString()).put("formatVersion", 99)
    assertEquals("더 새로운 버전의 앱에서 만든 백업이에요. 앱을 업데이트한 뒤 다시 시도해 주세요.", msg(encrypt(newer)))
    assertEquals("머니플로우 백업 파일이 아니에요.", msg(encrypt(JSONObject(root.toString()).put("format", "other"))))
    val cut = root.toString().let { it.substring(0, it.length / 2) }
    assertEquals("백업 내용을 읽을 수 없어요.", msg(BackupCrypto.encrypt(cut.toByteArray(), pw)))
  }

  @Test fun emptyLedger_roundTrips() = runBlocking {
    val empty = inMemoryDb()
    try {
      val r = BackupRepository(empty, testSettingsRepository(), clock)
      val content = r.readBackup(r.createBackup(pw, "t"), pw)
      assertEquals(0, content.transactions.size)
      JSONObject(plain(r.createBackup(pw, "t")))
    } finally { empty.close() }
    Unit
  }
}
