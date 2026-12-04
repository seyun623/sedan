package com.moneyflow.devicetest

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.DealKind
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.BackupRepository
import com.moneyflow.data.repository.BudgetRepository
import com.moneyflow.data.repository.CardRepository
import com.moneyflow.data.repository.DriveRepository
import com.moneyflow.data.repository.FamilyRepository
import com.moneyflow.data.repository.FamilyShareScope
import com.moneyflow.data.repository.FamilySyncRepository
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.RecurringRepository
import com.moneyflow.data.repository.SampleDataSeeder
import com.moneyflow.data.repository.SettingsRepository
import com.moneyflow.data.repository.TitlesRepository
import com.moneyflow.domain.MonthlyStatsCalculator
import com.moneyflow.domain.ScoreAccent
import com.moneyflow.domain.capture.AutoCaptureProcessor
import com.moneyflow.drive.DriveClient
import com.moneyflow.security.AppLockManager
import com.moneyflow.ui.analytics.AnalyticsScreen
import com.moneyflow.ui.analytics.AnalyticsViewModel
import com.moneyflow.ui.analytics.RecapScreen
import com.moneyflow.ui.analytics.RecapViewModel
import com.moneyflow.ui.common.SelectedMonthStore
import com.moneyflow.ui.common.UserMessageBus
import com.moneyflow.ui.family.DealLedgerViewModel
import com.moneyflow.ui.family.FamilyScreen
import com.moneyflow.ui.family.FamilyShareScreen
import com.moneyflow.ui.family.FamilyViewModel
import com.moneyflow.ui.settings.SettingsScreen
import com.moneyflow.ui.settings.SettingsViewModel
import com.moneyflow.ui.settings.TrashScreen
import com.moneyflow.ui.settings.TrashViewModel
import com.moneyflow.ui.theme.MoneyFlowTheme
import com.moneyflow.ui.titles.TitlesScreen
import com.moneyflow.ui.titles.TitlesViewModel
import com.moneyflow.widget.WidgetConfig
import com.moneyflow.widget.WidgetConfigScreen
import com.moneyflow.widget.WidgetItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * 3.5 화면을 에뮬레이터에서 실제로 눌러 본다 (CI "device-tests").
 * 앱 전체 Hilt 그래프 대신 메모리 DB·가짜 드라이브로 화면과 ViewModel을 직접 만든다.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Screens35DeviceTest {
  @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

  private val nov21 = DeviceClock(LocalDateTime.of(2026, 11, 21, 12, 0))
  private val dec2 = DeviceClock(LocalDateTime.of(2026, 12, 2, 9, 0))
  private lateinit var db: AppDatabase
  private lateinit var settings: SettingsRepository
  private lateinit var ledger: LedgerRepository
  private lateinit var budgets: BudgetRepository
  private lateinit var recurring: RecurringRepository
  private lateinit var seeder: SampleDataSeeder
  private val bus = UserMessageBus()

  @Before fun setUp() = runBlocking {
    db = deviceDb()
    settings = deviceSettings()
    ledger = LedgerRepository(db, nov21)
    budgets = BudgetRepository(db)
    recurring = RecurringRepository(db, ledger, nov21)
    seeder = SampleDataSeeder(ledger, budgets, recurring, nov21)
    seeder.seed()
  }

  @After fun tearDown() = db.close()

  private fun show(content: @androidx.compose.runtime.Composable () -> Unit) =
    rule.setContent { MoneyFlowTheme { content() } }

  private fun SemanticsNodeInteractionsProvider.waitTag(tag: String) =
    rule.waitUntil(10_000) { rule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

  private fun waitText(text: String, substring: Boolean = false) =
    rule.waitUntil(10_000) { rule.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty() }

  private fun <T> eventually(timeoutMs: Long = 10_000, read: suspend () -> T, check: (T) -> Boolean): T {
    val end = System.currentTimeMillis() + timeoutMs
    var last = runBlocking { read() }
    while (!check(last) && System.currentTimeMillis() < end) { Thread.sleep(100); last = runBlocking { read() } }
    return last
  }

  private fun analyticsVm(clock: DeviceClock) = AnalyticsViewModel(
    ledger, SelectedMonthStore(clock), MonthlyStatsCalculator(clock.zone), clock, budgets, settings, recurring,
    CardRepository(db, clock), com.moneyflow.ai.AnalysisWriter({ null }, { "" })
  )

  private fun settingsVm() = SettingsViewModel(
    settings, ledger, AppLockManager(settings, nov21),
    AutoCaptureProcessor(db, ledger, settings, nov21, object : com.moneyflow.domain.capture.CaptureNotifier {
      override fun foreignPayment(prompt: com.moneyflow.domain.capture.ForeignPaymentPrompt) {}
    }),
    seeder, bus, FamilyRepository(db, BackupRepository(db, settings, nov21), settings, nov21)
  )

  /** 분석 탭 "지난달 결산 보기" → 월간 결산 → "다음 달 예산에 더하기"가 예산 이월을 켠다. */
  @Test fun recapFromAnalysisTurnsOnCarryOver() {
    val analytics = analyticsVm(dec2)
    val recap = RecapViewModel(SavedStateHandle(), ledger, budgets, settings, dec2, bus)
    show {
      val nav = rememberNavController()
      NavHost(nav, startDestination = "analysis") {
        composable("analysis") { AnalyticsScreen({}, onOpenRecap = { nav.navigate("recap") }, viewModel = analytics) }
        composable("recap") { RecapScreen(onBack = { nav.popBackStack() }, viewModel = recap) }
      }
    }
    // 분석 목록은 데이터를 읽은 뒤 길어진다: 찾을 때까지 다시 스크롤해 본다.
    rule.waitUntil(15_000) {
      runCatching { rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag("open_recap")) }.isSuccess
    }
    rule.onNodeWithTag("open_recap").performClick()
    rule.waitTag("recap_carry")
    rule.onNodeWithTag("recap_summary").assertIsDisplayed()
    rule.onNodeWithTag("recap_carry").performScrollTo().performClick()
    val s = eventually(read = { settings.current() }) { it.budgetCarryOver }
    assertTrue("carry-over turned on", s.budgetCarryOver)
    rule.waitUntil(5_000) { rule.onAllNodes(hasTestTag("recap_carry")).fetchSemanticsNodes().isEmpty() }
  }

  /** 전체 → "칭호 N/18" → 칭호 도감: 필터, 상세 시트, 보상 적용. */
  @Test fun titlesBookFromMoreAppliesReward() {
    val titles = TitlesRepository(db, ledger, settings, recurring, nov21)
    val more = settingsVm()
    val book = TitlesViewModel(titles, settings)
    show {
      val nav = rememberNavController()
      NavHost(nav, startDestination = "more") {
        composable("more") { SettingsScreen(onBack = null, onOpenSecurity = {}, onOpenAutoCapture = {}, onOpenTitles = { nav.navigate("titles") }, viewModel = more) }
        composable("titles") { TitlesScreen(onBack = { nav.popBackStack() }, viewModel = book) }
      }
    }
    waitText("칭호 ", substring = true)
    rule.onNode(hasText("칭호 ", substring = true) and androidx.compose.ui.test.hasClickAction()).performScrollTo().performClick()
    rule.waitTag("titles_summary")
    // 쉬움 필터: 쉬운 칭호 '첫 장'(1번)은 보이고, 어려운 칭호(18번)는 안 보인다.
    // 필터 칩은 가로 스크롤 줄 안에 있어 performScrollTo가 세로로는 움직이지 않는다: 아래 목록까지 먼저 내린다.
    rule.waitTag("title_1")
    rule.onNodeWithTag("title_1").performScrollTo()
    rule.onNode(hasText("쉬움") and androidx.compose.ui.test.isSelectable()).performClick()
    rule.waitTag("title_1")
    rule.waitUntil(10_000) { rule.onAllNodes(hasTestTag("title_18")).fetchSemanticsNodes().isEmpty() }
    // '첫 장'은 내역이 있으니 받은 상태: 상세 시트에서 강조색 '민트'를 적용한다.
    rule.onNodeWithTag("title_1").performScrollTo().performClick()
    rule.waitTag("title_sheet")
    waitText("적용하기")
    rule.onNodeWithText("적용하기").performClick()
    val s = eventually(read = { settings.current() }) { it.scoreAccent == ScoreAccent.MINT }
    assertEquals(ScoreAccent.MINT, s.scoreAccent)
    waitText("쓰는 중")
    // 시트를 닫고 점수 꾸미기에서 게이지 '반원'을 고른다(기본으로 늘 열려 있는 모양).
    rule.onNodeWithContentDescriptionFirst("닫기")
    rule.onNodeWithTag("titles_decor").performScrollTo()
    rule.onAllNodes(hasText("반원") and androidx.compose.ui.test.isSelectable()).onFirst().performClick()
    assertEquals(com.moneyflow.domain.GaugeStyle.HALF, eventually(read = { settings.current().scoreGauge }) { it == com.moneyflow.domain.GaugeStyle.HALF })
  }

  private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onNodeWithContentDescriptionFirst(desc: String) {
    onAllNodes(hasContentDescription(desc)).onFirst().performClick()
    waitForIdle()
  }

  private fun familyVm(family: FamilyRepository, sync: FamilySyncRepository, s: SettingsRepository, clock: DeviceClock) =
    FamilyViewModel(context(), family, sync, s, bus, clock)

  /** 가족 탭: 생활비 / 받을 돈 / 경조사 칸, '받았어요' 표시. */
  @Test fun familyLedgersMarkReceived() {
    runBlocking {
      val acc = ledger.addAccount(bankAccount("우리카드"))
      fun t(amount: Long, kind: DealKind, people: String?, memo: String, type: TransactionType = TransactionType.EXPENSE) = TransactionEntity(
        type = type, amount = amount, category = if (kind == DealKind.EVENT && type == TransactionType.INCOME) "기타수입" else "식비",
        accountId = acc, timestamp = nov21.instant.toEpochMilli() - 86_400_000L, memo = memo, dealKind = kind, splitPeople = people
      )
      ledger.addTransaction(t(30_000, DealKind.RECEIVABLE, "지수", "빌려준 돈"))
      ledger.addTransaction(t(100_000, DealKind.EVENT, null, "지영 결혼식"))
    }
    val backups = BackupRepository(db, settings, nov21)
    val family = FamilyRepository(db, backups, settings, nov21)
    val sync = FamilySyncRepository(DriveRepository(settings, PlainSecrets, nov21), backups, family, settings, PlainSecrets, nov21)
    val vm = familyVm(family, sync, settings, nov21)
    val ledgers = DealLedgerViewModel(ledger, settings, nov21, family)
    show { FamilyScreen(onBack = null, viewModel = vm, ledgerViewModel = ledgers) }
    rule.waitTag("family_tabs")
    rule.onNodeWithText("받을 돈").performClick()
    rule.waitTag("debts_summary")
    rule.onNode(hasContentDescription("지수 빌려준 돈 받았어요")).performScrollTo().performClick()
    rule.waitUntil(10_000) { rule.onAllNodes(hasText("✓ 받음")).fetchSemanticsNodes().isNotEmpty() }
    rule.onNodeWithText("다 받았어요").assertExists()
    rule.onNodeWithText("경조사").performClick()
    rule.waitTag("events_summary")
    waitText("지영 결혼식", substring = true)
  }

  /** 가족 공유: '모두 함께'는 확인 후 바뀌고, 구성원 내보내기는 새 가족 비밀번호를 보여 준다 (가짜 드라이브). */
  @Test fun familyShareScopeAndRemoveMember() {
    val folder = FakeDriveFolder()
    class Phone(name: String) {
      val db: AppDatabase = deviceDb()
      val settings: SettingsRepository = deviceSettings()
      val ledger = LedgerRepository(db, nov21)
      val backups = BackupRepository(db, settings, nov21)
      val family = FamilyRepository(db, backups, settings, nov21)
      val drive = DriveRepository(settings, PlainSecrets, nov21).also { d -> d.clientFactory = { DriveClient(it, folder) } }
      val sync = FamilySyncRepository(drive, backups, family, settings, PlainSecrets, nov21)
      init {
        runBlocking {
          val acc = ledger.addAccount(bankAccount("$name 통장"))
          ledger.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = 20_000, category = "식비", accountId = acc, timestamp = nov21.instant.toEpochMilli(), memo = "$name 점심"))
          drive.importKey(fakeServiceAccountJson)
          drive.chooseFolder(drive.sharedFolders().single())
          sync.setup(name, "family12")
          val file = FamilySyncRepository.fileNameFor(name)
          folder.add(file, sync.familyFileBytes())
          sync.fileCreated(file, sync.dataGeneration())
        }
      }
    }
    val me = Phone("세윤")
    val wife = Phone("아내")
    try {
      runBlocking { me.sync.sync() }
      assertEquals("아내", runBlocking { me.family.members.first().single().name })
      val vm = familyVm(me.family, me.sync, me.settings, nov21)
      show { FamilyShareScreen({}, {}, viewModel = vm) }
      rule.waitTag("family_scope")
      // 범위 넓히기는 확인 창을 거친다.
      rule.onNodeWithText(FamilyShareScope.ALL.label).performScrollTo().performClick()
      waitText("'모두 함께'로 넓힐까요?")
      assertEquals(FamilyShareScope.SHARED_ONLY, runBlocking { me.settings.current().familyShareScope })
      rule.onNodeWithText("모두 함께 보기").performClick()
      assertEquals(FamilyShareScope.ALL, eventually(read = { me.settings.current().familyShareScope }) { it == FamilyShareScope.ALL })
      // 구성원 '아내' → 내보내기 → 확인 → 새 가족 비밀번호.
      rule.onAllNodesWithText("아내").onFirst().performScrollTo().performClick()
      rule.waitTag("family_remove_member")
      rule.onNodeWithTag("family_remove_member").performClick()
      waitText("아내님을 내보낼까요?")
      rule.onNodeWithText("내보내기").performClick()
      rule.waitUntil(20_000) { rule.onAllNodes(hasTestTag("family_new_password")).fetchSemanticsNodes().isNotEmpty() }
      val members = eventually(read = { me.family.members.first() }) { it.isEmpty() }
      assertTrue("removed member's records are gone", members.isEmpty())
      val newPw = runBlocking { me.settings.current().familySyncPasswordEncrypted }
      assertTrue("password rotated", newPw != null && newPw != PlainSecrets.encrypt("family12"))
    } finally {
      me.db.close(); wife.db.close()
    }
  }

  /** 전체 → 휴지통: 지운 내역이 보이고 '되살리기'로 돌아온다. */
  @Test fun trashRestoresDeletedRecord() {
    val id = runBlocking {
      val acc = ledger.addAccount(bankAccount("생활비 통장", 500_000))
      val txId = ledger.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = 12_800, category = "생활/마트", accountId = acc, timestamp = nov21.instant.toEpochMilli(), memo = "쿠팡 세탁세제"))
      val tx = ledger.transactions.first().first { it.memo == "쿠팡 세탁세제" }
      ledger.deleteTransaction(tx)
      assertTrue(ledger.transactions.first().none { it.memo == "쿠팡 세탁세제" })
      txId
    }
    val more = settingsVm()
    val trash = TrashViewModel(ledger, bus, nov21)
    show {
      val nav = rememberNavController()
      NavHost(nav, startDestination = "more") {
        composable("more") { SettingsScreen(onBack = null, onOpenSecurity = {}, onOpenAutoCapture = {}, onOpenTrash = { nav.navigate("trash") }, viewModel = more) }
        composable("trash") { TrashScreen(onBack = { nav.popBackStack() }, viewModel = trash) }
      }
    }
    waitText("휴지통")
    // "휴지통"은 묶음 제목과 줄에 모두 있다: 누를 수 있는 줄을 누른다.
    rule.onNode(hasText("휴지통") and androidx.compose.ui.test.hasClickAction()).performScrollTo().performClick()
    rule.waitTag("trash_row_$id")
    rule.onNodeWithTag("trash_restore_$id").performClick()
    val back = eventually(read = { ledger.transactions.first() }) { list -> list.any { it.memo == "쿠팡 세탁세제" } }
    assertTrue("restored", back.any { it.memo == "쿠팡 세탁세제" })
    rule.waitUntil(5_000) { rule.onAllNodes(hasTestTag("trash_row_$id")).fetchSemanticsNodes().isEmpty() }
  }

  /** 분석 카드: '근거 보기'를 펼치고, '다른 질문 보기'에서 다른 질문의 답을 연다. */
  @Test fun analystCardEvidenceAndOtherQuestions() {
    val vm = analyticsVm(nov21)
    show { AnalyticsScreen({}, viewModel = vm) }
    rule.waitTag("analyst_card")
    rule.onNodeWithTag("analyst_label").assertExists()
    rule.onNodeWithText("자동 분석").assertExists()
    waitText("근거 보기")
    rule.onAllNodesWithText("근거 보기").onFirst().performClick()
    waitText("이 휴대폰에 기록된 내역으로 계산했어요.")
    val titles = com.moneyflow.domain.AnalysisQuestion.entries.map { it.title }
    val shownBefore = titles.filter { rule.onAllNodes(hasText(it)).fetchSemanticsNodes().isNotEmpty() }.toSet()
    rule.onNodeWithTag("analyst_more").performScrollTo().performClick()
    // 펼친 목록에만 있는 질문(처음엔 안 보이던 것) 하나를 눌러 답을 연다.
    rule.waitUntil(10_000) { titles.any { it !in shownBefore && rule.onAllNodes(hasText(it)).fetchSemanticsNodes().isNotEmpty() } }
    val before = rule.onAllNodes(hasText("근거 보기")).fetchSemanticsNodes().size
    val other = titles.first { it !in shownBefore && rule.onAllNodes(hasText(it)).fetchSemanticsNodes().isNotEmpty() }
    rule.onAllNodesWithText(other).onFirst().performScrollTo().performClick()
    rule.waitUntil(10_000) {
      rule.onAllNodes(hasText("근거 보기")).fetchSemanticsNodes().size > before ||
        rule.onAllNodes(hasText("자동 분석")).fetchSemanticsNodes().size > 1
    }
  }

  /** 위젯 설정: 3개까지 고르고(4번째는 막힘) 금액 가리기를 켜서 저장. */
  @Test fun widgetConfigPicksThreeAndMasks() {
    var saved: WidgetConfig? = null
    show { WidgetConfigScreen(WidgetConfig.DEFAULT, forWidget = true, onSave = { saved = it }, onCancel = {}) }
    rule.waitTag("widget_cfg_item_month")
    rule.onNodeWithTag("widget_cfg_item_month").performScrollTo().performClick()
    // 이미 3개: 살림 점수는 고를 수 없다.
    rule.onNodeWithTag("widget_cfg_item_score").performScrollTo().performClick()
    rule.onNodeWithTag("widget_cfg_mask").performScrollTo().performClick()
    rule.onNodeWithTag("widget_cfg_save").performClick()
    rule.waitUntil(5_000) { saved != null }
    val cfg = saved!!
    assertEquals(listOf(WidgetItem.REMAINING, WidgetItem.TODAY, WidgetItem.MONTH), cfg.items)
    assertTrue(cfg.maskAmounts)
    assertTrue(cfg.showAddButton)
    assertNull(cfg.items.firstOrNull { it == WidgetItem.SCORE })
  }
}
