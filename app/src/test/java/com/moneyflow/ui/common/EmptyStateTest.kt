package com.moneyflow.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.moneyflow.ui.theme.MoneyFlowTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 빈 화면: 무엇이 비었는지, 무엇을 하면 되는지, 누를 버튼. */
@RunWith(RobolectricTestRunner::class)
class EmptyStateTest {
  @get:Rule val compose = createComposeRule()

  @Test fun showsTitleDescriptionAndAction() {
    var clicks = 0
    compose.setContent {
      MoneyFlowTheme {
        EmptyState(icon = Icons.Default.DeleteOutline, title = "2025년에 기록된 거래가 없어요.",
          description = "다른 해를 보려면 위의 화살표를 눌러 주세요.", actionLabel = "지난해 보기", onAction = { clicks++ })
      }
    }
    compose.onNodeWithText("2025년에 기록된 거래가 없어요.").assertExists()
    compose.onNodeWithText("다른 해를 보려면 위의 화살표를 눌러 주세요.").assertExists()
    compose.onNodeWithText("지난해 보기").assertHasClickAction().performClick()
    assertEquals(1, clicks)
  }

  @Test fun noButtonWithoutAction() {
    compose.setContent { MoneyFlowTheme { EmptyState(icon = Icons.Default.DeleteOutline, title = "휴지통이 비어 있어요.", actionLabel = "x") } }
    compose.onNodeWithText("휴지통이 비어 있어요.").assertExists()
    compose.onNodeWithText("x").assertDoesNotExist()
  }
}
