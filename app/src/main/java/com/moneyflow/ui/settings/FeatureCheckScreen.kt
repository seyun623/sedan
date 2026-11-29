package com.moneyflow.ui.settings

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.moneyflow.BuildConfig
import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.domain.AppClock
import com.moneyflow.domain.alerts.BillReminders
import com.moneyflow.domain.alerts.Reminder
import com.moneyflow.domain.alerts.ReminderChannel
import com.moneyflow.ui.common.UserMessageBus
import com.moneyflow.ui.theme.AccentGreenText
import com.moneyflow.ui.theme.AccentRedText
import com.moneyflow.ui.theme.Gray600
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.OnBrand
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.work.Notifications
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/** Where a check's "열기" button goes. */
enum class CheckTarget { AUTO_CAPTURE, ANALYTICS, YEARLY, DRIVE, CARD_IMPORT, RULES, SETTINGS, FAMILY, AI }

/** A feature waiting to be tried on a real phone (docs/verification-checklist.md). */
data class FeatureCheck(
  val id: String,
  val title: String,
  val version: String,
  val steps: List<String>,
  val open: CheckTarget? = null,
  val openLabel: String = "열기",
  /** Only in the 자동 등록판. */
  val fullOnly: Boolean = false
) {
  /** Answers are kept per version: an item changed in a new version starts unanswered again. */
  val key: String get() = "$id@$version"
}

/** The user's answer to one check. */
data class CheckResult(val ok: Boolean, val note: String = "")

object FeatureChecks {
  /** Only what still needs a check on a real phone (confirmed items are removed). Version 3.2.2. */
  val all = listOf(
    FeatureCheck(
      "receipt_auto", "영수증 자동 인식", "3.2.2",
      listOf(
        "설정 → 기록 도구 → '영수증 자동 인식'을 켜고 사진 권한을 '모두 허용'으로 주세요.",
        "'시험 영수증 사진 넣기'를 누르면 바로 읽어서 1분 안에 '🧾 머니플로우 시험마트 9,460원' 알림이 와요. 알림을 누르면 내역 추가가 채워져 열려요."
      ),
      CheckTarget.SETTINGS, openLabel = "설정 열기"
    ),
    FeatureCheck(
      "receipt", "영수증 사진으로 입력", "3.2.2",
      listOf(
        "'시험 영수증 읽기'를 눌러 '✅ 읽었어요 · 합계 9,460원'이 나오는지 봐 주세요. (3.2.1까지는 배포용 앱에서 휴대폰 글자 인식이 통째로 빠져 있었어요)",
        "그다음 내역 추가 → '앨범에서 고르기'로 실제 영수증을 읽어 보세요. 안 되면 뜨는 문구를 캡처해 주세요."
      )
    ),
    FeatureCheck(
      "budget_carry", "예산 이월", "3.2.2",
      listOf(
        "'시험 데이터로 해 보기'를 누르면 지난달 시험 예산을 넣고 '남은 예산 다음 달로 넘기기'를 켜요.",
        "예산 탭 남은 예산 카드에 '+ 지난달 남은 …'(또는 '− 지난달 초과 …')이 보이는지 봐 주세요. 끝나면 맨 아래 '시험 데이터 지우기'."
      )
    ),
    FeatureCheck(
      "family_settle", "가족 정산", "3.2.2",
      listOf(
        "'시험 가족 넣기'를 누르면 시험-엄마(장보기 90,000원 #공동)·시험-아빠(외식 30,000원 #공동)가 들어가요.",
        "'가족 합산 열기' → '가족 정산'에 보낼 돈(예: 나 → 시험-엄마 40,000원)과 '보냈어요' 체크가 나오는지 봐 주세요. 끝나면 맨 아래 '시험 데이터 지우기'."
      ),
      CheckTarget.FAMILY, openLabel = "가족 합산 열기"
    ),
    FeatureCheck(
      "bc_members", "우리·농협·IBK → BC카드로 가져오기", "3.2.2",
      listOf(
        "BC카드 로그인 → '카드결제금액' 화면에서 우리카드·NH농협 줄을 하나씩 눌러 그 카드의 상세(이용내역) 화면을 연 뒤 '이 화면 가져오기' → 그 카드 계좌를 골라 가져와 주세요.",
        "카드별 상세 화면에서도 안 되면 그 화면을 캡처해 보내 주세요 (줄마다 카드 이름이 있으면 자동으로 나누게 만들 수 있어요)."
      ),
      CheckTarget.CARD_IMPORT
    ),
    FeatureCheck(
      "benefit_search", "카드 혜택 자동 찾기", "3.2.2",
      listOf(
        "카드 → '혜택 찾기' → 카드 이름 → '어떤 카드인가요?'에서 고르기 → 결과 위에 '카드사 공식 홈페이지: 신한카드'처럼 공식 사이트만 나오는지 봐 주세요.",
        "'⚠ 공식 사이트 확인 안 됨'이 나오면 Gemini 한도가 차서 Groq로 처리한 거예요 (그때는 등록 전에 꼭 확인)."
      ),
      CheckTarget.SETTINGS, openLabel = "설정 열기"
    )
  )

