package com.example.data.repository

import android.util.Base64
import com.example.data.model.CameraCategory
import com.example.data.model.CameraDevice
import com.example.data.model.CameraProtocol
import com.example.data.model.RtspTransport
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@JsonClass(generateAdapter = true)
data class ExportCameraEntry(
  val name: String,
  val category: String,
  val protocol: String,
  val host: String,
  val port: Int,
  val mainStreamPath: String,
  val subStreamPath: String,
  val customUri: String,
  val username: String,
  val encryptedPasswordPayload: String = "",
  val rtspTransport: String,
  val manufacturer: String,
  val model: String,
  val pinnedTlsSha256: String,
  val allowSelfSignedTls: Boolean,
  val isFavorite: Boolean,
  val scheduleEnabled: Boolean,
  val autoReconnect: Boolean,
  val notes: String
)

@JsonClass(generateAdapter = true)
data class ConfigExportBundle(
  val formatVersion: Int = 1,
  val appName: String = "KRIS CAM UNIVERSAL PL",
  val exportedAt: Long = System.currentTimeMillis(),
  val includesEncryptedPasswords: Boolean = false,
  val cameras: List<ExportCameraEntry> = emptyList()
)

class ConfigTransferRepository {

  private val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  private val adapter = moshi.adapter(ConfigExportBundle::class.java).indent("  ")

  fun exportToJson(cameras: List<CameraDevice>, exportPassphrase: String = ""): String {
    val includePass = exportPassphrase.isNotBlank()
    val entries = cameras.map { cam ->
      val encPass = if (includePass && cam.password.isNotEmpty()) {
        encryptWithPassphrase(cam.password, exportPassphrase)
      } else ""
      ExportCameraEntry(
        name = cam.name,
        category = cam.category.name,
        protocol = cam.protocol.name,
        host = cam.host,
        port = cam.port,
        mainStreamPath = cam.mainStreamPath,
        subStreamPath = cam.subStreamPath,
        customUri = cam.customUri,
        username = cam.username,
        encryptedPasswordPayload = encPass,
        rtspTransport = cam.rtspTransport.name,
        manufacturer = cam.manufacturer,
        model = cam.model,
        pinnedTlsSha256 = cam.pinnedTlsSha256,
        allowSelfSignedTls = cam.allowSelfSignedTls,
        isFavorite = cam.isFavorite,
        scheduleEnabled = cam.scheduleEnabled,
        autoReconnect = cam.autoReconnect,
        notes = cam.notes
      )
    }
    return adapter.toJson(
      ConfigExportBundle(
        includesEncryptedPasswords = includePass,
        cameras = entries
      )
    )
  }

  fun importFromJson(json: String, importPassphrase: String = ""): Result<List<CameraDevice>> {
    return runCatching {
      val bundle = adapter.fromJson(json)
        ?: throw IllegalArgumentException("Plik konfiguracji ma nieprawidłowy format JSON.")
      bundle.cameras.map { entry ->
        val plainPassword = if (entry.encryptedPasswordPayload.isNotBlank()) {
          if (importPassphrase.isBlank()) ""
          else decryptWithPassphrase(entry.encryptedPasswordPayload, importPassphrase)
        } else ""
        CameraDevice(
          name = entry.name,
          category = runCatching { CameraCategory.valueOf(entry.category) }.getOrDefault(CameraCategory.IP_LOCAL),
          protocol = runCatching { CameraProtocol.valueOf(entry.protocol) }.getOrDefault(CameraProtocol.RTSP),
          host = entry.host,
          port = entry.port,
          mainStreamPath = entry.mainStreamPath,
          subStreamPath = entry.subStreamPath,
          customUri = entry.customUri,
          username = entry.username,
          password = plainPassword,
          rtspTransport = runCatching { RtspTransport.valueOf(entry.rtspTransport) }.getOrDefault(RtspTransport.AUTO),
          manufacturer = entry.manufacturer,
          model = entry.model,
          pinnedTlsSha256 = entry.pinnedTlsSha256,
          allowSelfSignedTls = entry.allowSelfSignedTls,
          isFavorite = entry.isFavorite,
          scheduleEnabled = entry.scheduleEnabled,
          autoReconnect = entry.autoReconnect,
          notes = entry.notes
        )
      }
    }
  }

  private fun encryptWithPassphrase(plainText: String, passphrase: String): String {
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
    val key = deriveAesKey(passphrase, salt)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
    val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
    val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
    val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
    val bodyB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
    return "PBKDF2_GCM_V1:$saltB64:$ivB64:$bodyB64"
  }

  private fun decryptWithPassphrase(payload: String, passphrase: String): String {
    val parts = payload.split(":")
    if (parts.size != 4 || parts[0] != "PBKDF2_GCM_V1") {
      throw IllegalArgumentException("Nieobsługiwany format zaszyfrowanego eksportu.")
    }
    val salt = Base64.decode(parts[1], Base64.NO_WRAP)
    val iv = Base64.decode(parts[2], Base64.NO_WRAP)
    val body = Base64.decode(parts[3], Base64.NO_WRAP)
    val key = deriveAesKey(passphrase, salt)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
    return String(cipher.doFinal(body), Charsets.UTF_8)
  }

  private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
    val spec = PBEKeySpec(passphrase.toCharArray(), salt, 65_536, 256)
    return try {
      val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
      SecretKeySpec(bytes, "AES")
    } finally {
      spec.clearPassword()
    }
  }
}
