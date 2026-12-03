package com.moneyflow.domain

import com.moneyflow.testing.PlainSecretStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordReuseTest {
  @Test fun samePlain() {
    assertTrue(PasswordReuse.same("family-pw-1", "family-pw-1"))
    assertFalse(PasswordReuse.same("family-pw-1", "family-pw-2"))
    assertFalse(PasswordReuse.same("abc", "abcd"))
    assertFalse(PasswordReuse.same("", ""))
    assertFalse(PasswordReuse.same(null, "x"))
  }

  @Test fun sameEncryptedComparesDecryptedValues() {
    val backup = PlainSecretStore.encrypt("우리집비번2026")
    val family = PlainSecretStore.encrypt("우리집비번2026")
    assertTrue(PasswordReuse.sameEncrypted(backup, family, PlainSecretStore::decrypt))
    assertFalse(PasswordReuse.sameEncrypted(backup, PlainSecretStore.encrypt("다른비번99"), PlainSecretStore::decrypt))
    assertFalse(PasswordReuse.sameEncrypted(backup, null, PlainSecretStore::decrypt))
  }

  @Test fun undecryptableIsNotSame() {
    assertFalse(PasswordReuse.sameEncrypted("a", "a") { error("keystore gone") })
  }
}
