package com.moneyflow.widget

import android.content.Context
import com.moneyflow.util.Formatters

/** What a home-screen widget can show (3.5: 위젯 놓을 때 항목 고르기). */
enum class WidgetItem(val label: String) {
  REMAINING("남은 예산"),
  TODAY("오늘 지출"),
  MONTH("이번 달 지출"),
  SCORE("살림 점수"),
  UPCOMING("다가오는 결제");
}

/**
 * One widget's choices: up to [MAX_ITEMS] items in order (the first is shown big),
 * the "+ 기록" button, and whether amounts are masked as "●●●원".
 */
data class WidgetConfig(
  val items: List<WidgetItem> = DEFAULT_ITEMS,
  val showAddButton: Boolean = true,
  val maskAmounts: Boolean = false
) {
  fun encode(): String =
    "items=" + items.joinToString(",") { it.name } + ";add=" + (if (showAddButton) 1 else 0) + ";mask=" + (if (maskAmounts) 1 else 0)

  /** Adds [item] at the end, or removes it if already chosen; never more than [MAX_ITEMS]. */
  fun toggle(item: WidgetItem): WidgetConfig = when {
    item in items -> copy(items = items - item)
    items.size >= MAX_ITEMS -> this
    else -> copy(items = items + item)
  }

  companion object {
    const val MAX_ITEMS = 3
    /** 3.4 기본형: 남은 예산 + 오늘 지출 + 기록 버튼. */
    val DEFAULT_ITEMS = listOf(WidgetItem.REMAINING, WidgetItem.TODAY)
    val DEFAULT = WidgetConfig()

    /** Unknown or broken text falls back to the default. */
    fun decode(text: String?): WidgetConfig {
      if (text.isNullOrBlank()) return DEFAULT
      val parts = text.split(';').mapNotNull { p -> p.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
      val items = parts["items"].orEmpty().split(',').mapNotNull { n -> WidgetItem.entries.firstOrNull { it.name == n.trim() } }
        .distinct().take(MAX_ITEMS)
      return WidgetConfig(
        items = items.ifEmpty { DEFAULT_ITEMS },
        showAddButton = parts["add"] != "0",
        maskAmounts = parts["mask"] == "1"
      )
    }
  }
}

/** Per-widget choices, kept on this phone only (not in backups: widgets belong to the launcher). */
object WidgetConfigStore {
  private const val PREFS = "widget_config"
  private const val DEFAULT_KEY = "default"
  private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  /** The widget's own choices, else the default set from 전체 → 화면 → 위젯 설정. */
  fun get(context: Context, appWidgetId: Int): WidgetConfig =
    WidgetConfig.decode(prefs(context).getString("w_$appWidgetId", null) ?: prefs(context).getString(DEFAULT_KEY, null))

  fun put(context: Context, appWidgetId: Int, config: WidgetConfig) =
    prefs(context).edit().putString("w_$appWidgetId", config.encode()).apply()

  fun getDefault(context: Context): WidgetConfig = WidgetConfig.decode(prefs(context).getString(DEFAULT_KEY, null))

  fun putDefault(context: Context, config: WidgetConfig) = prefs(context).edit().putString(DEFAULT_KEY, config.encode()).apply()

  fun remove(context: Context, appWidgetIds: IntArray) =
    prefs(context).edit().apply { appWidgetIds.forEach { remove("w_$it") } }.apply()
}

/** A due payment for the 다가오는 결제 item. */
data class WidgetUpcoming(val title: String, val amount: Long, val daysLeft: Int)

/** Exactly what the medium/large widget draws (pure, testable). */
data class WidgetDisplay(
  val headlineLabel: String,
  val headlineText: String,
  val headlineSub: String,
  /** 0..100 for the budget bar, null = no bar. */
  val barPercent: Int?,
  val headlineIsWarning: Boolean,
  /** Up to two smaller rows under the headline: label to value. */
  val rows: List<Pair<String, String>>,
  val showAddButton: Boolean
) {
  companion object {
    const val MASK = "●●●원"

    fun build(
      config: WidgetConfig,
      content: WidgetContent,
      score: Int? = null,
      scoreHidden: Boolean = false,
      upcoming: WidgetUpcoming? = null
    ): WidgetDisplay {
      if (content.hidden) {
        return WidgetDisplay(content.headlineLabel, content.headlineText, content.headlineSub, null, false, emptyList(), config.showAddButton)
      }
      val mask = config.maskAmounts
      fun money(v: Long) = if (mask) MASK else Formatters.formatCurrency(v)
      fun upcomingWhen(u: WidgetUpcoming) = if (u.daysLeft == 0) "오늘" else "${u.daysLeft}일 뒤"
      fun value(item: WidgetItem): String = when (item) {
        WidgetItem.REMAINING -> when (val left = content.remainingBudget) {
          null -> "예산 없음"
          else -> if (left >= 0) money(left) else "${money(-left)} 넘음"
        }
        WidgetItem.TODAY -> money(content.today)
        WidgetItem.MONTH -> money(content.month)
        WidgetItem.SCORE -> when {
          scoreHidden -> "숨김"
          score == null -> "기록이 쌓이면 보여요"
          else -> "${score}점"
        }
        WidgetItem.UPCOMING -> upcoming?.let { "${it.title} · ${upcomingWhen(it)} · ${money(it.amount)}" } ?: "7일 안에 없어요"
      }
      val items = config.items.ifEmpty { WidgetConfig.DEFAULT_ITEMS }
      val first = items.first()
      val rows = items.drop(1).take(2).map { it.label to value(it) }
      return when (first) {
        WidgetItem.REMAINING -> WidgetDisplay(
          headlineLabel = content.headlineLabel,
          headlineText = if (mask) MASK else content.headlineText,
          headlineSub = when {
            content.remainingBudget == null -> content.headlineSub
            mask -> "예산의 ${content.budgetPercent ?: 0}% 사용"
            else -> content.headlineSub
          },
          barPercent = content.budgetPercent,
          headlineIsWarning = content.isOverBudget,
          rows = rows,
          showAddButton = config.showAddButton
        )
        WidgetItem.TODAY -> WidgetDisplay("오늘 지출", money(content.today), "${content.monthLabel} ${money(content.month)}", null, false, rows, config.showAddButton)
        WidgetItem.MONTH -> WidgetDisplay(
          "${content.monthLabel}에 쓴 돈", money(content.month),
          if (content.remainingBudget == null) "예산을 정하면 남은 돈이 보여요" else "예산의 ${content.budgetPercent ?: 0}% 사용",
          content.budgetPercent, content.isOverBudget, rows, config.showAddButton
        )
        WidgetItem.SCORE -> WidgetDisplay(
          "살림 점수", value(WidgetItem.SCORE), if (scoreHidden || score == null) "" else "100점 만점",
          null, false, rows, config.showAddButton
        )
        WidgetItem.UPCOMING -> WidgetDisplay(
          "다가오는 결제", upcoming?.let { money(it.amount) } ?: "없어요",
          upcoming?.let { "${it.title} · ${upcomingWhen(it)}" } ?: "7일 안에 나갈 결제가 없어요",
          null, false, rows, config.showAddButton
        )
      }
    }
  }
}
