package com.moneyflow.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class HouseholdModeTest {
  @Test fun defaultsToSoloWithoutFamily() {
    assertEquals(HouseholdMode.SOLO, AppSettings().effectiveHouseholdMode)
  }

  @Test fun defaultsToFamilyWhenRecordsWereImported() {
    assertEquals(HouseholdMode.FAMILY, AppSettings().householdModeWith(hasFamilyMembers = true))
  }

  @Test fun chosenModeWins() {
    assertEquals(HouseholdMode.COUPLE, AppSettings(householdMode = HouseholdMode.COUPLE).householdModeWith(hasFamilyMembers = false))
    assertEquals(HouseholdMode.SOLO, AppSettings(householdMode = HouseholdMode.SOLO).householdModeWith(hasFamilyMembers = true))
  }
}
