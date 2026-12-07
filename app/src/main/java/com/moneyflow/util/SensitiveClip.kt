package com.moneyflow.util

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle

/**
 * Clipboard copy of a secret (가족 비밀번호, 복구 코드). Marked sensitive, so keyboards don't keep
 * it in their clipboard history and Android 13+ hides it in the "copied" preview.
 */
object SensitiveClip {
  private const val LEGACY_EXTRA = "android.content.extra.IS_SENSITIVE"

  fun clip(label: String, secret: String): ClipData = ClipData.newPlainText(label, secret).apply {
    description.extras = PersistableBundle().apply {
      putBoolean(if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else LEGACY_EXTRA, true)
    }
  }

  fun copy(context: Context, label: String, secret: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip(label, secret))
  }

  fun isMarked(clip: ClipData): Boolean = clip.description.extras?.let {
    it.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) || it.getBoolean(LEGACY_EXTRA, false)
  } ?: false
}
