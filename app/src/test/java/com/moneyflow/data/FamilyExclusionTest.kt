package com.moneyflow.data

import com.moneyflow.data.repository.FamilySource
import com.moneyflow.data.repository.FamilySyncRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyExclusionTest {
  private val sources = listOf(
    FamilySource("dev-mom", "fileA", "moneyflow-family-엄마.mfbackup"),
    FamilySource("dev-mom", "fileB", "moneyflow-family-엄마 (1).mfbackup"),
    FamilySource("dev-kid", "fileC", "moneyflow-family-민준.mfbackup")
  )

  @Test fun renamedMemberIsExcludedByDeviceNotDisplayName() {
    // 화면에서 '엄마'를 '어머니'로 바꿔 두고 내보냈다.
    val entries = FamilySyncRepository.exclusionEntries("dev-mom", FamilySyncRepository.fileNameFor("어머니"), sources)
    assertTrue(FamilySyncRepository.isExcluded("moneyflow-family-엄마.mfbackup", entries, "fileA"))
    assertTrue(FamilySyncRepository.isExcluded("moneyflow-family-엄마 (1).mfbackup", entries, "fileB"))
    // 같은 사람이 같은 이름으로 새 파일을 만들어도 원래 파일 이름으로 막힌다.
    assertTrue(FamilySyncRepository.isExcluded("moneyflow-family-엄마 (2).mfbackup", entries, "fileZ"))
    assertTrue("device:dev-mom" in entries)
    assertFalse(FamilySyncRepository.isExcluded("moneyflow-family-민준.mfbackup", entries, "fileC"))
  }

  @Test fun legacyPlainNameEntriesStillWork() {
    val legacy = setOf("moneyflow-family-민준.mfbackup")
    assertTrue(FamilySyncRepository.isExcluded("moneyflow-family-민준 (1).mfbackup", legacy, "fileX"))
    assertFalse(FamilySyncRepository.isExcluded("moneyflow-family-엄마.mfbackup", legacy, "fileA"))
  }

  @Test fun memberWithoutRecordedSourceFallsBackToDisplayName() {
    val entries = FamilySyncRepository.exclusionEntries("dev-new", FamilySyncRepository.fileNameFor("지수"), sources)
    assertTrue(FamilySyncRepository.isExcluded("moneyflow-family-지수.mfbackup", entries, "fileQ"))
  }

  @Test fun sourceEncodingRoundTrip() {
    val s = FamilySource("dev", "id1", "moneyflow-family-a.mfbackup")
    assertEquals(s, FamilySource.decode(s.encode()))
    assertNull(FamilySource.decode("broken"))
  }
}
