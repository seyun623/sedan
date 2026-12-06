package com.moneyflow.screenshots

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.lifecycle.SavedStateHandle
import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.repository.BudgetRepository
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.RecurringRepository
import com.moneyflow.data.repository.SampleDataSeeder
import com.moneyflow.data.repository.SettingsRepository
import com.moneyflow.data.repository.ThemeMode
import com.moneyflow.domain.MonthlyStatsCalculator
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import com.moneyflow.ui.common.SelectedMonthStore
import com.moneyflow.ui.common.UserMessageBus
import com.moneyflow.ui.theme.MoneyFlowTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime

/**
 * 큰 글씨(글자 크기 130% / 200%)와 좁은 화면(320dp)에서 주요 화면을 그려 본다.
 *
 * - 화면이 오류 없이 그려지는지 확인한다.
 * - 잘리거나(…) 넘친 글자를 build/a11y/overflow.txt 에 적는다 (점검용).
 * - 금액·버튼·탭처럼 잘리면 안 되는 글자(아래 [mustFit])는 잘리면 실패한다.
 * - PNG 는 build/screenshots/a11y_* 로 남긴다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h700dp-xhdpi")
class LargeFontTest {
  @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

  private lateinit var db: AppDatabase
  private lateinit var ledger: LedgerRepository
  private lateinit var budgets: BudgetRepository
  private lateinit var recurring: RecurringRepository
  private lateinit var settings: SettingsRepository
  private lateinit var seeder: SampleDataSeeder
  private val clock = FakeClock(LocalDateTime.of(2026, 11, 21, 12, 0))
  private val bus = UserMessageBus()
  private val stats = MonthlyStatsCalculator(clock.zone)

  @Before fun setUp() = runBlocking {
    db = inMemoryDb()
    ledger = LedgerRepository(db, clock)
    budgets = BudgetRepository(db)
    recurring = RecurringRepository(db, ledger, clock)
    settings = testSettingsRepository()
    seeder = SampleDataSeeder(ledger, budgets, recurring, clock)
    seeder.seed()
  }

  @After fun tearDown() = db.close()

  /** Texts that must never be cut: amounts (…원), tabs, buttons. */
  private fun mustFit(text: String): Boolean =
    text.endsWith("원") || text in setOf("홈", "가계부", "분석", "가족", "더보기", "저장", "지출", "수입", "이체")

  private fun render(name: String, scale: Float, content: @Composable () -> Unit): List<String> {
    compose.mainClock.autoAdvance = false
    compose.setContent {
      val d = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
        MoneyFlowTheme(themeMode = ThemeMode.LIGHT) {
          androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(com.moneyflow.ui.theme.Gray100)) { content() }
        }
      }
    }
    repeat(8) {
      Thread.sleep(120)
      org.robolectric.shadows.ShadowLooper.idleMainLooper()
      compose.mainClock.advanceTimeBy(500)
    }
    val view = compose.activity.window.decorView
    val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
    view.draw(android.graphics.Canvas(bmp))
    val tag = "a11y_${name}_${(scale * 100).toInt()}"
    File("build/screenshots").apply { mkdirs() }.let { dir ->
      File(dir, "$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    val overflow = mutableListOf<String>()
    fun visit(n: SemanticsNode) {
      val texts = n.config.getOrNull(SemanticsProperties.Text)
      val layout = n.config.getOrNull(SemanticsActions.GetTextLayoutResult)
      if (texts != null && layout != null) {
        val out = mutableListOf<TextLayoutResult>()
        layout.action?.invoke(out)
        out.firstOrNull()?.let { r ->
          val cut = r.multiParagraph.didExceedMaxLines ||
            (0 until r.lineCount).any { r.isLineEllipsized(it) } ||
            r.multiParagraph.height > r.size.height + 1f
          if (cut) overflow += texts.joinToString(" ") { it.text }.replace('⁠'.toString(), "")
        }
      }
      n.children.forEach { visit(it) }
    }
    visit(compose.onRoot(useUnmergedTree = true).fetchSemanticsNode())
    File("build/a11y").apply { mkdirs() }.let { dir ->
      File(dir, "overflow.txt").appendText("== $tag (${overflow.size})\n" + overflow.joinToString("") { "  $it\n" })
    }
    return overflow
  }

  private fun check(name: String, scale: Float, content: @Composable () -> Unit) {
    val cut = render(name, scale, content).filter(::mustFit)
    assertTrue("$name @${scale}x: cut text $cut", cut.isEmpty())
  }

  private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onRoot(useUnmergedTree: Boolean) =
    onNode(androidx.compose.ui.test.isRoot(), useUnmergedTree)

  private fun monthStore() = SelectedMonthStore(clock)
  private fun titlesRepo() = com.moneyflow.data.repository.TitlesRepository(db, ledger, settings, recurring, clock)
  private fun homeVm() = com.moneyflow.ui.home.HomeViewModel(
    ledger, budgets, settings, com.moneyflow.data.repository.CardRepository(db, clock), seeder, stats, bus, clock, recurring, titlesRepo(), db
  )

  @Test fun home130() { val vm = homeVm(); check("home", 1.3f) { com.moneyflow.ui.home.HomeScreen({}, {}, {}, {}, {}, {}, {}, {}, viewModel = vm) } }


  @Test fun home200() { val vm = homeVm(); check("home", 2.0f) { com.moneyflow.ui.home.HomeScreen({}, {}, {}, {}, {}, {}, {}, {}, viewModel = vm) } }

  @Test fun ledger130() {
    val vm = com.moneyflow.ui.ledger.LedgerViewModel(ledger, monthStore(), stats, bus, clock, settings)
    check("ledger", 1.3f) { com.moneyflow.ui.ledger.LedgerScreen({}, {}, viewModel = vm) }
  }


  @Test fun ledger200() {
    val vm = com.moneyflow.ui.ledger.LedgerViewModel(ledger, monthStore(), stats, bus, clock, settings)
    check("ledger", 2.0f) { com.moneyflow.ui.ledger.LedgerScreen({}, {}, viewModel = vm) }
  }

  @Test fun analytics130() {
    val vm = com.moneyflow.ui.analytics.AnalyticsViewModel(
      ledger, monthStore(), stats, clock, budgets, settings, recurring, com.moneyflow.data.repository.CardRepository(db, clock),
      com.moneyflow.ai.AnalysisWriter({ null }, { "" })
    )
    check("analytics", 1.3f) { com.moneyflow.ui.analytics.AnalyticsScreen({}, viewModel = vm) }
  }


  @Test fun analytics200() {
    val vm = com.moneyflow.ui.analytics.AnalyticsViewModel(
      ledger, monthStore(), stats, clock, budgets, settings, recurring, com.moneyflow.data.repository.CardRepository(db, clock),
      com.moneyflow.ai.AnalysisWriter({ null }, { "" })
    )
    check("analytics", 2.0f) { com.moneyflow.ui.analytics.AnalyticsScreen({}, viewModel = vm) }
  }

  @Test fun budget130() {
    val vm = com.moneyflow.ui.budget.BudgetViewModel(ledger, budgets, recurring, monthStore(), stats, bus, clock, settings)
    check("budget", 1.3f) { com.moneyflow.ui.budget.BudgetScreen({}, viewModel = vm) }
  }


  @Test fun budget200() {
    val vm = com.moneyflow.ui.budget.BudgetViewModel(ledger, budgets, recurring, monthStore(), stats, bus, clock, settings)
    check("budget", 2.0f) { com.moneyflow.ui.budget.BudgetScreen({}, viewModel = vm) }
  }

  @Test fun form130() {
    val ai = com.moneyflow.ai.AiService(settings, com.moneyflow.testing.PlainSecretStore, com.moneyflow.ai.GeminiClient(), com.moneyflow.ai.OpenAiCompatClient())
    val vm = com.moneyflow.ui.transaction.TransactionFormViewModel(
      SavedStateHandle(), ledger, com.moneyflow.ai.CategorySuggester(ai, db, clock), settings, com.moneyflow.data.repository.CardRepository(db, clock), bus,
      com.moneyflow.domain.receipt.ReceiptReading(
        androidx.test.core.app.ApplicationProvider.getApplicationContext(), settings, com.moneyflow.testing.PlainSecretStore,
        com.moneyflow.ai.GoogleVisionClient(), com.moneyflow.domain.receipt.AiReceiptReader(ai)
      ),
      com.moneyflow.ui.common.PrefillStore()
    )
    check("form", 1.3f) { com.moneyflow.ui.transaction.TransactionFormScreen({}, viewModel = vm) }
  }


  @Test fun form200() {
    val ai = com.moneyflow.ai.AiService(settings, com.moneyflow.testing.PlainSecretStore, com.moneyflow.ai.GeminiClient(), com.moneyflow.ai.OpenAiCompatClient())
    val vm = com.moneyflow.ui.transaction.TransactionFormViewModel(
      SavedStateHandle(), ledger, com.moneyflow.ai.CategorySuggester(ai, db, clock), settings, com.moneyflow.data.repository.CardRepository(db, clock), bus,
      com.moneyflow.domain.receipt.ReceiptReading(
        androidx.test.core.app.ApplicationProvider.getApplicationContext(), settings, com.moneyflow.testing.PlainSecretStore,
        com.moneyflow.ai.GoogleVisionClient(), com.moneyflow.domain.receipt.AiReceiptReader(ai)
      ),
      com.moneyflow.ui.common.PrefillStore()
    )
    check("form", 2.0f) { com.moneyflow.ui.transaction.TransactionFormScreen({}, viewModel = vm) }
  }

  @Test fun recap130() {
    val dec2 = FakeClock(LocalDateTime.of(2026, 12, 2, 9, 0))
    val vm = com.moneyflow.ui.analytics.RecapViewModel(SavedStateHandle(), ledger, budgets, settings, dec2, bus)
    check("recap", 1.3f) { com.moneyflow.ui.analytics.RecapScreen({}, viewModel = vm) }
  }


  @Test fun recap200() {
    val dec2 = FakeClock(LocalDateTime.of(2026, 12, 2, 9, 0))
    val vm = com.moneyflow.ui.analytics.RecapViewModel(SavedStateHandle(), ledger, budgets, settings, dec2, bus)
    check("recap", 2.0f) { com.moneyflow.ui.analytics.RecapScreen({}, viewModel = vm) }
  }

  @Test fun titles130() {
    val vm = com.moneyflow.ui.titles.TitlesViewModel(titlesRepo(), settings)
    check("titles", 1.3f) { com.moneyflow.ui.titles.TitlesScreen({}, viewModel = vm) }
  }


  @Test fun titles200() {
    val vm = com.moneyflow.ui.titles.TitlesViewModel(titlesRepo(), settings)
    check("titles", 2.0f) { com.moneyflow.ui.titles.TitlesScreen({}, viewModel = vm) }
  }

  @Test fun widgetConfig130() = check("widget_config", 1.3f) {
    com.moneyflow.widget.WidgetConfigScreen(com.moneyflow.widget.WidgetConfig.DEFAULT, forWidget = true, onSave = {}, onCancel = {})
  }

  @Test fun widgetConfig200() = check("widget_config", 2.0f) {
    com.moneyflow.widget.WidgetConfigScreen(com.moneyflow.widget.WidgetConfig.DEFAULT, forWidget = true, onSave = {}, onCancel = {})
  }

  @Test fun quickAdd130() {
    val vm = com.moneyflow.ui.transaction.QuickAddViewModel(ledger, bus)
    check("quickadd", 1.3f) { com.moneyflow.ui.transaction.QuickAddSheet(com.moneyflow.data.model.TransactionType.EXPENSE, {}, {}, viewModel = vm, asSheet = false) }
  }

  @Test fun quickAdd200() {
    val vm = com.moneyflow.ui.transaction.QuickAddViewModel(ledger, bus)
    check("quickadd", 2.0f) { com.moneyflow.ui.transaction.QuickAddSheet(com.moneyflow.data.model.TransactionType.EXPENSE, {}, {}, viewModel = vm, asSheet = false) }
  }
}
