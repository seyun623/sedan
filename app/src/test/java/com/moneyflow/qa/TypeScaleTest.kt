package com.moneyflow.qa

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The app's text sizes follow the 14 / 16 / 18 scale (UI backlog F1·F4): no hand-set size under
 * 14sp and none of the in-between 15 / 17. Bigger display numbers (20sp and up) are free.
 * Sizes coming from MaterialTheme.typography are not checked here.
 */
class TypeScaleTest {
  private val fontSize = Regex("""fontSize\s*=\s*(\d+(?:\.\d+)?)\.sp""")

  @Test
  fun handSetFontSizesStayOnTheScale() {
    val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
    val bad = root.walkTopDown().filter { it.extension == "kt" }.flatMap { f ->
      f.readLines().mapIndexedNotNull { i, line ->
        val code = line.substringBefore("//")
        fontSize.findAll(code).map { it.groupValues[1].toDouble() }
          .firstOrNull { it < 14 || it == 15.0 || it == 17.0 }
          ?.let { "${f.relativeTo(root)}:${i + 1} → ${it}sp" }
      }
    }.toList()
    assertTrue("14/16/18 밖의 글자 크기:\n" + bad.joinToString("\n"), bad.isEmpty())
  }
}
