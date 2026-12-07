package com.moneyflow.devicetest

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.repository.SettingsRepository
import com.moneyflow.domain.AppClock
import com.moneyflow.drive.DriveTransport
import com.moneyflow.security.SecretStore
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyPairGenerator
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/* 기기 테스트용 도우미 (JVM 테스트의 com.moneyflow.testing 과 같은 역할). */

class DeviceClock(start: LocalDateTime) : AppClock {
  override val zone: ZoneId = ZoneId.of("Asia/Seoul")
  var instant: Instant = start.atZone(zone).toInstant()
  override fun now(): Instant = instant
  override fun elapsedRealtime(): Long = 1_000_000L
  override fun bootId(): String = "boot-1"
}

fun context(): Context = ApplicationProvider.getApplicationContext()

fun deviceDb(): AppDatabase =
  Room.inMemoryDatabaseBuilder(context(), AppDatabase::class.java).allowMainThreadQueries().build()

fun deviceSettings(): SettingsRepository {
  val file = java.io.File(context().cacheDir, "settings-${System.nanoTime()}.preferences_pb").apply { delete(); deleteOnExit() }
  val store = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
    scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.SupervisorJob()),
    produceFile = { file }
  )
  return SettingsRepository(store)
}

fun bankAccount(name: String, balance: Long = 1_000_000) =
  AccountEntity(name = name, bankName = "토스뱅크", accountType = AccountType.BANK, balance = balance)

/** Android Keystore 대신 앞에 붙이기만 하는 가짜 암호화. */
object PlainSecrets : SecretStore {
  override fun encrypt(plain: String) = "enc:$plain"
  override fun decrypt(stored: String) = stored.removePrefix("enc:")
}

/** 테스트용 서비스 계정 열쇠 (가짜 RSA 키). */
val fakeServiceAccountJson: String by lazy {
  val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
  val pem = "-----BEGIN PRIVATE KEY-----\n" + android.util.Base64.encodeToString(kp.private.encoded, android.util.Base64.DEFAULT) + "-----END PRIVATE KEY-----\n"
  JSONObject().put("type", "service_account").put("private_key", pem)
    .put("client_email", "moneyflow-bot@p.iam.gserviceaccount.com").put("token_uri", "https://oauth2.googleapis.com/token").toString()
}

/** 네트워크 없이 "머니플로우 가족" 공유 폴더를 흉내 내는 가짜 구글 드라이브. */
class FakeDriveFolder : DriveTransport {
  class F(val name: String, var bytes: ByteArray, var version: Int = 1)
  val files = linkedMapOf<String, F>()
  fun add(name: String, bytes: ByteArray): String = "id${files.size + 1}".also { files[it] = F(name, bytes) }

  override fun execute(method: String, url: String, headers: Map<String, String>, body: ByteArray?): Pair<Int, ByteArray> {
    fun json(s: String) = 200 to s.toByteArray()
    return when {
      url.startsWith("https://oauth2.googleapis.com/token") -> json("""{"access_token":"tok","expires_in":3600}""")
      url.contains("/drive/v3/files?") && url.contains("+in+parents") -> json(JSONObject().put("files", JSONArray(files.map { (id, f) ->
        JSONObject().put("id", id).put("name", f.name).put("mimeType", "application/octet-stream").put("modifiedTime", "v${f.version}")
      })).toString())
      url.contains("/drive/v3/files?") -> json("""{"files":[{"id":"folder1","name":"머니플로우 가족","mimeType":"application/vnd.google-apps.folder"}]}""")
      url.contains("/files/folder1?") -> json("""{"id":"folder1"}""")
      method == "GET" && url.contains("alt=media") -> 200 to files.getValue(url.substringAfter("/files/").substringBefore("?")).bytes
      method == "PATCH" -> {
        val f = files.getValue(url.substringAfter("/files/").substringBefore("?"))
        if (url.contains("trashed") || (body != null && String(body).contains("\"trashed\""))) { files.values.remove(f); return json("{}") }
        f.bytes = body!!; f.version++
        json("""{"modifiedTime":"v${f.version}"}""")
      }
      else -> 404 to "{}".toByteArray()
    }
  }
}

/**
 * CI 에뮬레이터는 부팅 후 약 1분이면 화면이 꺼진다. 화면이 꺼지면 테스트 Activity가 멈추고(onPause)
 * Compose 테스트는 그 화면을 잃어 "No compose hierarchies found"나 시간 초과로 실패한다.
 * 테스트마다 Activity가 뜨기 전에 화면을 켜고, 잠금을 풀고, 꺼지지 않게 해 둔다.
 */
object DeviceScreen {
  private fun shell(cmd: String) {
    runCatching {
      val pfd = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(cmd)
      android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
    }
  }

  fun keepAwake() {
    shell("input keyevent KEYCODE_WAKEUP")
    shell("wm dismiss-keyguard")
    shell("svc power stayon true")
    shell("settings put system screen_off_timeout 1800000")
    shell("am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS")
  }
}

/** 컴포즈 규칙보다 먼저(order = 0) 돌려 Activity가 뜨기 전에 화면을 깨운다. */
class DeviceAwakeRule : org.junit.rules.TestRule {
  override fun apply(base: org.junit.runners.model.Statement, description: org.junit.runner.Description) =
    object : org.junit.runners.model.Statement() {
      override fun evaluate() { DeviceScreen.keepAwake(); base.evaluate() }
    }
}

/**
 * [androidx.compose.ui.test.junit4.ComposeTestRule.waitUntil] 대신 쓴다. 화면이 잠깐 멈춰 컴포즈 화면을 못 찾으면
 * (IllegalStateException) 실패로 끝내지 않고 화면을 다시 깨운 뒤 계속 기다린다.
 */
fun androidx.compose.ui.test.junit4.ComposeTestRule.waitSafely(timeoutMs: Long = 20_000, condition: () -> Boolean) {
  var lastWake = 0L
  waitUntil(timeoutMs) {
    try { condition() } catch (e: IllegalStateException) {
      val now = System.currentTimeMillis()
      if (now - lastWake > 2_000) { lastWake = now; DeviceScreen.keepAwake() }
      false
    }
  }
}

fun androidx.compose.ui.test.junit4.ComposeTestRule.waitForNode(
  matcher: androidx.compose.ui.test.SemanticsMatcher, timeoutMs: Long = 20_000
) = waitSafely(timeoutMs) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

fun androidx.compose.ui.test.junit4.ComposeTestRule.waitForNoNode(
  matcher: androidx.compose.ui.test.SemanticsMatcher, timeoutMs: Long = 20_000
) = waitSafely(timeoutMs) { onAllNodes(matcher).fetchSemanticsNodes().isEmpty() }
