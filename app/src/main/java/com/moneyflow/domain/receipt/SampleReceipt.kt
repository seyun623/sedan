package com.moneyflow.domain.receipt

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

/** A made-up receipt drawn in the app, to try receipt reading without a real one (새 기능 확인하기). */
object SampleReceipt {
  val LINES = listOf(
    "머니플로우 시험마트 성수점",
    "사업자 123-45-67890",
    "2026-11-28 18:32",
    "--------------------------",
    "서울우유 1L        2,980",
    "신라면 5입          4,480",
    "대파                2,000",
    "--------------------------",
    "과세물품가액        8,600",
    "부가세                860",
    "합계               9,460",
    "신용카드           9,460",
    "승인번호 12345678"
  )
  const val TOTAL = 9_460L

  fun bitmap(): Bitmap {
    val width = 900
    val lineHeight = 64
    val bmp = Bitmap.createBitmap(width, 120 + LINES.size * lineHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.WHITE)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 40f; typeface = Typeface.MONOSPACE }
    LINES.forEachIndexed { i, line -> canvas.drawText(line, 60f, 100f + i * lineHeight, paint) }
    return bmp
  }

  fun jpeg(): ByteArray = java.io.ByteArrayOutputStream().use { out -> bitmap().compress(Bitmap.CompressFormat.JPEG, 90, out); out.toByteArray() }
}
