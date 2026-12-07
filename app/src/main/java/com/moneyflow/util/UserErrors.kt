package com.moneyflow.util

import java.io.EOFException
import java.io.FileNotFoundException
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.zip.ZipException
import javax.net.ssl.SSLException

/** Turns an exception into a sentence a family member can act on (never raw English system text). */
object UserErrors {
  const val NO_INTERNET = "인터넷에 연결되어 있지 않아요. 와이파이나 모바일 데이터를 켠 뒤 다시 눌러 주세요."
  const val SLOW = "인터넷이 느려서 끝내지 못했어요. 잠시 후 다시 눌러 주세요."
  const val FILE_MISSING = "파일을 열지 못했어요. 파일이 옮겨졌거나 지워졌는지 확인하고 다시 골라 주세요."
  const val FILE_BROKEN = "파일이 손상됐거나 끝까지 받지 못했어요. 파일을 다시 받아서 골라 주세요."
  const val NO_PERMISSION = "접근 권한이 없어요. 파일이나 폴더를 다시 골라 주세요."
  const val STORAGE_FULL = "휴대폰 저장 공간이 부족해요. 사진이나 앱을 정리한 뒤 다시 시도해 주세요."
  const val OUT_OF_MEMORY = "한 번에 처리하기엔 너무 커요. 다른 앱을 닫고 다시 시도해 주세요."

  /** True when [s] is the app's own Korean sentence rather than system text. */
  fun isKorean(s: String?): Boolean = s?.any { it in '가'..'힣' } == true

  /**
   * @param network false for work that only touches local files: a plain [IOException] there is a
   *   file problem, not a missing connection.
   */
  fun message(e: Throwable, fallback: String = "처리하지 못했어요.", network: Boolean = true): String = when {
    // The app's own messages are Korean and already say what to do.
    isKorean(e.message) -> e.message!!
    e is UnknownHostException || e is java.net.ConnectException -> NO_INTERNET
    e is SocketTimeoutException -> SLOW
    e is FileNotFoundException -> FILE_MISSING
    e is ZipException || e is EOFException -> FILE_BROKEN
    e is SSLException || e is SocketException -> NO_INTERNET
    e is SecurityException -> NO_PERMISSION
    e is android.database.sqlite.SQLiteFullException -> STORAGE_FULL
    e is IOException && e.message?.contains("ENOSPC") == true -> STORAGE_FULL
    e is OutOfMemoryError -> OUT_OF_MEMORY
    e is IOException && network -> NO_INTERNET
    else -> withReport(fallback)
  }

  /** [fallback] plus the "tell us" hint (adds a full stop when the caller left it out). */
  private fun withReport(fallback: String): String {
    val base = fallback.trimEnd().let { if (it.endsWith('.') || it.endsWith('?')) it else "$it." }
    return "$base 계속되면 설정 → 문제 보고로 알려 주세요."
  }

  /** Short form for inline status lines (no report hint): Korean app text as is, otherwise [fallback]. */
  fun short(e: Throwable, fallback: String): String = when {
    isKorean(e.message) -> e.message!!
    e is UnknownHostException || e is java.net.ConnectException || e is SSLException || e is SocketException -> "인터넷 연결 없음"
    e is SocketTimeoutException -> "응답이 느려요"
    e is FileNotFoundException -> "파일 없음"
    e is SecurityException -> "권한 없음"
    else -> fallback
  }
}
