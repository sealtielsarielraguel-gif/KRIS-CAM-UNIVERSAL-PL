package com.example.data.repository

import com.example.data.local.CameraDao
import com.example.data.local.CameraEntity
import com.example.data.local.EventLogDao
import com.example.data.local.EventLogEntity
import com.example.data.local.RecordingDao
import com.example.data.local.RecordingEntity
import com.example.data.model.CameraCategory
import com.example.data.model.CameraDevice
import com.example.data.model.CameraProtocol
import com.example.data.model.ConnectionStatus
import com.example.data.model.EventCategory
import com.example.data.model.EventSeverity
import com.example.data.model.RecordingMediaType
import com.example.data.model.RtspTransport
import com.example.security.CredentialCipher
import com.example.security.KeystoreCryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CameraRepository(
  private val cameraDao: CameraDao,
  private val cipher: CredentialCipher = KeystoreCryptoManager()
) {
  val camerasFlow: Flow<List<CameraDevice>> = cameraDao.observeAll().map { list ->
    list.map { it.toDomain() }
  }

  fun observeCamera(id: Long): Flow<CameraDevice?> = cameraDao.observeById(id).map { it?.toDomain() }

  suspend fun getCamera(id: Long): CameraDevice? = cameraDao.getById(id)?.toDomain()

  suspend fun saveCamera(camera: CameraDevice): Long {
    val entity = camera.toEntity()
    return if (camera.id == 0L) {
      cameraDao.insert(entity)
    } else {
      cameraDao.update(entity)
      camera.id
    }
  }

  suspend fun deleteCamera(id: Long) = cameraDao.deleteById(id)

  suspend fun toggleFavorite(id: Long, current: Boolean) = cameraDao.updateFavorite(id, !current)

  suspend fun updateStatus(id: Long, status: ConnectionStatus, latencyMs: Long? = null) {
    cameraDao.updateStatus(id, status.name, latencyMs, System.currentTimeMillis())
  }

  suspend fun wipeAllPasswords() = cameraDao.clearAllPasswords()

  fun isHardwareKeystoreActive(): Boolean = cipher.isHardwareBacked()

  private fun CameraEntity.toDomain(): CameraDevice {
    val plainPassword = if (encryptedPassword.isNotBlank()) {
      runCatching { cipher.decrypt(encryptedPassword) }.getOrDefault("")
    } else ""
    return CameraDevice(
      id = id,
      name = name,
      category = runCatching { CameraCategory.valueOf(category) }.getOrDefault(CameraCategory.IP_LOCAL),
      protocol = runCatching { CameraProtocol.valueOf(protocol) }.getOrDefault(CameraProtocol.RTSP),
      host = host,
      port = port,
      mainStreamPath = mainStreamPath,
      subStreamPath = subStreamPath,
      customUri = customUri,
      username = username,
      password = plainPassword,
      rtspTransport = runCatching { RtspTransport.valueOf(rtspTransport) }.getOrDefault(RtspTransport.AUTO),
      manufacturer = manufacturer,
      model = model,
      camera2Id = camera2Id,
      usbVendorProduct = usbVendorProduct,
      pinnedTlsSha256 = pinnedTlsSha256,
      allowSelfSignedTls = allowSelfSignedTls,
      useSubStream = useSubStream,
      audioEnabled = audioEnabled,
      rotationDegrees = rotationDegrees,
      isFavorite = isFavorite,
      scheduleEnabled = scheduleEnabled,
      autoReconnect = autoReconnect,
      status = runCatching { ConnectionStatus.valueOf(status) }.getOrDefault(ConnectionStatus.UNVERIFIED),
      lastLatencyMs = lastLatencyMs,
      lastCheckedAt = lastCheckedAt,
      notes = notes,
      createdAt = createdAt
    )
  }

  private fun CameraDevice.toEntity(): CameraEntity {
    val encPass = if (password.isNotEmpty()) cipher.encrypt(password) else ""
    return CameraEntity(
      id = id,
      name = name.trim(),
      category = category.name,
      protocol = protocol.name,
      host = host.trim(),
      port = port,
      mainStreamPath = mainStreamPath.trim(),
      subStreamPath = subStreamPath.trim(),
      customUri = customUri.trim(),
      username = username.trim(),
      encryptedPassword = encPass,
      rtspTransport = rtspTransport.name,
      manufacturer = manufacturer.trim(),
      model = model.trim(),
      camera2Id = camera2Id.trim(),
      usbVendorProduct = usbVendorProduct.trim(),
      pinnedTlsSha256 = pinnedTlsSha256.trim(),
      allowSelfSignedTls = allowSelfSignedTls,
      useSubStream = useSubStream,
      audioEnabled = audioEnabled,
      rotationDegrees = rotationDegrees,
      isFavorite = isFavorite,
      scheduleEnabled = scheduleEnabled,
      autoReconnect = autoReconnect,
      status = status.name,
      lastLatencyMs = lastLatencyMs,
      lastCheckedAt = lastCheckedAt,
      notes = notes.trim(),
      createdAt = createdAt
    )
  }
}