  fun visible(autoCaptureAvailable: Boolean) = all.filter { autoCaptureAvailable || !it.fullOnly }

  /** Text to paste into the chat: every check with its answer. */
  fun report(checks: List<FeatureCheck>, results: Map<String, CheckResult>, version: String): String =
    buildString {
      append("머니플로우 $version 확인 결과\n")
      checks.forEach { c ->
        val r = results[c.key]
        val mark = when (r?.ok) { true -> "✅"; false -> "⚠"; null -> "⬜" }
        append("$mark ${c.title}")
        if (r != null && r.note.isNotBlank()) append(" — ${r.note.trim()}")
        append('\n')
      }
    }.trimEnd()

  fun encode(results: Map<String, CheckResult>): Set<String> =
    results.map { (id, r) -> "$id\t${if (r.ok) 1 else 0}\t${r.note.replace('\t', ' ').replace('\n', ' ')}" }.toSet()

  fun decode(raw: Set<String>): Map<String, CheckResult> = raw.mapNotNull { line ->
    val p = line.split('\t')
    if (p.size < 2) null else p[0] to CheckResult(p[1] == "1", p.getOrElse(2) { "" })
  }.toMap()
}

@HiltViewModel
class FeatureCheckViewModel @Inject constructor(
  @ApplicationContext private val context: Context,
  private val db: AppDatabase,
  private val clock: AppClock,
  private val messages: UserMessageBus,
  private val settings: com.moneyflow.data.repository.SettingsRepository,
  private val budgets: com.moneyflow.data.repository.BudgetRepository,
  private val processor: com.moneyflow.domain.capture.AutoCaptureProcessor,
  private val receipts: com.moneyflow.domain.receipt.ReceiptReading,
  private val vision: com.moneyflow.ai.GoogleVisionClient,
  private val secrets: com.moneyflow.security.SecretStore,
  private val ai: com.moneyflow.ai.AiService
) : ViewModel() {
  /** Result of a "바로 시험" shown in a dialog (title, text). */
  private val _demo = MutableStateFlow<Pair<String, String>?>(null)
  val demo: StateFlow<Pair<String, String>?> = _demo.asStateFlow()
  fun closeDemo() { _demo.value = null }

  private val stats = com.moneyflow.domain.MonthlyStatsCalculator(clock.zone)

  /** "바로 시험" button of a check, or null. */
  fun trial(id: String): String? = when (id) {
    "weekly_report" -> "지금 보내 보기"
    "budget_carry" -> "시험 데이터로 해 보기"
    "family_settle" -> "시험 가족 넣기"
    "family_more" -> "가족 예산 알림 시험"
    "next_bill" -> "시험 청구 안내 넣기"
    "vouchers" -> "시험 문자 읽어 보기"
    "start_guide" -> "시작하기 다시 보이기"
    "receipt" -> "시험 영수증 읽기"
    "receipt_vision" -> "구글 Vision으로 시험"
    "receipt_auto" -> "시험 영수증 사진 넣기"
    "backup_ai" -> "예비 AI 바로 시험"
    "benefit_search" -> "한도 초과 자동 등록 시험"
    else -> null
  }

  fun runTrial(id: String) = viewModelScope.launch {
    runCatching {
      when (id) {
        "weekly_report" -> weeklyNow()
        "budget_carry" -> carryTestData()
        "family_settle" -> familyTestData()
        "family_more" -> familyAlertTest()
        "next_bill" -> billTest()
        "vouchers" -> voucherTest()
        "receipt" -> receiptTest()
        "receipt_vision" -> visionTest()
        "receipt_auto" -> receiptAutoTest()
        "backup_ai" -> { _demo.value = "예비 AI 시험" to ai.testBackups().ifEmpty { listOf("예비 AI" to "등록된 예비 AI 키가 없어요. AI 설정 → 예비 AI에서 Groq 키를 넣어 주세요.") }.joinToString("\n\n") { "${it.first}\n${it.second}" } }
        "benefit_search" -> benefitLaterTest()
        "start_guide" -> { settings.resetStartGuide(); messages.show("홈에 '시작하기'를 다시 보여 드려요. 할 일을 모두 해 둔 상태면 '모두 완료'로 보여요.") }
      }
    }.onFailure { messages.show("시험하지 못했어요: ${it.message ?: "오류"}") }
  }

  private fun canNotify(): Boolean = Notifications.canNotify(context).also {
    if (!it) messages.show("알림이 꺼져 있어요. 휴대폰 설정 → 애플리케이션 → 머니플로우 → 알림을 켜 주세요.")
  }

  private suspend fun sampleUri(): android.net.Uri {
    val file = java.io.File(context.cacheDir, "receipts").apply { mkdirs() }.let { java.io.File(it, "sample_receipt.jpg") }
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { file.writeBytes(com.moneyflow.domain.receipt.SampleReceipt.jpeg()) }
    return android.net.Uri.fromFile(file)
  }

  /** The sample receipt read on the phone only (no network). */
  private suspend fun receiptTest() {
    val o = receipts.read(sampleUri(), clock.today(), allowNetwork = false)
    _demo.value = "시험 영수증 읽기 (휴대폰 안에서)" to when (o) {
      is com.moneyflow.domain.receipt.ReceiptReading.Outcome.Read ->
        "✅ 읽었어요\n합계 ${com.moneyflow.util.Formatters.formatCurrency(o.result.info.total)} (정답 9,460원)\n가게 ${o.result.info.merchant}\n날짜 ${o.result.info.date ?: "-"}\n메모 ${o.result.info.memo}"
      is com.moneyflow.domain.receipt.ReceiptReading.Outcome.NotFound -> "⚠ 합계를 찾지 못했어요.\n휴대폰이 읽은 글자:\n${o.phoneText.take(400).ifEmpty { "(없음)" }}" +
        (o.error?.let { "\n\n$it\n(이 문구를 캡처해 보내 주세요)" } ?: "")
      else -> "⚠ 사진을 열지 못했어요."
    } + "\n\n(앱이 그린 시험 영수증이에요: ${com.moneyflow.domain.receipt.SampleReceipt.LINES.first()})"
  }

  private suspend fun visionTest() {
    val key = settings.current().visionKeyEncrypted?.let { runCatching { secrets.decrypt(it) }.getOrNull() }
    if (key == null) { _demo.value = "구글 Vision 시험" to "구글 Vision 키가 없어요. 설정 → AI 카테고리 추천 → '영수증 읽기 · 구글 Vision'에서 키를 넣어 주세요."; return }
    val b64 = android.util.Base64.encodeToString(com.moneyflow.domain.receipt.SampleReceipt.jpeg(), android.util.Base64.NO_WRAP)
    _demo.value = "구글 Vision 시험" to runCatching {
      val text = vision.readText(key, b64)
      val info = com.moneyflow.domain.receipt.ReceiptParser(clock.today()).parse(text)
      (if (info != null) "✅ 구글 Vision으로 읽었어요: 합계 ${com.moneyflow.util.Formatters.formatCurrency(info.total)} (정답 9,460원), ${info.memo}" else "⚠ 글자는 읽었지만 합계를 못 찾았어요.") +
        "\n\n읽은 글자:\n${text.take(400)}"
    }.getOrElse { "⚠ ${it.message}" }
  }

  private suspend fun receiptAutoTest() {
    val s = settings.current()
    if (!s.receiptAutoEnabled) { messages.show("먼저 설정 → 기록 도구 → '영수증 자동 인식'을 켜 주세요."); return }
    if (!com.moneyflow.work.ReceiptWatchWorker.hasPhotoAccess(context)) { messages.show("사진 권한이 없어요. 설정 → 기록 도구 → '영수증 자동 인식'을 껐다 켜고 사진 권한을 '모두 허용'으로 주세요."); return }
    if (!com.moneyflow.work.ReceiptWatchWorker.addTestPhoto(context)) { messages.show("이 휴대폰(안드로이드 9 이하)에서는 시험 사진을 넣을 수 없어요. 실제 영수증을 찍어 주세요."); return }
    com.moneyflow.work.ReceiptWatchWorker.runNow(context)
    messages.show("시험 영수증 사진을 넣었어요. 1분 안에 '🧾 머니플로우 시험마트 9,460원' 알림이 와요 (시험 사진은 읽은 뒤 지워요).")
  }

  private suspend fun benefitLaterTest() {
    val card = db.accountDao().getAll().firstOrNull { it.accountType == com.moneyflow.data.model.AccountType.CREDIT_CARD }
      ?: run { messages.show("카드 계좌가 없어요."); return }
    com.moneyflow.work.BenefitSearchWorker.schedule(context, card.id, card.name, delayMinutes = 1)
    messages.show("한도가 찼던 것처럼 '${card.name}' 혜택 찾기를 1분 뒤 자동으로 해요. 끝나면 알림이 오고, 혜택과 실적 조건이 그 카드에 등록돼요.")
  }

  // ---- 시험 데이터 (새 기능 확인하기 → 시험 데이터 지우기로 되돌려요) ----
  private val testPrefs = context.getSharedPreferences("feature_check_test_data", Context.MODE_PRIVATE)

  /** Test data put in by a trial and not yet removed. */
  private val _hasTestData = MutableStateFlow(testPrefs.all.isNotEmpty())
  val hasTestData: StateFlow<Boolean> = _hasTestData.asStateFlow()

  /** 예산 이월: a test budget for last month (and this month when none) and carry-over switched on. */
  private suspend fun carryTestData() {
    val month = clock.currentMonth()
    val dao = db.budgetDao()
    val thisKey = com.moneyflow.domain.MonthKeys.of(month)
    val lastKey = com.moneyflow.domain.MonthKeys.of(month.minusMonths(1))
    val current = budgets.observeBudget(month).first()
    val total = current.total.takeIf { it > 0 } ?: 1_000_000L
    val edit = testPrefs.edit()
    if (dao.getBudget(lastKey) == null) { dao.upsertBudget(lastKey, total); edit.putString("budget_last", lastKey) }
    if (dao.getBudget(thisKey) == null) { dao.upsertBudget(thisKey, total); edit.putString("budget_this", thisKey) }
    if (!settings.current().budgetCarryOver) { settings.setBudgetCarryOver(true); edit.putBoolean("carry_was_off", true) }
    edit.apply(); _hasTestData.value = testPrefs.all.isNotEmpty()
    val carried = budgets.withCarry(budgets.observeBudget(month).first(), true, clock.zone)
    _demo.value = "예산 이월 시험 데이터" to buildString {
      appendLine("지난달 예산 ${com.moneyflow.util.Formatters.formatCurrency(total)}을(를) 넣고 '남은 예산 다음 달로 넘기기'를 켰어요.")
      appendLine()
      appendLine("이번 달 예산: ${com.moneyflow.util.Formatters.formatCurrency(carried.total)} (이월 ${if (carried.carry >= 0) "+" else "−"}${com.moneyflow.util.Formatters.formatCurrency(kotlin.math.abs(carried.carry))})")
      appendLine()
      append("예산 탭에서 확인해 보세요. 끝나면 이 화면 맨 아래 '시험 데이터 지우기'로 되돌릴 수 있어요.")
    }
  }

  /** 가족 정산: two test family members with #공동 spending this month. */
  private suspend fun familyTestData() {
    val dao = db.familyDao()
    if (dao.byDevice(TEST_FAMILY_MOM) == null) {
      val now = clock.nowMillis()
      val mom = dao.insertMember(com.moneyflow.data.model.FamilyMemberEntity(name = "시험-엄마", deviceId = TEST_FAMILY_MOM, backupCreatedAt = now, importedAt = now))
      val dad = dao.insertMember(com.moneyflow.data.model.FamilyMemberEntity(name = "시험-아빠", deviceId = TEST_FAMILY_DAD, backupCreatedAt = now, importedAt = now))
      dao.insertTransactions(listOf(
        com.moneyflow.data.model.FamilyTransactionEntity(memberId = mom, type = TransactionType.EXPENSE, amount = 90_000, category = "생활/마트", timestamp = now - 3_600_000, memo = "장보기 #공동"),
        com.moneyflow.data.model.FamilyTransactionEntity(memberId = dad, type = TransactionType.EXPENSE, amount = 30_000, category = "식비", timestamp = now - 7_200_000, memo = "외식 #공동"),
        com.moneyflow.data.model.FamilyTransactionEntity(memberId = dad, type = TransactionType.EXPENSE, amount = 12_000, category = "교통", timestamp = now - 7_200_000, memo = "주유")
      ))
      testPrefs.edit().putBoolean("family", true).apply(); _hasTestData.value = true
    }
    _demo.value = "가족 정산 시험 데이터" to "시험 가족 2명(시험-엄마 장보기 90,000원 #공동, 시험-아빠 외식 30,000원 #공동)을 넣었어요.\n\n" +
      "'가족 합산 열기' → '가족 정산'에서 보낼 돈과 '보냈어요' 체크를 확인해 보세요. 끝나면 맨 아래 '시험 데이터 지우기'로 지울 수 있어요."
  }

  /** Removes everything the trials put in. */
  fun clearTestData() = viewModelScope.launch {
    val dao = db.budgetDao()
    testPrefs.getString("budget_last", null)?.let { dao.deleteBudget(it) }
    testPrefs.getString("budget_this", null)?.let { dao.deleteBudget(it) }
    if (testPrefs.getBoolean("carry_was_off", false)) settings.setBudgetCarryOver(false)
    if (testPrefs.getBoolean("family", false)) {
      listOf(TEST_FAMILY_MOM, TEST_FAMILY_DAD).forEach { d -> db.familyDao().byDevice(d)?.let { db.familyDao().deleteMember(it.id) } }
    }
    testPrefs.edit().clear().apply()
    _hasTestData.value = false
    messages.show("시험 데이터를 지웠어요.")
  }

  /** Last week's report right now (any day of the week). */
  private suspend fun weeklyNow() {
    if (!canNotify()) return
    val today = clock.today()
    val monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
    val start = com.moneyflow.domain.alerts.WeeklyReport.lastWeekStart(monday)
    val dao = db.transactionDao()
    suspend fun week(from: java.time.LocalDate) =
      dao.getBetween(com.moneyflow.domain.MonthKeys.dayStartMillis(from, clock.zone), com.moneyflow.domain.MonthKeys.dayStartMillis(from.plusDays(7), clock.zone) - 1)
    val last = week(start)
    val spending = last.filter { it.type.isSpending }
    val earlier = (1..4).map { week(start.minusWeeks(it.toLong())) }.filter { it.isNotEmpty() }.map { stats.budgetExpense(it.filter { t -> t.type.isSpending }) }
    val top = stats.categoryBreakdown(last).firstOrNull()?.let { it.category to it.amount }
    val biggest = spending.filter { it.type == TransactionType.EXPENSE }.maxByOrNull { it.amount }?.let { it.memo.ifBlank { it.category }.take(20) to it.amount }
    val r = com.moneyflow.domain.alerts.WeeklyReport.due(monday, stats.budgetExpense(spending), earlier, top, biggest, emptySet())
    if (r == null) { messages.show("지난주(${start.monthValue}.${start.dayOfMonth}~) 지출이 없어 보낼 리포트가 없어요."); return }
    Notifications.post(context, r.copy(key = "test|weekly", title = "[시험] ${r.title}"))
    messages.show("주간 리포트를 보냈어요. 알림창을 내려 확인해 주세요.")
  }

  private suspend fun carryPreview() {
    val month = clock.currentMonth()
    val budget = budgets.observeBudget(month).first()
    val title = "예산 이월 미리 보기"
    if (!budget.isSet) { _demo.value = title to "이번 달 예산이 없어요. 예산 탭에서 예산을 먼저 정해 주세요."; return }
    val previous = budgets.observeBudget(month.minusMonths(1)).first()
    if (!previous.isSet) { _demo.value = title to "지난달 예산이 없어서 넘길 금액이 없어요. (예산을 처음 정한 달 다음 달부터 이월돼요)"; return }
    val carried = budgets.withCarry(budget, true, clock.zone)
    val c = carried.carry
    val won: (Long) -> String = { com.moneyflow.util.Formatters.formatCurrency(it) }
    _demo.value = title to buildString {
      appendLine("지난달 예산 ${won(previous.total)}")
      appendLine(if (c >= 0) "지난달 남은 금액 ${won(c)}" else "지난달 초과 금액 ${won(-c)}")
      appendLine()
      appendLine("이월을 켜면 이번 달 예산은")
      append("${won(budget.total)} ${if (c >= 0) "+" else "−"} ${won(kotlin.math.abs(c))} = ${won(carried.total)}")
      if (!settings.current().budgetCarryOver) append("\n\n지금은 꺼져 있어요. 예산 탭의 '남은 예산 다음 달로 넘기기'를 켜면 적용돼요.")
    }
  }

  private fun settleDemo() {
    val s = com.moneyflow.domain.family.FamilySettlement.settle(listOf("나" to 90_000L, "엄마" to 30_000L, "아빠" to 0L))
    _demo.value = "가족 정산 예시" to (
      "같이 쓴 돈에 #공동 을 붙였다고 해 볼게요.\n· 나: 장보기 90,000원 #공동\n· 엄마: 외식 30,000원 #공동\n· 아빠: 없음\n\n" +
        com.moneyflow.domain.family.FamilySettlement.message("예시", s) { com.moneyflow.util.Formatters.formatCurrency(it) } +
        "\n\n실제로는 설정 → 가족 합산 → '가족 정산'에 이렇게 나와요."
      )
  }

  private suspend fun familyAlertTest() {
    if (!canNotify()) return
    val s = settings.current()
    val budget = s.familyBudget.takeIf { it > 0 } ?: 2_000_000L
    val r = com.moneyflow.domain.alerts.BudgetReminders.family(clock.currentMonth(), budget, budget * 85 / 100, emptySet())!!
    Notifications.post(context, r.copy(key = "test|family", title = "[시험] ${r.title}"))
    messages.show(
      "가족 예산 85%를 쓴 상황으로 시험 알림을 보냈어요." +
        if (s.familyBudget <= 0) " (가족 예산이 없어 200만 원으로 가정했어요. 가족 합산 화면에서 가족 예산을 정해 두세요)" else ""
    )
  }

  /** A sample "결제 예정 금액" message read like a real one; saved on the matching card. */
  private suspend fun billTest() {
    val card = db.accountDao().getAll().firstOrNull { it.accountType == com.moneyflow.data.model.AccountType.CREDIT_CARD && it.bankName.endsWith("카드") }
      ?: run { messages.show("카드 계좌가 없어요. 자산 탭에서 카드를 먼저 추가해 주세요."); return }
    val due = com.moneyflow.domain.alerts.BillReminders.nextDate(clock.today().plusDays(7), card.paymentDay.takeIf { it in 1..31 } ?: 14)
    val text = "[${card.bankName}] ${card.name} ${due.monthValue}월 ${due.dayOfMonth}일 결제예정금액 123,450원 안내드립니다."
    val outcome = processor.process(com.moneyflow.domain.capture.CaptureChannel.TEST, "test", "시험", "", text, clock.nowMillis())
    if (outcome is com.moneyflow.domain.capture.CaptureOutcome.BillNoticed && outcome.account.id != 0L) {
      com.moneyflow.data.repository.CardBills.save(db, settings, outcome.account.id, outcome.bill, "시험 안내", clock.nowMillis())
    }
    _demo.value = "청구 안내 시험" to (
      "보낸 시험 문자:\n$text\n\n결과: ${com.moneyflow.domain.capture.CaptureLog.describe(outcome).second}" +
        if (outcome is com.moneyflow.domain.capture.CaptureOutcome.BillNoticed) "\n\n자산 탭 → ${outcome.account.name} 맨 위 '다음 결제'에서 확인해 보세요. 진짜 안내가 오면 그 금액으로 바뀌어요." else ""
      )
  }

  /** Sample 지역화폐 / 온누리 messages checked like real ones (nothing saved). */
  private suspend fun voucherTest() {
    val samples = listOf(
      "[경기지역화폐] 결제완료 12,000원 행복마트 잔액 38,000원",
      "[온누리상품권] 15,000원 결제되었습니다. 망원시장 과일가게"
    )
    val lines = samples.map { t ->
      val o = processor.process(com.moneyflow.domain.capture.CaptureChannel.TEST, "test", "시험", "", t, clock.nowMillis())
      "• $t\n  → ${com.moneyflow.domain.capture.CaptureLog.describe(o).second}"
    }
    _demo.value = "지역화폐·온누리 시험 (저장하지 않아요)" to lines.joinToString("\n\n")
  }
  private val prefs = context.getSharedPreferences("feature_checks", Context.MODE_PRIVATE)
  private val _results = MutableStateFlow(FeatureChecks.decode(prefs.getStringSet(KEY, emptySet()).orEmpty()))
  val results: StateFlow<Map<String, CheckResult>> = _results.asStateFlow()

  fun answer(id: String, result: CheckResult?) {
    val next = _results.value.toMutableMap().apply { if (result == null) remove(id) else put(id, result) }
    _results.value = next
    prefs.edit().putStringSet(KEY, FeatureChecks.encode(next)).apply()
  }

  /** Posts the card payment-day reminder now (same text as the real one), for every card with a payment day. */
  fun sendBillTest() = viewModelScope.launch {
    if (!Notifications.canNotify(context)) {
      messages.show("알림이 꺼져 있어요. 휴대폰 설정 → 애플리케이션 → 머니플로우 → 알림을 켜 주세요.")
      return@launch
    }
    val today = clock.today()
    val cards = db.accountDao().getAll().filter { it.paymentDay in 1..31 }
    if (cards.isEmpty()) {
      messages.show("결제일이 입력된 카드가 없어요. 자산 탭 → 카드 → 수정에서 결제일을 넣어 주세요.")
      return@launch
    }
    cards.take(3).forEach { a ->
      val date = BillReminders.nextDate(today, a.paymentDay)
      val days = ChronoUnit.DAYS.between(today, date)
      Notifications.post(
        context,
        Reminder(
          "test|bill|${a.id}", ReminderChannel.BILL, "[시험] ${a.name} 결제일이 다가와요",
          "다음 결제일은 ${date.monthValue}/${date.dayOfMonth} (${if (days == 0L) "오늘" else "${days}일 뒤"})예요. 진짜 알림은 결제일 ${BillReminders.CARD_DAYS_BEFORE}일 전에 와요."
        )
      )
    }
    messages.show("결제일 시험 알림을 ${cards.size.coerceAtMost(3)}개 보냈어요. 알림창을 내려 확인해 주세요.")
  }

  companion object {
    private const val KEY = "results"
    private const val TEST_FAMILY_MOM = "moneyflow-test-family-mom"
    private const val TEST_FAMILY_DAD = "moneyflow-test-family-dad"
  }
}

