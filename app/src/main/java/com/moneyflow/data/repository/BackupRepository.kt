package com.moneyflow.data.repository

import androidx.room.withTransaction
import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.BenefitKind
import com.moneyflow.data.model.BudgetEntity
import com.moneyflow.data.model.CardBenefitEntity
import com.moneyflow.data.model.CardProfileEntity
import com.moneyflow.data.model.CategoryBudgetEntity
import com.moneyflow.data.model.RecurringTransactionEntity
import com.moneyflow.data.model.SavingGoalEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType
import com.moneyflow.domain.AppClock
import android.util.JsonReader
import android.util.JsonToken
import android.util.JsonWriter
import com.moneyflow.domain.backup.BackupCrypto
import com.moneyflow.domain.backup.NotABackupFileException
import com.moneyflow.domain.backup.WrongPasswordException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import javax.inject.Inject
import javax.inject.Singleton

class BackupFormatException(message: String) : Exception(message)

/** What a backup file contains (shown before restoring). */
data class BackupSummary(
  val createdAt: Long,
  val appVersion: String,
  val accountCount: Int,
  val transactionCount: Int,
  val goalCount: Int,
  val recurringCount: Int
)

/** A decrypted, parsed and validated backup ready to restore. */
class BackupContent internal constructor(
  val summary: BackupSummary,
  /** Install id of the phone that made the backup ("" for backups before 2.0). */
  val deviceId: String = "",
  internal val accounts: List<AccountEntity>,
  internal val transactions: List<TransactionEntity>,
  internal val budgets: List<BudgetEntity>,
  internal val categoryBudgets: List<CategoryBudgetEntity>,
  internal val goals: List<SavingGoalEntity>,
  internal val recurring: List<RecurringTransactionEntity>,
  internal val cardProfiles: List<CardProfileEntity> = emptyList(),
  internal val cardBenefits: List<CardBenefitEntity> = emptyList(),
  internal val categoryRules: List<com.moneyflow.data.model.CategoryRuleEntity> = emptyList(),
  /** 3.5: 사람의 설정 (칭호·점수 꾸미기·혼자/가족/부부 등). 그 전 백업은 null. */
  internal val userPrefs: UserPrefs? = null,
  /** 3.5: 가족 공유용으로 걸러 만든 파일이면 그 범위 (전체 백업은 null). 이 파일로 복원하면 빠진 기록이 있다. */
  val familyScope: FamilyShareScope? = null,
  /** 이 파일에 담긴 '받았어요' 표시. null = 담기지 않음 (3.5 전 파일, 또는 '생활비만' 가족 파일). */
  internal val receivedDebtsInFile: Set<String>? = null
)

/**
 * 가족 파일에 담을 내역 (올리는 휴대폰에서 거른다). 휴지통은 언제나 빼고,
 * [FamilyShareScope.SHARED_ONLY]면 '내 돈' 내역을 빼고 남은 내역의 함께한 사람 이름도 지운다.
 */
internal fun familyShareTransactions(all: List<TransactionEntity>, scope: FamilyShareScope): List<TransactionEntity> {
  val live = all.filter { it.deletedAt == null }
  return when (scope) {
    FamilyShareScope.ALL -> live
    // 생활비만: 가족 화면이 쓰는 것(종류·금액·카테고리·시각·메모·무슨 거래)만 남기고, 계좌 이름·결제 수단·
    // 이체(계좌 사이 이동)·중복 키·고정 거래/목표 연결·함께한 사람 이름은 뺀다.
    FamilyShareScope.SHARED_ONLY -> live
      .filter { it.owner != com.moneyflow.data.model.MoneyOwner.PERSONAL && it.type != TransactionType.TRANSFER }
      .map {
        it.copy(
          splitPeople = null, accountName = "", toAccountId = null, toAccountName = null, paymentMethod = "",
          dedupKey = null, recurringId = null, goalId = null, dupOfId = null
        )
      }
  }
}

/**
 * '생활비만' 가족 파일의 계좌: 파일 형식(거래마다 계좌가 있어야 함)을 지키려고 쓰인 계좌 번호만 남기고,
 * 이름·은행·계좌번호·잔액·색은 모두 지운다. 예전 앱도 이 파일을 그대로 읽을 수 있다.
 */
