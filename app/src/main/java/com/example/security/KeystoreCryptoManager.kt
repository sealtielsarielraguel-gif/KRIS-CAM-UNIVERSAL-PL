package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface CredentialCipher {
  fun encrypt(plainText: String): String
  fun decrypt(cipherBlob: String): String
  fun isHardwareBacked(): Boolean
}

class KeystoreCryptoManager(
  private val keyAlias: String = DEFAULT_ALIAS
) : CredentialCipher {

  override fun encrypt(plainText: String): String {
    if (plainText.isEmpty()) return ""
    val secretKey = getOrCreateKey()
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, secretKey)
    val iv = cipher.iv
    val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
    val combined = ByteArray(1 + iv.size + encryptedBytes.size)
    combined[0] = iv.size.toByte()
    System.arraycopy(iv, 0, combined, 1, iv.size)
    System.arraycopy(encryptedBytes, 0, combined, 1 + iv.size, encryptedBytes.size)
    return PREFIX_V1 + Base64.encodeToString(combined, Base64.NO_WRAP)
  }

  override fun decrypt(cipherBlob: String): String {
    if (cipherBlob.isEmpty()) return ""
    if (!cipherBlob.startsWith(PREFIX_V1)) {
      throw IllegalArgumentException("Nieobsługiwany format zaszyfrowanych poświadczeń.")
    }
    val payload = Base64.decode(cipherBlob.removePrefix(PREFIX_V1), Base64.NO_WRAP)
    if (payload.size < 14) {
      throw IllegalArgumentException("Uszkodzony blok zaszyfrowanych danych.")
    }
    val ivLength = payload[0].toInt() and 0xFF
    if (ivLength <= 0 || payload.size <= 1 + ivLength) {
      throw IllegalArgumentException("Nieprawidłowy wektor inicjalizujący IV.")
    }
    val iv = payload.copyOfRange(1, 1 + ivLength)
    val cipherBytes = payload.copyOfRange(1 + ivLength, payload.size)
    val secretKey = getOrCreateKey()
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
    val plainBytes = cipher.doFinal(cipherBytes)
    return String(plainBytes, Charsets.UTF_8)
  }

  override fun isHardwareBacked(): Boolean {
    return runCatching {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      ks.containsAlias(keyAlias)
    }.getOrDefault(false)
  }

  private fun getOrCreateKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(keyAlias, null) as? SecretKey
    if (existing != null) return existing

    val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      keyAlias,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .setRandomizedEncryptionRequired(true)
      .build()
    keyGenerator.init(spec)
    return keyGenerator.generateKey()
  }

  companion object {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val DEFAULT_ALIAS = "kris_cam_universal_aes256_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val PREFIX_V1 = "ENC_GCM_V1:"
  }
}

/**
 * Szyfrator AES-256-GCM w pamięci używany w testach jednostkowych JVM (poza urządzeniem z AndroidKeyStore)
 * oraz przy szyfrowaniu eksportowanych konfiguracji z hasłem użytkownika.
 */
class AesGcmInMemoryCipher(
  private val rawKey: ByteArray = ByteArray(32).also { SecureRandom().nextBytes(it) }
) : CredentialCipher {

  override fun encrypt(plainText: String): String {
    if (plainText.isEmpty()) return ""
    val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    val key = javax.crypto.spec.SecretKeySpec(rawKey, "AES")
    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
    val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
    val combined = ByteArray(1 + iv.size + encrypted.size)
    combined[0] = iv.size.toByte()
    System.arraycopy(iv, 0, combined, 1, iv.size)
    System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
    return "ENC_MEM_V1:" + Base64.encodeToString(combined, Base64.NO_WRAP)
  }

  override fun decrypt(cipherBlob: String): String {
    if (cipherBlob.isEmpty()) return ""
    val payload = Base64.decode(cipherBlob.removePrefix("ENC_MEM_V1:"), Base64.NO_WRAP)
    val ivLen = payload[0].toInt() and 0xFF
    val iv = payload.copyOfRange(1, 1 + ivLen)
    val body = payload.copyOfRange(1 + ivLen, payload.size)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    val key = javax.crypto.spec.SecretKeySpec(rawKey, "AES")
    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
    return String(cipher.doFinal(body), Charsets.UTF_8)
  }

  override fun isHardwareBacked(): Boolean = false
}
