package com.moneyflow.util

import android.database.sqlite.SQLiteFullException
import com.moneyflow.ai.AiBusyException
import com.moneyflow.ai.AiNotConfiguredException
import com.moneyflow.data.repository.BackupFormatException
import com.moneyflow.domain.backup.NotABackupFileException
import com.moneyflow.domain.backup.WrongPasswordException
import com.moneyflow.drive.DriveException
import java.io.EOFException
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.zip.ZipException
import javax.net.ssl.SSLHandshakeException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 오류를 가족이 읽고 바로 행동할 수 있는 한국어 한 문장으로 바꾸는지. */
@RunWith(RobolectricTestRunner::class)
class UserErrorsTest {
  private fun noEnglish(s: String) = assertFalse("영문 시스템 문구가 보이면 안 돼요: $s", Regex("[A-Za-z]{4,}").containsMatchIn(s))

  @Test fun network() {
    assertEquals(UserErrors.NO_INTERNET, UserErrors.message(UnknownHostException("www.googleapis.com")))
    assertEquals(UserErrors.NO_INTERNET, UserErrors.message(ConnectException("failed to connect")))
    assertEquals(UserErrors.NO_INTERNET, UserErrors.message(SSLHandshakeException("Handshake failed")))
    assertEquals(UserErrors.NO_INTERNET, UserErrors.message(SocketException("Connection reset")))
    assertEquals(UserErrors.SLOW, UserErrors.message(SocketTimeoutException("timeout")))
    assertEquals(UserErrors.NO_INTERNET, UserErrors.message(IOException("unexpected end of stream")))
  }

  @Test fun localFilesAreNotBlamedOnTheInternet() {
    val m = UserErrors.message(IOException("write failed: EIO"), "CSV 파일을 만들지 못했어요.", network = false)
    assertTrue(m.startsWith("CSV 파일을 만들지 못했어요."))
    assertTrue(m.contains("문제 보고"))
    assertEquals(UserErrors.FILE_MISSING, UserErrors.message(FileNotFoundException("/x: open failed: ENOENT")))
    assertEquals(UserErrors.FILE_BROKEN, UserErrors.message(ZipException("invalid stored block lengths")))
    assertEquals(UserErrors.FILE_BROKEN, UserErrors.message(EOFException()))
    assertEquals(UserErrors.STORAGE_FULL, UserErrors.message(IOException("write failed: ENOSPC (No space left on device)"), network = false))
    assertEquals(UserErrors.STORAGE_FULL, UserErrors.message(SQLiteFullException("database or disk is full")))
    assertEquals(UserErrors.NO_PERMISSION, UserErrors.message(SecurityException("Permission Denial: opening provider")))
    assertEquals(UserErrors.OUT_OF_MEMORY, UserErrors.message(OutOfMemoryError("Failed to allocate")))
  }

  @Test fun appMessagesPassThrough() {
    listOf(
      WrongPasswordException(), NotABackupFileException(), AiNotConfiguredException(),
      AiBusyException("AI 한도를 넘었어요."), BackupFormatException("더 새 버전의 앱에서 만든 파일이에요."),
      DriveException("봇이 폴더를 볼 수 없어요.", 403), IllegalStateException("백업 폴더에 접근할 수 없어요.")
    ).forEach { assertEquals(it.message, UserErrors.message(it)) }
  }

  @Test fun unknownSystemTextBecomesFallbackWithReportHint() {
    val m = UserErrors.message(IllegalArgumentException("Key must not be null"), "저장하지 못했어요.")
    assertEquals("저장하지 못했어요. 계속되면 설정 → 문제 보고로 알려 주세요.", m)
    assertEquals("실패했어요. 계속되면 설정 → 문제 보고로 알려 주세요.", UserErrors.message(NullPointerException(), "실패했어요"))
    noEnglish(UserErrors.message(RuntimeException("java.lang.RuntimeException: boom")))
  }

  @Test fun shortForm() {
    assertEquals("인터넷 연결 없음", UserErrors.short(UnknownHostException("x"), "AI 오류"))
    assertEquals("응답이 느려요", UserErrors.short(SocketTimeoutException(), "AI 오류"))
    assertEquals("AI 오류", UserErrors.short(IllegalStateException("HTTP 500 Internal"), "AI 오류"))
    assertEquals("키가 맞지 않아요.", UserErrors.short(IOException("키가 맞지 않아요."), "AI 오류"))
  }

  @Test fun everyMappedMessageIsKoreanAndSaysWhatToDo() {
    listOf(UserErrors.NO_INTERNET, UserErrors.SLOW, UserErrors.FILE_MISSING, UserErrors.FILE_BROKEN,
      UserErrors.NO_PERMISSION, UserErrors.STORAGE_FULL, UserErrors.OUT_OF_MEMORY).forEach {
      noEnglish(it)
      assertTrue("다음 행동을 알려 줘야 해요: $it", it.contains("주세요"))
    }
  }
}
