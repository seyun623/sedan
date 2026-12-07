package com.moneyflow.domain

/**
 * 백업 비밀번호와 가족 비밀번호가 같은지 본다. 두 비밀번호는 휴대폰 안 보안 영역에 암호화되어 있고,
 * 비교할 때만 잠깐 풀어 메모리에서 견준 뒤 버린다(평문을 따로 저장하지 않음).
 */
object PasswordReuse {
  /** 둘 다 비어 있지 않고 글자가 모두 같으면 true. 길이가 같으면 끝까지 비교한다(시간 차이로 새지 않게). */
  fun same(a: CharSequence?, b: CharSequence?): Boolean {
    if (a.isNullOrEmpty() || b.isNullOrEmpty()) return false
    if (a.length != b.length) return false
    var diff = 0
    for (i in a.indices) diff = diff or (a[i].code xor b[i].code)
    return diff == 0
  }

  /** 암호화해 둔 두 값을 [decrypt]로 풀어 비교한다. 풀 수 없으면 false. */
  fun sameEncrypted(encA: String?, encB: String?, decrypt: (String) -> String?): Boolean {
    if (encA == null || encB == null) return false
    val a = runCatching { decrypt(encA) }.getOrNull() ?: return false
    val b = runCatching { decrypt(encB) }.getOrNull() ?: return false
    return same(a, b)
  }
}