data class EventLogItem(
  val id: Long,
  val timestamp: Long,
  val cameraId: Long?,
  val cameraName: String,
  val category: EventCategory,
  val severity: EventSeverity,
  val title: String,
  val details: String
)

class EventLogRepository(private val eventLogDao: EventLogDao) {
  val logsFlow: Flow<List<EventLogItem>> = eventLogDao.observeRecent().map { list ->
    list.map {
      EventLogItem(
        id = it.id,
        timestamp = it.timestamp,
        cameraId = it.cameraId,
        cameraName = it.cameraName,
        category = runCatching { EventCategory.valueOf(it.category) }.getOrDefault(EventCategory.CONNECTION),
        severity = runCatching { EventSeverity.valueOf(it.severity) }.getOrDefault(EventSeverity.INFO),
        title = it.title,
        details = it.details
      )
    }
  }

  suspend fun log(
    cameraId: Long? = null,
    cameraName: String = "System",
    category: EventCategory,
    severity: EventSeverity = EventSeverity.INFO,
    title: String,
    details: String = ""
  ) {
    eventLogDao.insert(
      EventLogEntity(
        timestamp = System.currentTimeMillis(),
        cameraId = cameraId,
        cameraName = cameraName,
        category = category.name,
        severity = severity.name,
        title = title,
        details = details
      )
    )
  }

  suspend fun clearAll() = eventLogDao.clearAll()
}

data class RecordingItem(
  val id: Long,
  val cameraId: Long?,
  val cameraName: String,
  val mediaType: RecordingMediaType,
  val filePath: String,
  val fileName: String,
  val sizeBytes: Long,
  val durationMs: Long,
  val createdAt: Long
)

class RecordingRepository(private val recordingDao: RecordingDao) {
  val recordingsFlow: Flow<List<RecordingItem>> = recordingDao.observeAll().map { list ->
    list.map {
      RecordingItem(
        id = it.id,
        cameraId = it.cameraId,
        cameraName = it.cameraName,
        mediaType = runCatching { RecordingMediaType.valueOf(it.mediaType) }.getOrDefault(RecordingMediaType.SNAPSHOT),
        filePath = it.filePath,
        fileName = it.fileName,
        sizeBytes = it.sizeBytes,
        durationMs = it.durationMs,
        createdAt = it.createdAt
      )
    }
  }

  suspend fun addRecording(
    cameraId: Long?,
    cameraName: String,
    mediaType: RecordingMediaType,
    filePath: String,
    fileName: String,
    sizeBytes: Long,
    durationMs: Long = 0L
  ): Long {
    return recordingDao.insert(
      RecordingEntity(
        cameraId = cameraId,
        cameraName = cameraName,
        mediaType = mediaType.name,
        filePath = filePath,
        fileName = fileName,
        sizeBytes = sizeBytes,
        durationMs = durationMs,
        createdAt = System.currentTimeMillis()
      )
    )
  }

  suspend fun deleteRecording(item: RecordingItem) {
    runCatching { java.io.File(item.filePath).delete() }
    recordingDao.deleteById(item.id)
  }
}
