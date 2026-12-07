package com.moneyflow.perf

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.DealKind
import com.moneyflow.data.model.MoneyOwner
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.BackupRepository
import com.moneyflow.data.repository.FamilyShareScope
import com.moneyflow.domain.backup.BackupCrypto
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDateTime
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.random.Random

/**
 * 백업 만들기·가족 파일·복원만 여러 번 재서 중앙값을 낸다 (화면 측정과 따로, 소음을 줄이려고).
 * 재려면: `MF_PERF=1 ./gradlew :app:testFullDebugUnitTest --tests '*BackupBenchmarkTest*'`
 * 결과: app/build/perf/backup-<건수>.txt
 */
@RunWith(RobolectricTestRunner::class)
class BackupBenchmarkTest {
  private val clock = FakeClock(LocalDateTime.of(2026, 11, 21, 12, 0))
  private lateinit var db: AppDatabase

  @After fun tearDown() { if (::db.isInitialized) db.close() }

  @Test fun backup20k() = run(20_000)
  @Test fun backup50k() = run(50_000)

  private fun run(count: Int) {
    Assume.assumeTrue("MF_PERF=1 일 때만 잰다", System.getenv("MF_PERF") != null)
    val rounds = System.getenv("MF_PERF_ROUNDS")?.toIntOrNull() ?: 5
    db = inMemoryDb()
    seed(count)
    val backup = BackupRepository(db, testSettingsRepository(), clock)
    val pw = { "pw-1234".toCharArray() }
    // Warm-up (JIT, class loading).
    var file = runBlocking { backup.createBackup(pw(), "perf") }
    runBlocking { backup.restore(backup.readBackup(file, pw())) }

    val samples = linkedMapOf<String, MutableList<Long>>()
    fun time(label: String, block: () -> Unit) {
      val t0 = System.nanoTime(); block()
      samples.getOrPut(label) { mutableListOf() } += (System.nanoTime() - t0) / 1_000_000
    }
    // Bytes allocated by all live threads (the backup now uses several): a rough measure of memory churn.
    val mx = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
    fun allocated() = mx.getThreadAllocatedBytes(mx.allThreadIds).filter { it > 0 }.sum()
    val allocs = mutableListOf<Long>()
    val readAllocs = mutableListOf<Long>()
    repeat(rounds) {
      time("PBKDF2 키 만들기 (1회)") {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(pw(), ByteArray(16), 210_000, 256))
      }
      val a0 = allocated()
      time("백업 만들기 (전체)") { file = runBlocking { backup.createBackup(pw(), "perf") } }
      allocs += allocated() - a0
      time("가족 파일 만들기 (생활비만)") {
        runBlocking { backup.createBackup(pw(), "perf", recordAsBackup = false, familyScope = FamilyShareScope.SHARED_ONLY) }
      }
      var content: com.moneyflow.data.repository.BackupContent? = null
      val r0 = allocated()
      time("백업 읽기 (풀기 + 해석)") { content = backup.readBackup(file, pw()) }
      readAllocs += allocated() - r0
      time("백업 바꿔 넣기 (DB)") { runBlocking { backup.restore(content!!) } }
      time("복호화만 (BackupCrypto.decrypt)") { BackupCrypto.decrypt(file, pw()) }
    }
    val report = buildString {
      appendLine("MoneyFlow backup perf — 내 내역 $count 건, ${rounds}회 중앙값 (min~max), 파일 ${file.size / 1024} KB")
      samples.forEach { (k, v) ->
        val s = v.sorted()
        appendLine("%-34s %6d ms  (%d~%d)".format(k, s[s.size / 2], s.first(), s.last()))
      }
      appendLine("백업 만들기 1회에 할당한 메모리 (중앙값) ${allocs.sorted()[allocs.size / 2] / 1024 / 1024} MB")
      appendLine("백업 읽기 1회에 할당한 메모리 (중앙값) ${readAllocs.sorted()[readAllocs.size / 2] / 1024 / 1024} MB")
    }
    println(report)
    File("build/perf").apply { mkdirs() }.resolve("backup-$count.txt").writeText(report)
  }

  private fun seed(count: Int) = runBlocking {
    val accounts = listOf(
      AccountEntity(id = 1, name = "생활비 통장", bankName = "토스뱅크", accountType = AccountType.BANK, balance = 5_000_000),
      AccountEntity(id = 2, name = "신한카드", bankName = "신한카드", accountType = AccountType.CREDIT_CARD, balance = 0, isDebt = true),
      AccountEntity(id = 3, name = "우리카드", bankName = "우리카드", accountType = AccountType.CREDIT_CARD, balance = 0, isDebt = true)
    )
    db.backupDao().insertAccounts(accounts)
    val rnd = Random(42)
    val start = clock.millis(LocalDateTime.of(2021, 11, 21, 0, 0))
    val end = clock.nowMillis()
    val shops = listOf("스타벅스", "이마트", "GS25", "쿠팡", "배달의민족", "한우마을", "지하철", "주유소", "다이소", "CU")
    val cats = listOf("카페/간식", "생활/마트", "편의점", "쇼핑", "식비", "식비", "교통", "자동차", "생활/마트", "편의점")
    val txs = (1..count).map { i ->
      val k = rnd.nextInt(shops.size)
      val income = i % 40 == 0
      TransactionEntity(
        type = if (income) TransactionType.INCOME else TransactionType.EXPENSE,
        amount = if (income) 3_450_000 else 1_000L + rnd.nextInt(80_000),
        category = if (income) "급여" else cats[k],
        accountId = if (income) 1 else 1L + rnd.nextInt(3),
        accountName = accounts[if (income) 0 else rnd.nextInt(3)].name,
        timestamp = start + (end - start) * i / count,
        memo = if (income) "월급" else shops[k] + if (i % 17 == 0) " #여행" else "",
        source = if (i % 3 == 0) TransactionSource.NOTIFICATION else TransactionSource.MANUAL,
        dedupKey = if (i % 3 == 0) "n:$i" else null,
        owner = if (i % 11 == 0) MoneyOwner.PERSONAL else MoneyOwner.SHARED,
        dealKind = when { i % 97 == 0 -> DealKind.DUTCH; i % 101 == 0 -> DealKind.EVENT; else -> DealKind.NORMAL },
        splitPeople = if (i % 97 == 0) "지수,민준" else null,
        deletedAt = if (i % 500 == 0) end - 86_400_000L else null
      )
    }
    txs.chunked(5_000).forEach { db.backupDao().insertTransactions(it) }
  }
}
