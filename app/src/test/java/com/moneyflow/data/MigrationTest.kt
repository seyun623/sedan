package com.moneyflow.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.local.MIGRATION_2_3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
  @get:Rule
  val helper = MigrationTestHelper(
    InstrumentationRegistry.getInstrumentation(),
    AppDatabase::class.java,
    emptyList(),
    FrameworkSQLiteOpenHelperFactory()
  )

  @Test fun migrate2To3_keepsDataAndNormalizesBudgets() {
    helper.createDatabase(DB, 2).apply {
      execSQL("INSERT INTO accounts(id,name,bankName,accountType,accountNumber,balance,colorHex,isFavorite,isDebt) VALUES(1,'통장','토스뱅크','BANK','',1000,0,0,0)")
      execSQL("INSERT INTO transactions(id,type,amount,category,accountId,accountName,toAccountId,toAccountName,timestamp,memo,paymentMethod,isExcludedFromBudget) VALUES(1,'EXPENSE',500,'식비',1,'통장',NULL,NULL,1000,'스타벅스 (신한카드 SMS 자동등록)','체크카드',0)")
      execSQL("INSERT INTO transactions(id,type,amount,category,accountId,accountName,toAccountId,toAccountName,timestamp,memo,paymentMethod,isExcludedFromBudget) VALUES(2,'EXPENSE',700,'주거/통신',1,'통장',NULL,NULL,2000,'[정기] 월세','계좌이체',0)")
      // duplicate budget rows for the same month (old bug)
      execSQL("INSERT INTO budgets(id,monthKey,totalBudget,categoryBudgetsJson) VALUES(1,'2026-10',1000,'{\"식비\":100}')")
      execSQL("INSERT INTO budgets(id,monthKey,totalBudget,categoryBudgetsJson) VALUES(2,'2026-10',2000,'{\"식비\":300,\"쇼핑\":50}')")
      execSQL("INSERT INTO recurring_transactions(id,title,type,amount,category,dayOfMonth,accountId,accountName,memo,paymentMethod,isActive,lastExecutedMonth) VALUES(1,'월세','EXPENSE',700,'주거/통신',25,1,'통장','','계좌이체',1,'2026-10')")
      close()
    }
    val db = helper.runMigrationsAndValidate(DB, 3, true, MIGRATION_2_3)

    db.query("SELECT source FROM transactions ORDER BY id").use { c ->
      c.moveToNext(); assertEquals("SMS", c.getString(0))
      c.moveToNext(); assertEquals("RECURRING", c.getString(0))
    }
    db.query("SELECT totalBudget FROM budgets WHERE monthKey='2026-10'").use { c ->
      assertEquals(1, c.count); c.moveToNext(); assertEquals(2000, c.getLong(0))
    }
    db.query("SELECT category, limitAmount FROM category_budgets ORDER BY category").use { c ->
      assertEquals(2, c.count)
    }
    db.query("SELECT startMonth FROM recurring_transactions").use { c ->
      c.moveToNext(); assertEquals("2026-10", c.getString(0))
    }
  }

  @Test fun migrate3To4_addsCardTables() {
    helper.createDatabase(DB4, 3).apply {
      execSQL("INSERT INTO accounts(id,name,bankName,accountType,accountNumber,balance,colorHex,isFavorite,isDebt) VALUES(1,'카드','현대카드','CREDIT_CARD','',0,0,0,1)")
      close()
    }
    val db = helper.runMigrationsAndValidate(DB4, 4, true, com.moneyflow.data.local.MIGRATION_3_4)
    db.execSQL("INSERT INTO card_profiles(accountId,performanceTarget,cycleStartDay,excludedCategories,excludedKeywords) VALUES(1,300000,1,'','')")
    db.query("SELECT COUNT(*) FROM card_profiles").use { c -> c.moveToNext(); assertEquals(1, c.getInt(0)) }
  }

  @Test fun migrate2To4_fullPath() {
    helper.createDatabase(DB24, 2).close()
    helper.runMigrationsAndValidate(DB24, 4, true, MIGRATION_2_3, com.moneyflow.data.local.MIGRATION_3_4)
  }

  @Test fun migrate4To5_addsRules() {
    helper.createDatabase(DB5, 4).close()
    val db = helper.runMigrationsAndValidate(DB5, 5, true, com.moneyflow.data.local.MIGRATION_4_5)
    db.execSQL("INSERT INTO category_rules(keyword,action,category) VALUES('스타벅스','CATEGORY','카페/간식')")
    db.query("SELECT category FROM category_rules").use { c -> c.moveToNext(); assertEquals("카페/간식", c.getString(0)) }
  }

  @Test fun migrate5To6_addsFamilyTables() {
    helper.createDatabase(DB6, 5).close()
    val db = helper.runMigrationsAndValidate(DB6, 6, true, com.moneyflow.data.local.MIGRATION_5_6)
    db.execSQL("INSERT INTO family_members(name,deviceId,backupCreatedAt,importedAt) VALUES('엄마','x',1,2)")
    db.execSQL("INSERT INTO family_transactions(memberId,type,amount,category,timestamp,memo,isExcludedFromBudget) VALUES(1,'EXPENSE',100,'식비',1,'',0)")
    db.query("SELECT COUNT(*) FROM family_transactions").use { c -> c.moveToNext(); assertEquals(1, c.getInt(0)) }
  }

  @Test fun migrate6To7_addsFamilyGoals() {
    helper.createDatabase(DB7, 6).apply {
      execSQL("INSERT INTO family_members(name,deviceId,backupCreatedAt,importedAt) VALUES('엄마','x',1,2)")
      close()
    }
    val db = helper.runMigrationsAndValidate(DB7, 7, true, com.moneyflow.data.local.MIGRATION_6_7)
    db.execSQL("INSERT INTO family_goals(memberId,title,targetAmount,currentAmount,targetDate) VALUES(1,'가족 여행',100,10,0)")
    db.query("SELECT title FROM family_goals").use { c -> c.moveToNext(); assertEquals("가족 여행", c.getString(0)) }
  }

  @Test fun migrate7To8_addsCardPaymentDay() {
    helper.createDatabase(DB8, 7).apply {
      execSQL("INSERT INTO accounts(id,name,bankName,accountType,accountNumber,balance,colorHex,isFavorite,isDebt) VALUES(1,'카드','현대카드','CREDIT_CARD','',0,0,0,1)")
      close()
    }
    val db = helper.runMigrationsAndValidate(DB8, 8, true, com.moneyflow.data.local.MIGRATION_7_8)
    db.query("SELECT paymentDay FROM accounts").use { c -> c.moveToNext(); assertEquals(0, c.getInt(0)) }
  }

  @Test fun migrate8To9_addsDealFieldsAndTrash() {
    helper.createDatabase(DB9, 8).apply {
      execSQL("INSERT INTO accounts(id,name,bankName,accountType,accountNumber,balance,colorHex,isFavorite,isDebt,paymentDay) VALUES(1,'통장','은행','BANK','',0,0,0,0,0)")
      execSQL("INSERT INTO transactions(id,type,amount,category,accountId,accountName,timestamp,memo,paymentMethod,isExcludedFromBudget,source) VALUES(1,'EXPENSE',1000,'식비',1,'통장',0,'점심','체크카드',0,'MANUAL')")
      close()
    }
    val db = helper.runMigrationsAndValidate(DB9, 9, true, com.moneyflow.data.local.MIGRATION_8_9)
    db.query("SELECT owner, dealKind, splitPeople, deletedAt FROM transactions").use { c ->
      c.moveToNext()
      assertEquals("SHARED", c.getString(0)); assertEquals("NORMAL", c.getString(1))
      assertTrue(c.isNull(2)); assertTrue(c.isNull(3))
    }
  }

  @Test fun migrate9To10_addsFamilyDealFields() {
    helper.createDatabase(DB10, 9).apply {
      execSQL("INSERT INTO family_members(id,name,deviceId,backupCreatedAt,importedAt) VALUES(1,'지수','dev-1',0,0)")
      execSQL("INSERT INTO family_transactions(id,memberId,type,amount,category,timestamp,memo,isExcludedFromBudget) VALUES(1,1,'EXPENSE',3000,'식비',0,'점심',0)")
      close()
    }
    val db = helper.runMigrationsAndValidate(DB10, 10, true, com.moneyflow.data.local.MIGRATION_9_10)
    db.query("SELECT dealKind, splitPeople FROM family_transactions").use { c ->
      c.moveToNext(); assertEquals("NORMAL", c.getString(0)); assertTrue(c.isNull(1))
    }
    db.query("SELECT receivedDebts FROM family_members").use { c -> c.moveToNext(); assertTrue(c.isNull(0)) }
  }

  @Test fun migrate10To11_addsPurgedKeys() {
    helper.createDatabase(DB11, 10).close()
    val db = helper.runMigrationsAndValidate(DB11, 11, true, com.moneyflow.data.local.MIGRATION_10_11)
    db.execSQL("INSERT INTO purged_keys(dedupKey,purgedAt) VALUES('k',1)")
    db.query("SELECT COUNT(*) FROM purged_keys").use { c -> c.moveToNext(); assertEquals(1, c.getInt(0)) }
  }

  @Test fun migrate11To12_addsIndicesKeepsRows() {
    helper.createDatabase(DB12, 11).apply {
      execSQL("INSERT INTO accounts(id,name,bankName,accountType,accountNumber,balance,colorHex,isFavorite,isDebt,paymentDay) VALUES(1,'통장','','BANK','',0,0,0,0,0)")
      execSQL("INSERT INTO transactions(id,type,amount,category,accountId,accountName,timestamp,memo,paymentMethod,isExcludedFromBudget,source,owner,dealKind) VALUES(1,'EXPENSE',1000,'식비',1,'통장',1,'','현금',0,'MANUAL','SHARED','NORMAL')")
      close()
    }
    val db = helper.runMigrationsAndValidate(DB12, 12, true, com.moneyflow.data.local.MIGRATION_11_12)
    db.query("SELECT name FROM sqlite_master WHERE type='index' AND tbl_name='transactions'").use { c ->
      val names = buildList { while (c.moveToNext()) add(c.getString(0)) }
      assertTrue(names.toString(), "index_transactions_accountId_timestamp" in names)
      assertTrue(names.toString(), "index_transactions_accountId" !in names)
    }
    db.query("SELECT COUNT(*) FROM transactions").use { c -> c.moveToNext(); assertEquals(1, c.getInt(0)) }
  }

  /** A1/A2: additive — old rows keep everything, dupOfId/sourceId start empty. */
  @Test fun migrate12To13_addsDuplicateMarkAndFamilySourceId() {
    helper.createDatabase(DB13, 12).apply {
      execSQL("INSERT INTO accounts(id,name,bankName,accountType,accountNumber,balance,colorHex,isFavorite,isDebt,paymentDay) VALUES(1,'통장','','BANK','',0,0,0,0,0)")
      execSQL("INSERT INTO transactions(id,type,amount,category,accountId,accountName,timestamp,memo,paymentMethod,isExcludedFromBudget,source,owner,dealKind) VALUES(1,'EXPENSE',1000,'식비',1,'통장',1,'스타벅스','현금',0,'SMS','SHARED','NORMAL')")
      close()
    }
    val db = helper.runMigrationsAndValidate(DB13, 13, true, com.moneyflow.data.local.MIGRATION_12_13)
    db.query("SELECT memo, amount, dupOfId FROM transactions WHERE id = 1").use { c ->
      assertTrue(c.moveToNext())
      assertEquals("스타벅스", c.getString(0))
      assertEquals(1000, c.getInt(1))
      assertTrue(c.isNull(2))
    }
    db.query("SELECT name FROM sqlite_master WHERE type='index' AND tbl_name='transactions'").use { c ->
      val names = buildList { while (c.moveToNext()) add(c.getString(0)) }
      assertTrue(names.toString(), "index_transactions_dupOfId" in names)
    }
    db.query("SELECT sourceId FROM family_transactions").use { c -> assertEquals(0, c.count) }
  }

  private companion object {
    const val DB13 = "migration-test-13"
    const val DB12 = "migration-test-12"
    const val DB = "migration-test"
    const val DB4 = "migration-test-4"
    const val DB24 = "migration-test-24"
    const val DB5 = "migration-test-5"
    const val DB6 = "migration-test-6"
    const val DB7 = "migration-test-7"
    const val DB8 = "migration-test-8"
    const val DB9 = "migration-test-9"
    const val DB10 = "migration-test-10"
    const val DB11 = "migration-test-11"
  }
}
