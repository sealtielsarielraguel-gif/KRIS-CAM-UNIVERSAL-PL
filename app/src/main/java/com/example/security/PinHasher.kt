package com.example.security

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PinHasher {
  private const val ITERATIONS = 100_000
  private const val KEY_LENGTH_BITS = 256
  private const val SALT_BYTES = 16

  data class HashedPin(val hashBase64: String, val saltBase64: String)

  fun hashPin(pin: String): HashedPin {
    require(pin.length in 4..12 && pin.all { it.isDigit() }) {
      "Kod PIN musi składać się z 4 do 12 cyfr."
    }
    val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
    val hash = deriveKey(pin.toCharArray(), salt)
    return HashedPin(
      hashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP),
      saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP)
    )
  }

  fun verifyPin(pin: String, storedHashBase64: String, storedSaltBase64: String): Boolean {
    if (pin.isBlank() || storedHashBase64.isBlank() || storedSaltBase64.isBlank()) return false
    return runCatching {
      val salt = Base64.decode(storedSaltBase64, Base64.NO_WRAP)
      val expected = Base64.decode(storedHashBase64, Base64.NO_WRAP)
      val actual = deriveKey(pin.toCharArray(), salt)
      MessageDigest.isEqual(actual, expected)
    }.getOrDefault(false)
  }

  private fun deriveKey(chars: CharArray, salt: ByteArray): ByteArray {
    val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
    return try {
      SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
    }
  }
}
