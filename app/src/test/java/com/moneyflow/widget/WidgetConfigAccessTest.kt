package com.moneyflow.widget

import android.appwidget.AppWidgetManager
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetConfigAccessTest {
  private val own = "io.github.seyun623.moneyflow"

  @Test fun ownWidgetIdIsAccepted() =
    assertEquals(ConfigAccess.WIDGET, configAccess(7, own, own, "com.moneyflow.widget.WidgetConfigActivity"))

  @Test fun widgetIdOfAnotherAppIsRejected() =
    assertEquals(ConfigAccess.REJECT, configAccess(7, "com.evil.app", own, "com.moneyflow.widget.WidgetConfigActivity"))

  @Test fun unknownWidgetIdIsRejected() =
    assertEquals(ConfigAccess.REJECT, configAccess(7, null, own, "com.moneyflow.widget.WidgetConfigActivity"))

  @Test fun noWidgetIdOnlyThroughInternalAlias() {
    val none = AppWidgetManager.INVALID_APPWIDGET_ID
    assertEquals(ConfigAccess.DEFAULTS, configAccess(none, null, own, WidgetConfigActivity.INTERNAL_ALIAS))
    assertEquals(ConfigAccess.REJECT, configAccess(none, null, own, "com.moneyflow.widget.WidgetConfigActivity"))
    assertEquals(ConfigAccess.REJECT, configAccess(none, null, own, null))
  }
}