/** Settings → 앱 정보 → 새 기능 확인하기: try what is waiting for a check, record ✅/⚠, copy the results. */
@Composable
fun FeatureCheckScreen(
  onBack: () -> Unit,
  onOpen: (CheckTarget) -> Unit,
  viewModel: FeatureCheckViewModel = hiltViewModel()
) {
  val results by viewModel.results.collectAsStateWithLifecycle()
  val demo by viewModel.demo.collectAsStateWithLifecycle()
  demo?.let { (title, text) ->
    androidx.compose.material3.AlertDialog(
      onDismissRequest = viewModel::closeDemo,
      title = { Text(title, fontWeight = FontWeight.Bold) },
      text = { Text(text) },
      confirmButton = { androidx.compose.material3.TextButton(onClick = viewModel::closeDemo) { Text("확인") } }
    )
  }
  val checks = FeatureChecks.visible(BuildConfig.AUTO_CAPTURE_AVAILABLE)
  val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
  var copied by remember { mutableStateOf(false) }

  SettingsScaffold(title = "새 기능 확인하기", onBack = onBack) {
    Text(
      "아직 확인하지 못한 기능이에요. 해 보고 ✅ 또는 ⚠를 눌러 주세요. 다 하면 맨 아래 '결과 복사'를 눌러 대화창에 붙여 넣어 주시면 돼요.",
      style = MaterialTheme.typography.bodySmall, color = Gray600,
      modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
    )
    checks.forEach { c ->
      val r = results[c.key]
      SettingsSection(
        (when (r?.ok) { true -> "✅ "; false -> "⚠ "; null -> "" }) + c.title + " (${c.version})"
      ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          c.steps.forEachIndexed { i, step ->
            Text("${i + 1}. $step", style = MaterialTheme.typography.bodyMedium, color = Gray900)
          }
          if (c.id == "swipe_delete") SwipeDemo()
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            c.open?.let { target ->
              Button(
                onClick = { onOpen(target) },
                colors = ButtonDefaults.buttonColors(containerColor = TossBlue, contentColor = OnBrand),
                modifier = Modifier.testTag("check_open_${c.id}")
              ) { Text(c.openLabel) }
            }
            viewModel.trial(c.id)?.let { label ->
              OutlinedButton(onClick = { viewModel.runTrial(c.id) }, modifier = Modifier.testTag("check_try_${c.id}")) { Text(label) }
            }
            if (c.id == "bill") {
              Button(
                onClick = viewModel::sendBillTest,
                colors = ButtonDefaults.buttonColors(containerColor = TossBlue, contentColor = OnBrand),
                modifier = Modifier.testTag("check_bill_test")
              ) { Text("시험 알림 보내기") }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { viewModel.answer(c.key, if (r?.ok == true) null else CheckResult(true, r?.note.orEmpty())) },
              modifier = Modifier.weight(1f).testTag("check_ok_${c.id}")
            ) { Text(if (r?.ok == true) "✅ 잘 돼요 (취소)" else "✅ 잘 돼요", color = AccentGreenText, fontWeight = FontWeight.Bold) }
            OutlinedButton(
              onClick = { viewModel.answer(c.key, if (r?.ok == false) null else CheckResult(false, r?.note.orEmpty())) },
              modifier = Modifier.weight(1f).testTag("check_bad_${c.id}")
            ) { Text(if (r?.ok == false) "⚠ 안 돼요 (취소)" else "⚠ 안 돼요", color = AccentRedText, fontWeight = FontWeight.Bold) }
          }
          if (r?.ok == false) {
            OutlinedTextField(
              value = r.note,
              onValueChange = { viewModel.answer(c.key, r.copy(note = it.take(200))) },
              label = { Text("어떻게 안 되나요? (짧게)") },
              modifier = Modifier.fillMaxWidth().testTag("check_note_${c.id}")
            )
          }
        }
      }
    }
    val hasTestData by viewModel.hasTestData.collectAsStateWithLifecycle()
    if (hasTestData) SettingsSection(null) {
      SettingsItem(
        title = "시험 데이터 지우기",
        subtitle = "시험으로 넣은 가족·예산을 지우고 설정을 되돌려요",
        showChevron = false,
        onClick = viewModel::clearTestData,
        modifier = Modifier.testTag("check_clear_test_data")
      )
    }
    SettingsSection(null) {
      SettingsItem(
        title = if (copied) "복사했어요. 대화창에 붙여 넣어 주세요" else "결과 복사",
        subtitle = "위의 ✅/⚠ 결과를 글로 복사해요 (가계부 내용은 들어가지 않아요)",
        onClick = {
          clipboard.setText(androidx.compose.ui.text.AnnotatedString(FeatureChecks.report(checks, results, BuildConfig.VERSION_NAME)))
          copied = true
        },
        modifier = Modifier.testTag("check_copy")
      )
    }
  }
}

/** A sample row that behaves like the ledger's (nothing is really deleted). */
@Composable
private fun SwipeDemo() {
  var round by remember { mutableIntStateOf(0) }
  var deleted by remember { mutableStateOf(false) }
  val sample = remember {
    TransactionEntity(id = -1, type = TransactionType.EXPENSE, amount = 4_500, category = "카페/간식", accountId = 0, timestamp = System.currentTimeMillis(), memo = "시험용 · 카페")
  }
  if (deleted) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("시험용 내역을 지웠어요 (실제 기록은 그대로예요)", style = MaterialTheme.typography.bodySmall, color = Gray600, modifier = Modifier.weight(1f))
      OutlinedButton(onClick = { deleted = false; round++ }) { Text("다시") }
    }
  } else {
    key(round) {
      com.moneyflow.ui.ledger.SwipeToDeleteRow(
        transaction = sample,
        onClick = {},
        onDelete = { deleted = true; CompletableDeferred(true) }
      )
    }
  }
}
