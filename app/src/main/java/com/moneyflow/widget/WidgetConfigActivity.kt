package com.moneyflow.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.moneyflow.ui.common.Mf
import com.moneyflow.ui.common.MfCard
import com.moneyflow.ui.common.MfCardTitle
import com.moneyflow.ui.common.MfInfoBox
import com.moneyflow.ui.common.MfSectionLabel
import com.moneyflow.ui.common.MfSwitchRow
import com.moneyflow.ui.theme.CardSurface
import com.moneyflow.ui.theme.Gray100
import com.moneyflow.ui.theme.Gray200
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.MoneyFlowTheme
import com.moneyflow.ui.theme.OnBrand
import com.moneyflow.ui.theme.TossBlue
import kotlinx.coroutines.launch

/**
 * 위젯 설정: shown when the main widget is placed (and again from the widget's reconfigure
 * button on Android 12+). Opened from 전체 → 화면 → 위젯 설정 without a widget id, it edits the
 * default and applies it to every placed widget.
 */
class WidgetConfigActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
      ?: AppWidgetManager.INVALID_APPWIDGET_ID
    // This activity is exported for the launcher. Only accept (a) a widget id that belongs to this app's
    // provider, or (b) the in-app "위젯 설정" path, which goes through a non-exported alias.
    val providerPackage = if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID)
      runCatching { AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider?.packageName }.getOrNull()
    else null
    val access = configAccess(widgetId, providerPackage, packageName, intent?.component?.className)
    if (access == ConfigAccess.REJECT) {
      setResult(RESULT_CANCELED)
      finish()
      return
    }
    val forWidget = access == ConfigAccess.WIDGET
    // Backing out of placement must not leave a half-set widget.
    if (forWidget) setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
    val initial = if (forWidget) WidgetConfigStore.get(this, widgetId) else WidgetConfigStore.getDefault(this)
    enableEdgeToEdge()
    setContent {
      MoneyFlowTheme {
        WidgetConfigScreen(
          initial = initial,
          forWidget = forWidget,
          onSave = { config ->
            if (forWidget) {
              WidgetConfigStore.put(this, widgetId, config)
            } else {
              WidgetConfigStore.putDefault(this, config)
              placedWidgetIds(this).forEach { WidgetConfigStore.put(this, it, config) }
            }
            lifecycleScope.launch {
              runCatching {
                if (forWidget) SpendingWidget.update(this@WidgetConfigActivity, intArrayOf(widgetId)) else SpendingWidget.updateAll(this@WidgetConfigActivity)
              }
              if (forWidget) setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
              finish()
            }
          },
          onCancel = { finish() }
        )
      }
    }
  }

  companion object {
    /** Non-exported alias used by 전체 → 위젯 설정 (see AndroidManifest). */
    const val INTERNAL_ALIAS = "com.moneyflow.widget.WidgetConfigInternal"

    /** Intent for the in-app settings row: goes through the non-exported alias. */
    fun internalIntent(context: Context): Intent = Intent().setClassName(context, INTERNAL_ALIAS)

    fun placedWidgetIds(context: Context): IntArray =
      AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, SpendingWidgetProvider::class.java))
  }
}

