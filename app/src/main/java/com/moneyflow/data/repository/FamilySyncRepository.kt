package com.moneyflow.data.repository

import com.moneyflow.BuildConfig
import com.moneyflow.domain.AppClock
import com.moneyflow.domain.backup.NotABackupFileException
import com.moneyflow.data.repository.BackupFormatException
import com.moneyflow.domain.backup.WrongPasswordException
import com.moneyflow.security.SecretStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** What one sync run did. */
data class FamilySyncResult(
  val uploaded: Boolean,
  /** Names of family members whose newer file was loaded. */
  val loaded: List<String>,
  /** Problems with single files (the rest of the sync still ran). */
  val problems: List<String>
)

/**
 * 가족 자동 합산 through the Drive bot. Each phone keeps one family file in the shared folder
 * ("moneyflow-family-<name>.mfbackup", a backup encrypted with the common family password). The
 * phone creates it once with the system save screen; afterwards the bot overwrites it when the
 * data changes, and loads every other family file whose Drive modified time changed.
 */
@Singleton
class FamilySyncRepository @Inject constructor(
  private val drive: DriveRepository,
  private val backups: BackupRepository,
  private val family: FamilyRepository,
  private val settings: SettingsRepository,
  private val secrets: SecretStore,
  private val clock: AppClock
) {
  private val mutex = Mutex()

  /** Saves my name and the family password (same password on every family phone). */
  suspend fun setup(name: String, password: String) {
    require(name.isNotBlank()) { "이름을 입력해 주세요." }
    require(password.length >= MIN_PASSWORD) { "가족 비밀번호는 ${MIN_PASSWORD}자 이상으로 정해 주세요." }
    settings.setFamilySync(name.trim(), secrets.encrypt(password))
  }

  private suspend fun password(): CharArray {
    val enc = settings.current().familySyncPasswordEncrypted ?: throw IllegalStateException("가족 비밀번호를 먼저 정해 주세요.")
    return (secrets.decrypt(enc) ?: throw IllegalStateException("저장된 가족 비밀번호를 읽을 수 없어요. 다시 정해 주세요.")).toCharArray()
  }

  /** Contents for my family file (written once through the save screen, later by the bot). */
  suspend fun familyFileBytes(): ByteArray = familyBytes(password())

  /** 내 가족 파일: 가족 공유 화면에서 정한 범위만 담는다 (거르는 일은 올리는 이 휴대폰에서). */
  private suspend fun familyBytes(pw: CharArray): ByteArray {
    val scope = settings.current().familyShareScope
    // '생활비만' 파일은 전체 백업이 아니므로 마지막 백업 시각으로 세지 않는다.
    return backups.createBackup(pw, BuildConfig.VERSION_NAME, recordAsBackup = scope == com.moneyflow.data.repository.FamilyShareScope.ALL, familyScope = scope)
  }

  /**
   * 가족 비밀번호 바꾸기 (구성원 내보내기). 새 비밀번호로 내 파일을 다시 암호화해 올리고,
   * 내보낸 사람의 파일은 앞으로 열지 않는다. 내보낸 사람은 폴더의 파일 목록은 볼 수 있어도
   * 새 비밀번호 없이는 내용을 열 수 없다. 남은 가족에게는 새 비밀번호를 직접 알려야 한다.
   * @return 새 비밀번호 (화면에서 한 번 보여 주고 공유한다).
   */
  suspend fun rotatePassword(removedFileName: String?, newPassword: String = generatePassword(), removedDeviceId: String? = null): String {
    require(newPassword.length >= MIN_PASSWORD) { "가족 비밀번호는 ${MIN_PASSWORD}자 이상으로 정해 주세요." }
    val name = settings.current().familySyncName ?: throw IllegalStateException("가족 자동 합산을 먼저 설정해 주세요.")
    val entries = exclusionEntries(removedDeviceId, removedFileName, settings.familySources())
    if (entries.isNotEmpty()) settings.excludeFamilyEntries(entries)
    settings.setFamilySync(name, secrets.encrypt(newPassword))
    settings.markFamilyDataChanged()
    return newPassword
  }

  /** 나가기: 이 휴대폰에서 합산을 끈다 (내 기록은 그대로). 폴더의 내 파일은 지울 수 있으면 지운다. */
  suspend fun leave(deleteMyFile: Boolean): Boolean {
    val myName = settings.current().familySyncFileName
    var deleted = false
    if (deleteMyFile && myName != null) {
      deleted = runCatching {
        drive.folderFiles().filter { it.name == myName }.forEach { drive.delete(it.id) }
        true
      }.getOrDefault(false)
    }
    turnOff()
    return deleted
  }

  /** Records the file the user just saved into the Drive folder. */
  suspend fun fileCreated(displayName: String, generation: Long) = settings.setFamilySyncFile(displayName, clock.nowMillis(), generation)

  /** Current data version (read before making the file contents). */
  suspend fun dataGeneration(): Long = settings.familySyncGenerations().first

  suspend fun turnOff() = settings.clearFamilySync()

  /** Family files in the shared folder, newest first (to restore this phone from one of them). */
  suspend fun familyFiles(): List<com.moneyflow.drive.DriveFile> {
    drive.checkFolderAccess()
    return drive.folderFiles().filter { isFamilyFile(it.name) }.sortedByDescending { it.modifiedTime }
  }

  /** Downloads and opens a family file with the family password (it is a full backup of that phone). */
  suspend fun openFamilyFile(file: com.moneyflow.drive.DriveFile, password: String): BackupContent =
    drive.download(file.id).let { bytes -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { backups.readBackup(bytes, password.toCharArray()) } }

  /**
   * After this phone was restored from [file]: keep using that file as this phone's family file,
   * with the same name and password, so the family's combined view simply continues.
   */
  suspend fun adoptRestoredFile(file: com.moneyflow.drive.DriveFile, password: String) {
    settings.setFamilySync(memberName(file.name), secrets.encrypt(password))
    settings.setFamilySyncFile(file.name, clock.nowMillis(), settings.familySyncGenerations().first)
    // This phone takes the file over: the old phone's writes are no longer "mine".
    settings.setFamilySyncMyModified(null)
    // The restored copy came from this file, so it is not another member's file.
    settings.setFamilySyncSeen(settings.familySyncSeen() - file.id)
  }

  suspend fun markDirty() = settings.markFamilyDataChanged()

  /**
   * Uploads my file (when the data changed, a day passed, or [forceUpload]) and loads family
   * files that changed. Returns null when family sync isn't set up. Network errors are thrown
   * (try again later) without being recorded; other problems are stored for the screen.
   */
  suspend fun sync(forceUpload: Boolean = false): FamilySyncResult? = mutex.withLock {
    val s = settings.current()
    if (!s.familySyncEnabled) return null
    val now = clock.nowMillis()
    val problems = mutableListOf<String>()
    var uploadedGen: Long? = null
    val loaded = mutableListOf<String>()
    try {
      val pw = password()
      // An unshared folder lists as empty: check it first so the user isn't told to remake files.
      drive.checkFolderAccess()
      val files = drive.folderFiles()
      val myName = s.familySyncFileName!!
      val mineAll = files.filter { it.name == myName }
      if (mineAll.size > 1) problems += "드라이브 폴더에 '$myName' 파일이 ${mineAll.size}개 있어요. 오래된 것을 지워 주세요."
      val mine = mineAll.maxByOrNull { it.modifiedTime }
      val (generation, uploadedGeneration) = settings.familySyncGenerations()
      if (mine == null) {
        problems += "드라이브 폴더에서 내 가족 파일 '$myName'을(를) 찾지 못했어요. 지웠다면 '내 가족 파일 만들기'를 다시 해 주세요. (방금 만들었다면 1~2분 뒤 다시 시도)"
      } else {
        // Someone else wrote my file since my last upload: an old phone after moving to a new one,
        // or another family member with the same name. Don't overwrite each other back and forth.
        val lastMine = settings.familySyncMyModified()
        val takenOver = lastMine != null && mine.modifiedTime.isNotEmpty() && mine.modifiedTime != lastMine
        if (takenOver && !forceUpload) {
          problems += "드라이브의 '$myName' 파일을 다른 휴대폰이 바꿨어요. 휴대폰을 바꿨다면 예전 휴대폰에서 가족 자동 합산을 꺼 주세요. " +
            "같은 이름의 가족이 있다면 한 사람의 이름을 바꿔 주세요. 이 휴대폰의 기록으로 덮어쓰려면 '지금 합산'을 누르세요."
        } else if (forceUpload || generation != uploadedGeneration || now - s.familySyncLastUploadAt >= DAY_MS) {
          // The version is read before the snapshot: a change made meanwhile stays "to upload".
          val written = drive.overwrite(mine.id, familyBytes(pw))
          uploadedGen = generation
          settings.setFamilySyncMyModified(written)
          // Kept even if a download below fails (otherwise every run uploads again).
          settings.setFamilySyncResult(now, now, generation, null)
        }
      }

      val seen = settings.familySyncSeen().toMutableMap()
      val failed = settings.familySyncFailed().toMutableMap()
      val myIds = mineAll.map { it.id }.toSet()
      // Newest first, so a stale duplicate of someone's file can't replace newer records.
      val excluded = s.familySyncExcluded
      val others = files.filter { it.id !in myIds && isFamilyFile(it.name) && !isExcluded(it.name, excluded, it.id) }.sortedByDescending { it.modifiedTime }
      for (f in others) {
        if (seen[f.id] == f.modifiedTime) continue
        // A file that couldn't be opened is retried only when it changes (or on "지금 합산").
        if (!forceUpload && failed[f.id] == f.modifiedTime) continue
        try {
          val r = family.import(drive.download(f.id), pw, memberName(f.name), keepExistingName = true, allowOlder = false)
          if ("$EX_DEVICE${r.member.deviceId}" in excluded) {
            // 내보낸 사람이 새 파일을 만들었어도 (새 비밀번호를 알게 됐어도) 다시 합치지 않는다.
            family.delete(r.member)
            settings.excludeFamilyEntries(setOf("$EX_FILE${f.id}"))
            seen[f.id] = f.modifiedTime
            continue
          }
          if (!r.skippedAsOlder) loaded += r.member.name
          settings.recordFamilySource(r.member.deviceId, f.id, f.name)
          seen[f.id] = f.modifiedTime
          failed.remove(f.id)
        } catch (e: FamilyImportException) {
          // A copy of this phone's own file (e.g. made before reinstalling): skip it from now on.
          seen[f.id] = f.modifiedTime
        } catch (e: WrongPasswordException) {
          failed[f.id] = f.modifiedTime
          problems += "'${f.name}' 파일을 열 수 없어요. 그 사람과 가족 비밀번호가 같은지 확인해 주세요."
        } catch (e: NotABackupFileException) {
          seen[f.id] = f.modifiedTime
          problems += "'${f.name}'은(는) 머니플로우 파일이 아니에요."
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: IOException) {
          throw e
        } catch (e: com.moneyflow.drive.DriveException) {
          // Drive busy for a moment (429 / 5xx): try the whole run later, don't mark the file failed.
          if (e.transient) throw e
          failed[f.id] = f.modifiedTime
          problems += "'${f.name}': " + com.moneyflow.util.UserErrors.message(e, "읽지 못했어요.")
        } catch (e: Exception) {
          // One bad file (newer app version, deleted meanwhile …) must not stop the others.
          failed[f.id] = f.modifiedTime
          problems += "'${f.name}': " + (if (e is BackupFormatException) "더 새 버전의 앱에서 만든 파일이에요. 앱을 업데이트해 주세요." else com.moneyflow.util.UserErrors.message(e, "읽지 못했어요."))
        }
      }
      // Two members with the same name (a reinstalled phone sends a new file): both are counted.
      family.members.first().groupBy { it.name }.filter { it.value.size > 1 }.keys.forEach { name ->
        problems += "가족 '$name'이(가) 두 번 들어와 있어요 (휴대폰을 다시 설치한 경우). 가족 화면에서 오래된 '$name'을(를) 지워 주세요."
      }
      // Forget files that were removed from the folder (the listing worked, so this is real).
      settings.setFamilySyncSeen(seen.filterKeys { id -> files.any { it.id == id } })
      settings.setFamilySyncFailed(failed.filterKeys { id -> files.any { it.id == id } })
      settings.setFamilySyncResult(now, uploadedGen?.let { now }, uploadedGen, problems.joinToString("\n").ifEmpty { null })
      return FamilySyncResult(uploadedGen != null, loaded, problems)
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (e: IOException) {
      throw e
    } catch (e: Exception) {
      if (e is com.moneyflow.drive.DriveException && e.transient) throw e
      settings.setFamilySyncResult(now, uploadedGen?.let { now }, uploadedGen, com.moneyflow.util.UserErrors.message(e, "가족 합산에 실패했어요."))
      throw e
    }
  }

  companion object {
    const val PREFIX = "moneyflow-family-"
    const val MIN_PASSWORD = 8

    /** 헷갈리는 글자(0·O·1·l·I)를 뺀 12자 새 가족 비밀번호. */
    fun generatePassword(random: java.security.SecureRandom = java.security.SecureRandom()): String {
      val chars = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
      return (1..12).map { chars[random.nextInt(chars.length)] }.joinToString("").chunked(4).joinToString("-")
    }
    private const val DAY_MS = 24L * 3_600_000

    fun fileNameFor(name: String): String =
      PREFIX + name.trim().replace(Regex("[\\\\/:*?\"<>|]"), "").ifEmpty { "가족" } + "." + BackupRepository.FILE_EXTENSION

    /**
     * 내보낸 가족의 파일인가. 드라이브가 붙인 " (1)" 같은 꼬리나 이름 앞뒤 공백이 달라도 같은 사람으로 본다
     * (내보낼 때는 그 사람 이름으로 만든 파일 이름을 저장한다).
     */
    fun isExcluded(fileName: String, excluded: Set<String>, fileId: String? = null): Boolean =
      (fileId != null && "$EX_FILE$fileId" in excluded) ||
        fileName in excluded || fileNameFor(memberName(fileName)) in excluded

    const val EX_FILE = "file:"
    const val EX_DEVICE = "device:"

    /**
     * 내보낼 사람의 제외 키. 표시 이름은 바꿀 수 있으니, 그 기기에서 불러온 드라이브 파일 id와
     * 원래 파일 이름으로 정한다. 출처 기록이 없는 예전 구성원은 [displayFileName](이름으로 만든 파일)으로.
     */
    fun exclusionEntries(deviceId: String?, displayFileName: String?, sources: List<com.moneyflow.data.repository.FamilySource>): Set<String> {
      val mine = if (deviceId == null) emptyList() else sources.filter { it.deviceId == deviceId }
      val out = mutableSetOf<String>()
      if (deviceId != null) out += "$EX_DEVICE$deviceId"
      mine.forEach { out += "$EX_FILE${it.fileId}"; out += fileNameFor(memberName(it.fileName)) }
      if (displayFileName != null) out += displayFileName
      return out
    }

    fun isFamilyFile(name: String): Boolean = name.startsWith(PREFIX) && name.endsWith("." + BackupRepository.FILE_EXTENSION)

    /** "moneyflow-family-엄마.mfbackup" → "엄마" (Drive may add " (1)" for duplicates). */
    fun memberName(fileName: String): String =
      fileName.removePrefix(PREFIX).removeSuffix("." + BackupRepository.FILE_EXTENSION)
        .replace(Regex("\\s*\\(\\d+\\)$"), "").trim().ifEmpty { "가족" }
  }
}
