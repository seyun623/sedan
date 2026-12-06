package com.moneyflow.ui.transaction

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.moneyflow.MainActivity
import com.moneyflow.R
import com.moneyflow.data.model.TransactionType

/**
 * App-icon shortcuts (long-press the icon): "지출 추가" / "수입 추가" open the 빠른 추가 sheet.
 * Dynamic shortcuts, so the intent always names this build's own MainActivity (debug builds have
 * another application id). The intent carries only the type: nothing a stranger could misuse,
 * and with an app lock the lock screen still comes first.
 */
object QuickAddShortcuts {
  const val ACTION = "com.moneyflow.action.QUICK_ADD"
  private const val EXTRA_TYPE = "com.moneyflow.extra.QUICK_TYPE"
  const val ID_EXPENSE = "quick_add_expense"
  const val ID_INCOME = "quick_add_income"

  fun intent(context: Context, type: TransactionType): Intent =
    Intent(context, MainActivity::class.java)
      .setAction(ACTION)
      .putExtra(EXTRA_TYPE, if (type == TransactionType.INCOME) TransactionType.INCOME.name else TransactionType.EXPENSE.name)

  fun shortcuts(context: Context): List<ShortcutInfoCompat> = listOf(
    ShortcutInfoCompat.Builder(context, ID_EXPENSE)
      .setShortLabel("지출 추가")
      .setLongLabel("지출 빠르게 추가")
      .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_expense))
      .setIntent(intent(context, TransactionType.EXPENSE))
      .setRank(0)
      .build(),
    ShortcutInfoCompat.Builder(context, ID_INCOME)
      .setShortLabel("수입 추가")
      .setLongLabel("수입 빠르게 추가")
      .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_income))
      .setIntent(intent(context, TransactionType.INCOME))
      .setRank(1)
      .build()
  )

  /** Publishes the shortcuts (safe to call on every start; failures are ignored). */
  fun publish(context: Context) {
    runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts(context)) }
  }

  /** The type a shortcut [intent] asks for (EXPENSE or INCOME), or null. Marks the intent handled. */
  fun take(intent: Intent?): TransactionType? {
    if (intent?.action != ACTION) return null
    val type = when (intent.getStringExtra(EXTRA_TYPE)) {
      TransactionType.INCOME.name -> TransactionType.INCOME
      else -> TransactionType.EXPENSE
    }
    intent.action = Intent.ACTION_MAIN
    return type
  }
}