@Composable
internal fun WidgetConfigScreen(
  initial: WidgetConfig,
  forWidget: Boolean,
  onSave: (WidgetConfig) -> Unit,
  onCancel: () -> Unit
) {
  var config by remember { mutableStateOf(initial) }
  Column(
    Modifier
      .fillMaxSize()
      .background(Gray100)
      .safeDrawingPadding()
  ) {
    Column(
      Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text(
        "위젯 설정",
        modifier = Modifier.semantics { heading() },
        fontSize = Mf.TitleSize, fontWeight = FontWeight.Bold, color = Gray900
      )
      if (!forWidget) MfInfoBox("홈 화면에 놓인 위젯 모두와, 앞으로 놓을 위젯에 적용돼요.")
      WidgetPreview(config)
      MfCard {
        MfCardTitle("보여 줄 항목")
        Text(
          "최대 ${WidgetConfig.MAX_ITEMS}개 · 고른 순서대로 위에서부터 보여요. 첫 번째 항목이 크게 보여요.",
          fontSize = Mf.SecondarySize, lineHeight = 20.sp, color = Gray700
        )
        Spacer(Modifier.height(4.dp))
        WidgetItem.entries.forEach { item ->
          val order = config.items.indexOf(item)
          val full = order < 0 && config.items.size >= WidgetConfig.MAX_ITEMS
          ItemRow(item, order, enabled = !full, onToggle = { config = config.toggle(item) })
        }
      }
      MfCard {
        MfSectionLabel("더 하기")
        MfSwitchRow(
          title = "기록 버튼 보이기",
          subtitle = "위젯에서 바로 '+ 기록'을 눌러 내역을 적어요",
          checked = config.showAddButton,
          onCheckedChange = { config = config.copy(showAddButton = it) },
          modifier = Modifier.testTag("widget_cfg_add")
        )
        MfSwitchRow(
          title = "금액 가리기",
          subtitle = "홈 화면에서 금액을 ●●●원으로 가려요. 앱을 열면 그대로 보여요",
          checked = config.maskAmounts,
          onCheckedChange = { config = config.copy(maskAmounts = it) },
          modifier = Modifier.testTag("widget_cfg_mask")
        )
      }
    }
    Row(
      Modifier
        .fillMaxWidth()
        .background(CardSurface)
        .padding(16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Button(
        onClick = onCancel,
        modifier = Modifier.weight(1f).heightIn(min = 56.dp),
        shape = RoundedCornerShape(16.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Gray200, contentColor = Gray900)
      ) { Text("취소", fontSize = Mf.BodySize, fontWeight = FontWeight.SemiBold) }
      Button(
        onClick = { onSave(config) },
        enabled = config.items.isNotEmpty(),
        modifier = Modifier.weight(2f).heightIn(min = 56.dp).testTag("widget_cfg_save"),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = TossBlue, contentColor = OnBrand)
      ) {
        Text(if (config.items.isEmpty()) "하나 이상 골라 주세요" else "저장", fontSize = Mf.BodySize, fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
private fun ItemRow(item: WidgetItem, order: Int, enabled: Boolean, onToggle: () -> Unit) {
  val selected = order >= 0
  Row(
    Modifier
      .fillMaxWidth()
      .heightIn(min = Mf.RowHeight)
      .toggleable(value = selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
      .semantics { stateDescription = if (selected) "${order + 1}번째로 보여요" else if (enabled) "고르지 않음" else "3개를 이미 골랐어요" }
      .padding(vertical = 8.dp)
      .testTag("widget_cfg_item_${item.name.lowercase()}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Box(
      Modifier
        .size(28.dp)
        .clip(CircleShape)
        .background(if (selected) TossBlue else CardSurface)
        .border(1.5.dp, if (selected) TossBlue else Gray200, CircleShape),
      contentAlignment = Alignment.Center
    ) {
      // Fixed size inside the 28dp circle (the order is also spoken via stateDescription).
      if (selected) {
        val fixed = with(androidx.compose.ui.platform.LocalDensity.current) { 14.dp.toSp() }
        Text("${order + 1}", color = OnBrand, fontSize = fixed, lineHeight = fixed, fontWeight = FontWeight.Bold)
      }
    }
    Column(Modifier.weight(1f)) {
      Text(item.label, fontSize = Mf.BodySize, fontWeight = FontWeight.Medium, color = if (enabled) Gray900 else Gray700)
      Text(
        when (item) {
          WidgetItem.REMAINING -> "이번 달 예산에서 남은 돈과 막대"
          WidgetItem.TODAY -> "오늘 쓴 돈"
          WidgetItem.MONTH -> "이번 달에 쓴 돈"
          WidgetItem.SCORE -> "100점 만점 살림 점수 (홈에서 숨기면 위젯에서도 숨겨요)"
          WidgetItem.UPCOMING -> "7일 안에 나갈 카드 결제·고정 거래 중 가장 가까운 것"
        },
        fontSize = Mf.SecondarySize, lineHeight = 20.sp, color = Gray700
      )
    }
  }
}

/** A rough picture of the widget with example numbers (no real data on this screen). */
@Composable
private fun WidgetPreview(config: WidgetConfig) {
  val sample = WidgetContent(
    hidden = false, today = 15_060, month = 1_284_300, monthLabel = "이번 달",
    remainingBudget = 715_700, budgetTotal = 2_000_000
  )
  val d = WidgetDisplay.build(config, sample, score = 89, upcoming = WidgetUpcoming("신한카드 결제", 354_000, 3))
  Column(Modifier.fillMaxWidth()) {
    MfSectionLabel("미리 보기 · 예시 숫자")
    Spacer(Modifier.height(6.dp))
    Column(
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .background(CardSurface)
        .border(1.dp, Gray200, RoundedCornerShape(24.dp))
        .padding(16.dp)
        .semantics(mergeDescendants = true) {},
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Text(d.headlineLabel, fontSize = 14.sp, color = Gray700)
      Text(d.headlineText, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Gray900)
      d.barPercent?.let { p ->
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Gray200)) {
          Box(Modifier.fillMaxWidth(p / 100f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(TossBlue))
        }
      }
      if (d.headlineSub.isNotEmpty()) Text(d.headlineSub, fontSize = 14.sp, color = Gray700)
      val large = com.moneyflow.ui.common.mfLargeFont()
      d.rows.forEachIndexed { i, (label, value) ->
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(label, fontSize = 14.sp, color = Gray700)
          Text(value, Modifier.weight(1f).padding(start = 8.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Gray900, maxLines = 1, textAlign = androidx.compose.ui.text.style.TextAlign.End)
          if (i == d.rows.lastIndex && d.showAddButton && !large) AddChip()
        }
      }
      // Large font: the "+ 기록" chip gets its own line so the amount next to it is not cut.
      if ((d.rows.isEmpty() || large) && d.showAddButton) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { AddChip() }
    }
  }
}

@Composable
private fun AddChip() {
  Box(
    Modifier
      .padding(start = 8.dp)
      .heightIn(min = 40.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(TossBlue)
      .padding(horizontal = 16.dp),
    contentAlignment = Alignment.Center
  ) { Text("+ 기록", color = OnBrand, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
}


enum class ConfigAccess { WIDGET, DEFAULTS, REJECT }

/**
 * Who may open the widget settings. [widgetId] must belong to this app's widget provider
 * ([providerPackage] == [ownPackage]); without a widget id only the non-exported in-app alias may
 * open it (other apps can't target that component), so they can't change the default widget config.
 */
fun configAccess(widgetId: Int, providerPackage: String?, ownPackage: String, componentClass: String?): ConfigAccess = when {
  widgetId != AppWidgetManager.INVALID_APPWIDGET_ID ->
    if (providerPackage != null && providerPackage == ownPackage) ConfigAccess.WIDGET else ConfigAccess.REJECT
  componentClass == WidgetConfigActivity.INTERNAL_ALIAS -> ConfigAccess.DEFAULTS
  else -> ConfigAccess.REJECT
}
