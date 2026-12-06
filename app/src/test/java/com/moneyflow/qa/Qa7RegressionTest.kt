package com.moneyflow.qa

import com.moneyflow.drive.DriveClient
import com.moneyflow.drive.DriveException
import com.moneyflow.drive.DriveTransport
import com.moneyflow.drive.ServiceAccountKey
import com.moneyflow.util.SensitiveClip
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.security.KeyPairGenerator

/** QA 7회차: 가족 공유·드라이브·보안. */
@RunWith(RobolectricTestRunner::class)
class Qa7RegressionTest {
  private val key: ServiceAccountKey = run {
    val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    val pem = "-----BEGIN PRIVATE KEY-----\n" +
      android.util.Base64.encodeToString(pair.private.encoded, android.util.Base64.DEFAULT) + "-----END PRIVATE KEY-----\n"
    ServiceAccountKey.parse(
      JSONObject().put("type", "service_account").put("project_id", "p").put("private_key", pem)
        .put("client_email", "bot@p.iam.gserviceaccount.com").put("token_uri", "https://oauth2.googleapis.com/token").toString()
    )
  }

  private val rateLimit = """{"error":{"code":403,"message":"User Rate Limit Exceeded","errors":[{"reason":"userRateLimitExceeded"}]}}"""

  /** Token always works; Drive answers each call from [answers] in order (then 200). */
  private class Scripted(vararg answers: Pair<Int, String>) : DriveTransport {
    val queue = ArrayDeque(answers.toList())
    var driveCalls = 0
    override fun execute(method: String, url: String, headers: Map<String, String>, body: ByteArray?): Pair<Int, ByteArray> {
      if (url.startsWith("https://oauth2.googleapis.com/token")) return 200 to """{"access_token":"t","expires_in":3600}""".toByteArray()
      driveCalls++
      val (code, text) = queue.removeFirstOrNull() ?: (200 to "file")
      return code to text.toByteArray()
    }
  }

  private fun client(t: DriveTransport) = DriveClient(key, t, nowSeconds = { 1_800_000_000L }, elapsedSeconds = { 0L }, retryDelayMs = 0)

  /** Drive's "too many requests" comes as 403: it was treated as a permission error, not retried. */
  @Test fun rateLimited403IsRetriedOnce() {
    val t = Scripted(403 to rateLimit)
    assertEquals("file", String(client(t).download("f1")))
    assertEquals(2, t.driveCalls)
  }

  /** Still limited after the retry: a transient error, so sync tries later instead of marking the member's file failed. */
  @Test fun rateLimitThatPersistsIsTransientAndSaysBusy() {
    val t = Scripted(403 to rateLimit, 403 to rateLimit)
    try {
      client(t).download("f1"); fail()
    } catch (e: DriveException) {
      assertTrue(e.transient)
      assertTrue(e.message!!, e.message!!.contains("바빠요"))
    }
    assertEquals(2, t.driveCalls)
  }

  /** A rate limit on the folder check must not tell the user the folder isn't shared. */
  @Test fun rateLimitedFolderCheckIsNotReportedAsUnshared() {
    val t = Scripted(403 to rateLimit, 403 to rateLimit)
    try {
      client(t).checkFolder("folder1"); fail()
    } catch (e: DriveException) {
      assertTrue(e.transient)
      assertFalse(e.message!!, e.message!!.contains("접근할 수 없어요"))
    }
  }

  /** A real permission 403 is unchanged: not retried, not transient. */
  @Test fun permission403IsNotRetried() {
    val t = Scripted(403 to """{"error":{"message":"The user does not have sufficient permissions for this file.","errors":[{"reason":"insufficientFilePermissions"}]}}""")
    try {
      client(t).download("f1"); fail()
    } catch (e: DriveException) {
      assertFalse(e.transient)
      assertTrue(e.message!!.contains("편집"))
    }
    assertEquals(1, t.driveCalls)
  }

  /** The family password copy was a plain clip (kept in keyboard clipboard history); the recovery code already wasn't. */
  @Test fun secretsAreCopiedAsSensitive() {
    assertTrue(SensitiveClip.isMarked(SensitiveClip.clip("가족 비밀번호", "abcd-efgh-jkmn")))
    assertFalse(SensitiveClip.isMarked(android.content.ClipData.newPlainText("x", "y")))
  }
}