internal fun familyPlaceholderAccounts(accounts: List<AccountEntity>, used: Set<Long>): List<AccountEntity> =
  accounts.filter { it.id in used }.map { AccountEntity(id = it.id, name = "가족 공유", bankName = "", accountType = AccountType.BANK, balance = 0) }

/**
 * Full backup / restore of the ledger as a single password-encrypted file.
 *
 * Everything (accounts with their balances, transactions, budgets, goals, recurring items) is
 * copied as-is with original ids, so relationships and balances are restored exactly; no balance
 * effects are re-applied. App settings (PIN, theme, auto-capture switches) are device-specific
 * and are not part of the backup; the person's own choices (3.5: 칭호, 점수 꾸미기, 혼자/가족/부부,
 * 비상금 계좌) are, see [UserPrefs].
 */
@Singleton
class BackupRepository @Inject constructor(
  private val db: AppDatabase,
  private val settings: SettingsRepository,
  private val clock: AppClock
) {
  private val dao = db.backupDao()

  /** Creates the encrypted backup file contents. */
  /**
   * @param familyScope 가족 공유 파일로 만들 때의 범위 ([familyShareTransactions]). null = 전체 백업.
   */
  suspend fun createBackup(
    password: CharArray,
    appVersion: String,
    recordAsBackup: Boolean = true,
    familyScope: FamilyShareScope? = null
  ): ByteArray = coroutineScope {
    // PBKDF2 (~0.2 s) needs only the password and a salt: derive the key while the records are read and written.
    val salt = BackupCrypto.newSalt()
    val key = async(Dispatchers.Default) { BackupCrypto.deriveKey(password, salt) }
    val deviceId = settings.installId()
    val sharedOnly = familyScope == FamilyShareScope.SHARED_ONLY
    val prefs = if (sharedOnly) null else UserPrefs.of(settings.current())
    // Read everything in one transaction (a consistent snapshot); the JSON is written outside it.
    val snap = db.withTransaction {
      val txs = dao.transactions().let { all -> familyScope?.let { familyShareTransactions(all, it) } ?: all }
      val accounts = dao.accounts().let { all -> if (sharedOnly) familyPlaceholderAccounts(all, txs.map { it.accountId }.toSet()) else all }
      val rest = JSONObject()
        // '생활비만' 가족 파일에는 예산·고정 거래·카드·분류 규칙·사람 설정을 담지 않는다 (가족 화면이 쓰지 않음).
        .put("budgets", JSONArray(if (sharedOnly) emptyList() else dao.budgets().map { JSONObject().put("id", it.id).put("monthKey", it.monthKey).put("totalBudget", it.totalBudget) }))
        .put("categoryBudgets", JSONArray(if (sharedOnly) emptyList() else dao.categoryBudgets().map {
          JSONObject().put("monthKey", it.monthKey).put("category", it.category).put("limitAmount", it.limitAmount)
        }))
        // 저축 목표는 '함께 모으는 목표'(같은 이름끼리 합산)에 쓰여 이름·금액·날짜만 남긴다.
        .put("goals", JSONArray(dao.goals().map { if (sharedOnly) goalJson(it).apply { remove("iconEmoji"); remove("colorHex") } else goalJson(it) }))
        .put("recurring", JSONArray(if (sharedOnly) emptyList() else dao.recurring().map(::recurringJson)))
        .put("cardProfiles", JSONArray(if (sharedOnly) emptyList() else db.cardDao().getProfiles().map {
          JSONObject().put("accountId", it.accountId).put("performanceTarget", it.performanceTarget)
            .put("cycleStartDay", it.cycleStartDay).put("excludedCategories", it.excludedCategories).put("excludedKeywords", it.excludedKeywords)
        }))
        .put("cardBenefits", JSONArray(if (sharedOnly) emptyList() else db.cardDao().getBenefits().map {
          JSONObject().put("id", it.id).put("accountId", it.accountId).put("title", it.title).put("category", it.category ?: JSONObject.NULL)
            .put("merchantKeywords", it.merchantKeywords).put("kind", it.kind.name).put("value", it.value).put("monthlyCap", it.monthlyCap)
            .put("minPerformance", it.minPerformance).put("minAmount", it.minAmount).put("isActive", it.isActive)
        }))
        .put("categoryRules", JSONArray(if (sharedOnly) emptyList() else db.ruleDao().getAll().map {
          JSONObject().put("id", it.id).put("keyword", it.keyword).put("action", it.action.name).put("category", it.category)
        }))
        // 받을 돈 표시는 사람 이름이 들어 있어 '생활비만'일 때는 아예 담지 않는다 (가족 화면: "상대 휴대폰에서 표시").
        .apply { prefs?.let { put("userPrefs", userPrefsJson(it)) } }
        .apply { familyScope?.let { put("familyScope", it.name) } }
      Triple(accounts, txs, rest)
    }
    val (accounts, txs, rest) = snap
    val createdAt = clock.nowMillis()
    val bytes = withContext(Dispatchers.Default) {
      // The records are most of the file: write them in parallel chunks (bare `{…},{…}` pieces),
      // then stream header + chunks + the small sections straight into gzip. No JSON tree for the
      // records and no one big string. Key order matters to [readBackup]: format/formatVersion/
      // dbVersion come before "transactions".
      val chunkSize = maxOf(2_000, txs.size / Runtime.getRuntime().availableProcessors().coerceAtLeast(1) + 1)
      val chunks = txs.chunked(chunkSize).map { part ->
        async { jsonBytes { w -> w.beginArray(); part.forEach { writeTransaction(w, it) }; w.endArray() }.let { it.copyOfRange(1, it.size - 1) } }
      }
      val head = jsonBytes { w ->
        w.beginObject()
        w.name("deviceId").value(deviceId)
        w.name("format").value(FORMAT)
        w.name("formatVersion").value(FORMAT_VERSION.toLong())
        w.name("dbVersion").value(AppDatabase.VERSION.toLong())
        w.name("appVersion").value(appVersion)
        w.name("createdAt").value(createdAt)
        w.name("accounts").beginArray(); accounts.forEach { BackupJson.write(w, accountJson(it)) }; w.endArray()
        w.endObject()
      }
      val tail = jsonBytes { w -> BackupJson.write(w, rest) }
      val parts = chunks.map { it.await() }
      val compressed = BackupCrypto.gzipStream { out ->
        out.write(head, 0, head.size - 1) // without the closing '}'
        out.write(",\"transactions\":[".toByteArray())
        parts.forEachIndexed { i, p -> if (i > 0) out.write(','.code); out.write(p) }
        out.write(']'.code)
        if (tail.size > 2) { out.write(','.code); out.write(tail, 1, tail.size - 1) } else out.write('}'.code)
      }
      BackupCrypto.seal(compressed, salt, key.await())
    }
    if (recordAsBackup) settings.setLastBackupAt(clock.nowMillis())
    bytes
  }

  /**
   * Name of the family member whose phone made this backup, when it is one of the family copies
   * loaded on this phone (restoring it would replace my records with theirs).
   */
  suspend fun familyMemberOf(content: BackupContent): String? =
    content.deviceId.takeIf { it.isNotEmpty() && it != settings.installId() }
      ?.let { db.familyDao().byDevice(it)?.name }

  /** Decrypts and validates a backup file. Throws WrongPasswordException / NotABackupFileException / BackupFormatException. */
  /**
   * @param newerDbOk read a file from a newer app whose JSON layout is unchanged (family view: only
   *   records are read, and a database version bump usually just adds a column).
   */
  fun readBackup(file: ByteArray, password: CharArray, newerDbOk: Boolean = false): BackupContent {
    fun headerOk(root: JSONObject) = root.optString("format") == FORMAT &&
      !(root.optInt("formatVersion") > FORMAT_VERSION || (!newerDbOk && root.optInt("dbVersion") > AppDatabase.VERSION))
    // Read as a stream: the records become entities one by one instead of one big string plus a
    // JSON tree of every record. Only when the header keys came first (every file this app wrote)
    // and passed; otherwise the records are kept as JSON and checked below exactly as before.
    val root = JSONObject()
    var streamed: ArrayList<TransactionEntity>? = null
    var badRecord = false
    try {
      BackupCrypto.open(file, password).use { input ->
        val r = JsonReader(BufferedReader(InputStreamReader(input, Charsets.UTF_8), 64 * 1024))
        r.beginObject()
        while (r.hasNext()) {
          val name = r.nextName()
          if (name == "transactions" && r.peek() == JsonToken.BEGIN_ARRAY && headerOk(root)) {
            val list = ArrayList<TransactionEntity>()
            r.beginArray()
            while (r.hasNext()) {
              val o = BackupJson.readObject(r)
              if (!badRecord) runCatching { parseTransaction(o) }.onSuccess { list += it }.onFailure { badRecord = true }
            }
            r.endArray()
            streamed = list
          } else {
            root.put(name, BackupJson.read(r))
          }
        }
        r.endObject()
      }
    } catch (e: WrongPasswordException) {
      throw e
    } catch (e: NotABackupFileException) {
      throw e
    } catch (e: Exception) {
      throw BackupFormatException("백업 내용을 읽을 수 없어요.")
    }
    if (root.optString("format") != FORMAT) throw BackupFormatException("머니플로우 백업 파일이 아니에요.")
    if (!headerOk(root)) {
      throw BackupFormatException("더 새로운 버전의 앱에서 만든 백업이에요. 앱을 업데이트한 뒤 다시 시도해 주세요.")
    }
    try {
      val accounts = root.getJSONArray("accounts").objects().map(::parseAccount)
      if (badRecord) throw BackupFormatException("백업 파일 형식이 올바르지 않아요.")
      val transactions: List<TransactionEntity> = streamed ?: root.getJSONArray("transactions").objects().map(::parseTransaction)
      val budgets = root.getJSONArray("budgets").objects().map {
        BudgetEntity(id = it.getLong("id"), monthKey = it.getString("monthKey"), totalBudget = it.getLong("totalBudget"))
      }
      val categoryBudgets = root.getJSONArray("categoryBudgets").objects().map {
        CategoryBudgetEntity(it.getString("monthKey"), it.getString("category"), it.getLong("limitAmount"))
      }
      val goals = root.getJSONArray("goals").objects().map(::parseGoal)
      val recurring = root.getJSONArray("recurring").objects().map(::parseRecurring)
      // Added in database v4; older backups simply have none.
      val cardProfiles = root.optJSONArray("cardProfiles")?.objects().orEmpty().map {
        CardProfileEntity(it.getLong("accountId"), it.getLong("performanceTarget"), it.optInt("cycleStartDay", 1),
          it.optString("excludedCategories"), it.optString("excludedKeywords"))
      }
      val cardBenefits = root.optJSONArray("cardBenefits")?.objects().orEmpty().map {
        CardBenefitEntity(
          id = it.getLong("id"), accountId = it.getLong("accountId"), title = it.getString("title"),
          category = it.optStringOrNull("category"), merchantKeywords = it.optString("merchantKeywords"),
          kind = enumOf(it.optString("kind", "PERCENT"), BenefitKind.PERCENT), value = it.getLong("value"),
          monthlyCap = it.optLong("monthlyCap"), minPerformance = it.optLong("minPerformance"),
          minAmount = it.optLong("minAmount"), isActive = it.optBoolean("isActive", true)
        )
      }

      // Added in database v5.
      val categoryRules = root.optJSONArray("categoryRules")?.objects().orEmpty().map {
        com.moneyflow.data.model.CategoryRuleEntity(
          id = it.getLong("id"), keyword = it.getString("keyword"),
          action = enumOf(it.optString("action", "CATEGORY"), com.moneyflow.data.model.RuleAction.CATEGORY),
          category = it.optString("category")
        )
      }

      // Added in 3.5; older backups have none (settings on this phone stay as they are).
      val userPrefs = root.optJSONObject("userPrefs")?.let(::parseUserPrefs)

      val accountIds = accounts.map { it.id }.toSet()
      if (transactions.any { it.accountId !in accountIds || (it.toAccountId != null && it.toAccountId !in accountIds) }) {
        throw BackupFormatException("백업 파일의 거래와 계좌 정보가 맞지 않아요.")
      }
      return BackupContent(
        summary = BackupSummary(
          createdAt = root.getLong("createdAt"),
          appVersion = root.optString("appVersion"),
          accountCount = accounts.size,
          transactionCount = transactions.count { it.deletedAt == null },
          goalCount = goals.size,
          recurringCount = recurring.size
        ),
        deviceId = root.optString("deviceId"),
        accounts = accounts,
        transactions = transactions,
        budgets = budgets,
        categoryBudgets = categoryBudgets,
        goals = goals,
        recurring = recurring,
        cardProfiles = cardProfiles,
        cardBenefits = cardBenefits,
        categoryRules = categoryRules,
        userPrefs = userPrefs,
        receivedDebtsInFile = userPrefs?.receivedDebts?.takeIf { root.optJSONObject("userPrefs")?.has("receivedDebts") == true },
        familyScope = root.optString("familyScope").takeIf { it.isNotEmpty() }?.let { v -> FamilyShareScope.entries.firstOrNull { it.name == v } }
      )
    } catch (e: BackupFormatException) {
      throw e
    } catch (e: Exception) {
      throw BackupFormatException("백업 파일 형식이 올바르지 않아요.")
    }
  }

  /** Replaces ALL current data with the backup, in one transaction (all or nothing). */
  suspend fun restore(content: BackupContent) {
    // '생활비만' 가족 파일은 잔액·계좌·예산이 지워진 공유용 파일이라 내 가계부로 되살리면 기록이 망가진다.
    if (content.familyScope == FamilyShareScope.SHARED_ONLY) {
      throw BackupFormatException("가족 공유용 '생활비만' 파일이라 이 휴대폰 기록으로 되살릴 수 없어요. 백업 파일(전체 → 백업)로 복원해 주세요.")
    }
    db.withTransaction {
      db.cardDao().clearBenefits()
      db.cardDao().clearProfiles()
      db.ruleDao().clear()
      dao.clearTransactions()
      dao.clearRecurring()
      dao.clearGoals()
      dao.clearCategoryBudgets()
      dao.clearBudgets()
      dao.clearAccounts()
      dao.insertAccounts(content.accounts)
      dao.insertTransactions(content.transactions)
      dao.insertBudgets(content.budgets)
      dao.insertCategoryBudgets(content.categoryBudgets)
      dao.insertGoals(content.goals)
      dao.insertRecurring(content.recurring)
      db.cardDao().insertProfiles(content.cardProfiles)
      db.cardDao().insertBenefits(content.cardBenefits)
      db.ruleDao().insertAll(content.categoryRules)
      // This phone becomes the backup's person: a family-member copy of that person (loaded
      // earlier from the family folder) would count their records twice.
      if (content.deviceId.isNotEmpty()) db.familyDao().byDevice(content.deviceId)?.let { m ->
        db.familyDao().clearGoals(m.id)
        db.familyDao().clearTransactions(m.id)
        db.familyDao().deleteMember(m.id)
      }
    }
    // Card bills and 실적 figures are kept per account id, which now names other accounts.
    settings.clearCardFigures()
    // The same person on a new phone: family members' copies of this person keep updating in place.
    if (content.deviceId.isNotEmpty()) settings.setInstallId(content.deviceId)
    // The default auto-capture account may not exist in the restored data.
    val defaultId = settings.current().autoCaptureDefaultAccountId
    if (defaultId != null && content.accounts.none { it.id == defaultId }) settings.setDefaultCaptureAccount(null)
    content.userPrefs?.let { settings.restoreUserPrefs(it, content.accounts.map { a -> a.id }.toSet()) }
  }

  private fun userPrefsJson(p: UserPrefs, includeReceived: Boolean = true) = JSONObject()
    .put("householdMode", p.householdMode?.name ?: JSONObject.NULL)
    .put("coupleHomeCombined", p.coupleHomeCombined)
    .put("homeScoreHidden", p.homeScoreHidden)
    .put("recapDismissedMonth", p.recapDismissedMonth ?: JSONObject.NULL)
    .put("emergencyAccountIds", JSONArray(p.emergencyAccountIds.sorted()))
    .put("titlesUnlocked", JSONArray(com.moneyflow.domain.Titles.encode(p.titlesUnlocked).sorted()))
    .put("titlesSeen", JSONArray(p.titlesSeen.sorted()))
    .put("scoreGauge", p.scoreGauge.name)
    .put("scoreAccent", p.scoreAccent.name)
    .put("scoreFrame", p.scoreFrame.name)
    .apply { if (includeReceived) put("receivedDebts", JSONArray(p.receivedDebts.sorted())) }

  private fun parseUserPrefs(o: JSONObject): UserPrefs {
    fun strings(key: String) = o.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.get(it).toString() } }.orEmpty()
    return UserPrefs(
      householdMode = o.optStringOrNull("householdMode")?.let { v -> HouseholdMode.entries.firstOrNull { it.name == v } },
      coupleHomeCombined = o.optBoolean("coupleHomeCombined", false),
      homeScoreHidden = o.optBoolean("homeScoreHidden", false),
      recapDismissedMonth = o.optStringOrNull("recapDismissedMonth"),
      emergencyAccountIds = strings("emergencyAccountIds").mapNotNull { it.toLongOrNull() }.toSet(),
      titlesUnlocked = com.moneyflow.domain.Titles.decode(strings("titlesUnlocked").toSet()),
      titlesSeen = strings("titlesSeen").mapNotNull { it.toIntOrNull() }.toSet(),
      scoreGauge = enumOf(o.optString("scoreGauge", "HALF"), com.moneyflow.domain.GaugeStyle.HALF),
      scoreAccent = enumOf(o.optString("scoreAccent", "BLUE"), com.moneyflow.domain.ScoreAccent.BLUE),
      scoreFrame = enumOf(o.optString("scoreFrame", "NONE"), com.moneyflow.domain.CardFrame.NONE),
      receivedDebts = strings("receivedDebts").toSet()
    )
  }

  // ---- JSON mapping ------------------------------------------------------------------------

  private fun accountJson(a: AccountEntity) = JSONObject()
    .put("id", a.id).put("name", a.name).put("bankName", a.bankName).put("accountType", a.accountType.name)
    .put("accountNumber", a.accountNumber).put("balance", a.balance).put("colorHex", a.colorHex)
    .put("isFavorite", a.isFavorite).put("isDebt", a.isDebt).put("paymentDay", a.paymentDay)

  private fun parseAccount(o: JSONObject) = AccountEntity(
    id = o.getLong("id"), name = o.getString("name"), bankName = o.getString("bankName"),
    accountType = enumOf(o.getString("accountType"), AccountType.BANK),
    accountNumber = o.optString("accountNumber"), balance = o.getLong("balance"),
    colorHex = o.optLong("colorHex", 0xFF0064FF), isFavorite = o.optBoolean("isFavorite"), isDebt = o.optBoolean("isDebt"),
    paymentDay = o.optInt("paymentDay", 0).coerceIn(0, 31)
  )

  private inline fun jsonBytes(write: (JsonWriter) -> Unit): ByteArray {
    val out = java.io.ByteArrayOutputStream(64 * 1024)
    val w = JsonWriter(BufferedWriter(OutputStreamWriter(out, Charsets.UTF_8), 64 * 1024))
    write(w)
    w.flush()
    return out.toByteArray()
  }

  /** One record, same keys and order as the old `transactionJson` (JSONObject) wrote. */
  private fun writeTransaction(w: JsonWriter, t: TransactionEntity) {
    w.beginObject()
    w.name("id").value(t.id).name("type").value(t.type.name).name("amount").value(t.amount).name("category").value(t.category)
    w.name("accountId").value(t.accountId).name("accountName").value(t.accountName)
    w.name("toAccountId"); t.toAccountId?.let { w.value(it) } ?: w.nullValue()
    w.name("toAccountName").value(t.toAccountName)
    w.name("timestamp").value(t.timestamp).name("memo").value(t.memo).name("paymentMethod").value(t.paymentMethod)
    w.name("isExcludedFromBudget").value(t.isExcludedFromBudget).name("source").value(t.source.name)
    w.name("dedupKey").value(t.dedupKey)
    w.name("recurringId"); t.recurringId?.let { w.value(it) } ?: w.nullValue()
    w.name("goalId"); t.goalId?.let { w.value(it) } ?: w.nullValue()
    w.name("owner").value(t.owner.name).name("dealKind").value(t.dealKind.name)
    w.name("splitPeople").value(t.splitPeople)
    w.name("deletedAt"); t.deletedAt?.let { w.value(it) } ?: w.nullValue()
    // v13 '중복 같아요': only on flagged records, at the end, so every other record is byte-for-byte what
    // older versions wrote (they ignore the extra key).
    t.dupOfId?.let { w.name("dupOfId").value(it) }
    w.endObject()
  }

  private fun parseTransaction(o: JSONObject) = TransactionEntity(
    id = o.getLong("id"), type = enumOf(o.getString("type"), TransactionType.EXPENSE),
    amount = o.getLong("amount"), category = o.getString("category"),
    accountId = o.getLong("accountId"), accountName = o.optString("accountName"),
    toAccountId = o.optLongOrNull("toAccountId"), toAccountName = o.optStringOrNull("toAccountName"),
    timestamp = o.getLong("timestamp"), memo = o.optString("memo"), paymentMethod = o.optString("paymentMethod", "체크카드"),
    isExcludedFromBudget = o.optBoolean("isExcludedFromBudget"),
    source = enumOf(o.optString("source", "MANUAL"), TransactionSource.MANUAL),
    dedupKey = o.optStringOrNull("dedupKey"), recurringId = o.optLongOrNull("recurringId"), goalId = o.optLongOrNull("goalId"),
    // Files from before 3.4.0 have none of these: everything shared, normal, not in the trash.
    owner = enumOf(o.optString("owner", "SHARED"), com.moneyflow.data.model.MoneyOwner.SHARED),
    dealKind = enumOf(o.optString("dealKind", "NORMAL"), com.moneyflow.data.model.DealKind.NORMAL),
    splitPeople = o.optStringOrNull("splitPeople"), deletedAt = o.optLongOrNull("deletedAt"),
    dupOfId = o.optLongOrNull("dupOfId")
  )

  private fun goalJson(g: SavingGoalEntity) = JSONObject()
    .put("id", g.id).put("title", g.title).put("targetAmount", g.targetAmount).put("currentAmount", g.currentAmount)
    .put("targetDate", g.targetDate).put("iconEmoji", g.iconEmoji).put("colorHex", g.colorHex)

  private fun parseGoal(o: JSONObject) = SavingGoalEntity(
    id = o.getLong("id"), title = o.getString("title"), targetAmount = o.getLong("targetAmount"),
    currentAmount = o.getLong("currentAmount"), targetDate = o.getLong("targetDate"),
    iconEmoji = o.optString("iconEmoji", "💰"), colorHex = o.optLong("colorHex", 0xFF0064FF)
  )

  private fun recurringJson(r: RecurringTransactionEntity) = JSONObject()
    .put("id", r.id).put("title", r.title).put("type", r.type.name).put("amount", r.amount).put("category", r.category)
    .put("dayOfMonth", r.dayOfMonth).put("accountId", r.accountId).put("accountName", r.accountName).put("memo", r.memo)
    .put("paymentMethod", r.paymentMethod).put("isActive", r.isActive)
    .put("lastExecutedMonth", r.lastExecutedMonth ?: JSONObject.NULL).put("startMonth", r.startMonth)

  private fun parseRecurring(o: JSONObject) = RecurringTransactionEntity(
    id = o.getLong("id"), title = o.getString("title"), type = enumOf(o.getString("type"), TransactionType.EXPENSE),
    amount = o.getLong("amount"), category = o.getString("category"), dayOfMonth = o.getInt("dayOfMonth"),
    accountId = o.getLong("accountId"), accountName = o.optString("accountName"), memo = o.optString("memo"),
    paymentMethod = o.optString("paymentMethod", "계좌이체"), isActive = o.optBoolean("isActive", true),
    lastExecutedMonth = o.optStringOrNull("lastExecutedMonth"), startMonth = o.optString("startMonth")
  )

  private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
  private fun JSONObject.optLongOrNull(key: String): Long? = if (isNull(key) || !has(key)) null else getLong(key)
  private fun JSONObject.optStringOrNull(key: String): String? = if (isNull(key) || !has(key)) null else getString(key)
  private inline fun <reified E : Enum<E>> enumOf(name: String, fallback: E): E =
    runCatching { enumValueOf<E>(name) }.getOrDefault(fallback)

  companion object {
    const val FORMAT = "moneyflow-backup"
    const val FORMAT_VERSION = 1
    const val FILE_EXTENSION = "mfbackup"
  }
}
