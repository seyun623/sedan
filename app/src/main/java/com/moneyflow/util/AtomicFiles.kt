package com.moneyflow.util

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

/**
 * Replaces an app-owned file only once the new content is fully on disk: writes to a temp file in
 * the same folder, syncs it, then renames it over the target. If writing fails (phone storage
 * full, an exception, cancellation) the previous file is left exactly as it was.
 */
object AtomicFiles {
  fun write(target: File, block: (OutputStream) -> Unit) {
    val dir = target.absoluteFile.parentFile ?: throw IOException("폴더를 찾지 못했어요.")
    dir.mkdirs()
    val tmp = File(dir, ".${target.name}.tmp")
    try {
      FileOutputStream(tmp).use { out ->
        block(out)
        out.flush()
        out.fd.sync()
      }
      if (!tmp.renameTo(target)) {
        // Some file systems refuse to rename over an existing file.
        if (!target.delete() || !tmp.renameTo(target)) throw IOException("파일을 바꾸지 못했어요.")
      }
    } catch (t: Throwable) {
      tmp.delete()
      throw t
    }
  }

  fun writeBytes(target: File, bytes: ByteArray) = write(target) { it.write(bytes) }

  fun writeText(target: File, text: String) = writeBytes(target, text.toByteArray(Charsets.UTF_8))
}
