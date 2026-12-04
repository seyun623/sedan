package com.moneyflow.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.ui.theme.MoneyFlowTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 화면 낭독기(TalkBack)가 읽는 정보: 제목, 켬/끔, 선택됨, 금액 읽기, 한 줄로 묶어 읽기. */
@RunWith(RobolectricTestRunner::class)
class DesignKitSemanticsTest {
  @get:Rule val compose = createComposeRule()

  private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

  @Test fun cardTitleAndSectionLabelAreHeadings() {
    compose.setContent { MoneyFlowTheme { Column { MfCardTitle("이번 달 요약"); MfSectionLabel("알림") } } }
    compose.onNodeWithText("이번 달 요약").assert(isHeading())
    compose.onNodeWithText("알림").assert(isHeading())
  }

  @Test fun switchRowIsOneSwitchWithState() {
    compose.setContent {
      var on by remember { mutableStateOf(false) }
      MoneyFlowTheme { MfSwitchRow("예산 알림", checked = on, onCheckedChange = { on = it }, subtitle = "80% 넘으면 알려요") }
    }
    // Title and subtitle merge into the one toggle node.
    val row = compose.onNodeWithText("예산 알림", substring = true)
    row.assert(hasRole(Role.Switch)).assertIsOff()
    row.performClick()
    row.assertIsOn()
    compose.onNodeWithText("80% 넘으면 알려요", substring = true).assert(hasRole(Role.Switch))
  }

  @Test fun segmentedReportsSelectedTab() {
    compose.setContent {
      var sel by remember { mutableStateOf(1) }
      MoneyFlowTheme { MfSegmented(listOf(1 to "혼자", 2 to "부부", 3 to "가족"), sel, { sel = it }) }
    }
    compose.onNodeWithText("혼자").assertIsSelected()
    compose.onNodeWithText("부부").assertIsNotSelected().assert(hasRole(Role.Tab)).performClick()
    compose.onNodeWithText("부부").assertIsSelected()
    compose.onNodeWithText("혼자").assertIsNotSelected()
  }

  @Test fun listRowWithoutClickIsReadAsOneItem() {
    compose.setContent {
      MoneyFlowTheme { MfListRow("생활비 통장", subtitle = "주거래", trailing = { Text("1,200,000원") }) }
    }
    // Merged: the subtitle and trailing amount belong to the same node as the title.
    val node = compose.onNodeWithText("생활비 통장").fetchSemanticsNode()
    val texts = node.config[SemanticsProperties.Text].map { it.text }
    assertEquals(listOf("생활비 통장", "주거래", "1,200,000원"), texts)
  }

  @Test fun clickableListRowIsButton() {
    compose.setContent { MoneyFlowTheme { MfListRow("백업", subtitle = "지난 백업 어제", onClick = {}) } }
    compose.onNodeWithText("백업").assert(hasRole(Role.Button))
  }

  @Test fun amountsAreSpokenWithSign() {
    assertEquals("마이너스 9,460원", spokenAmount(-9_460))
    assertEquals("플러스 3,450,000원", spokenAmount(3_450_000, signed = true))
    assertEquals("1,284,300원", spokenAmount(1_284_300))
    assertEquals("지난달보다 10만원 늘었어요", spokenText("지난달보다 ▲ 10만원"))
    assertEquals("2025년보다 32,000원 줄었어요", spokenText("2025년보다 ▼ 32,000원"))
    assertEquals("마이너스 3.8만원", spokenText("−3.8만원"))
    assertEquals("플러스 12,000원", spokenText("+12,000원"))
    assertEquals("+ 기록", spokenText("+ 기록"))

    compose.setContent { MoneyFlowTheme { MfAmount(-9_460) } }
    compose.onNodeWithContentDescription("마이너스 9,460원").assertExists()
  }

  @Test fun transactionRowSaysKindOfMoney() {
    val tx = TransactionEntity(type = TransactionType.EXPENSE, amount = 5_600, category = "카페/간식", accountId = 1, timestamp = 0, memo = "스타벅스", accountName = "현대카드")
    compose.setContent { MoneyFlowTheme { TransactionRow(tx, onClick = {}) } }
    compose.onNodeWithContentDescription("지출 5,600원", substring = true).assert(hasRole(Role.Button))
  }

  @Test fun iconButtonsHaveLabels() {
    compose.setContent {
      MoneyFlowTheme { IconButton(onClick = {}) { Icon(Icons.Filled.Close, contentDescription = "닫기") } }
    }
    compose.onNodeWithContentDescription("닫기").assert(hasRole(Role.Button))
  }

  @Test fun largeFontGivesMoreLines() {
    var normal = 0
    var large = 0
    var flagNormal = true
    var flagLarge = false
    compose.setContent {
      val d = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(d.density, 1f)) { normal = mfMaxLines(); flagNormal = mfLargeFont() }
      CompositionLocalProvider(LocalDensity provides Density(d.density, 1.3f)) { large = mfMaxLines(); flagLarge = mfLargeFont() }
    }
    compose.waitForIdle()
    assertEquals(1, normal)
    assertEquals(3, large)
    assertEquals(false, flagNormal)
    assertEquals(true, flagLarge)
  }

  @Test fun segmentedTabsAreAtLeast48dpTall() {
    compose.setContent { MoneyFlowTheme { MfSegmented(listOf(1 to "지출", 2 to "수입"), 1, {}) } }
    val h = compose.onNodeWithText("지출").fetchSemanticsNode().size.height
    val min = with(compose.density) { 48.dp.roundToPx() }
    assert(h >= min) { "tab height $h < $min" }
  }
}
