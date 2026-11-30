package com.moneyflow.domain.cardimport
import java.time.LocalDate
fun main() {
  val reader = TableStatementReader(LocalDate.of(2026, 11, 30))
  var failed = 0
  fun test(name: String, block: () -> Unit) {
    try { block(); println("PASS: $name") }
    catch (e: AssertionError) { failed++; println("FAIL: $name: ${e.message}") }
  }
  test("bank deposit/withdrawal direction with single amount and status") {
    val result = reader.read(listOf(
      listOf("거래일자", "거래내용", "거래금액", "거래구분"),
      listOf("2026-11-21", "급여", "3,000,000", "입금"),
      listOf("2026-11-21", "월세", "500,000", "출금")
    ), "probe")
    if (result.items.size != 2) throw AssertionError("expected 2 rows, actual ${result.items.size}")
    val salary = result.items.first { it.merchant == "급여" }
    if (!salary.isIncome) throw AssertionError("expected salary isIncome=true, actual ${salary.isIncome}")
  }
  test("TSV with large comma-separated monetary values") {
    val tsv = "거래일자\t거래내용\t거래금액\n" +
      (1..3).joinToString("\n") { "2026-11-21\t가맹점$it\t1,234,567,890" }
    val table = TableFileReader.read(tsv.toByteArray(), "example.tsv")
    val result = reader.read(table, "probe")
    if (result.items.size != 3) throw AssertionError("expected 3 rows, actual ${result.items.size}; header cells=${table.first().size}")
  }
  test("control: separate deposit and withdrawal amount columns") {
    val result = reader.read(listOf(
      listOf("거래일자", "거래내용", "출금액", "입금액"),
      listOf("2026-11-21", "급여", "", "3,000,000"),
      listOf("2026-11-21", "월세", "500,000", "")
    ), "probe")
    if (result.items.size != 2 || !result.items[0].isIncome || result.items[1].isIncome)
      throw AssertionError("separate direction columns should preserve income/expense")
  }
  println("Result: ${3-failed} passed, $failed failed; 3 probes executed")
  if (failed != 0) throw AssertionError("$failed regression probes failed")
}
