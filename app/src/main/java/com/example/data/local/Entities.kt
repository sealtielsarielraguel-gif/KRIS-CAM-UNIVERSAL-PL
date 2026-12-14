package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cameras")
data class CameraEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val category: String,
  val protocol: String,
  val host: String,
  val port: Int,
  val mainStreamPath: String,
  val subStreamPath: String,
  val customUri: String,
  val username: String,
  val encryptedPassword: String,
  val rtspTransport: String,
  val manufacturer: String,
  val model: String,
  val camera2Id: String,
  val usbVendorProduct: String,
  val pinnedTlsSha256: String,
  val allowSelfSignedTls: Boolean,
  val useSubStream: Boolean,
  val audioEnabled: Boolean,
  val rotationDegrees: Int,
  val isFavorite: Boolean,
  val scheduleEnabled: Boolean,
  val autoReconnect: Boolean,
  val status: String,
  val lastLatencyMs: Long?,
  val lastCheckedAt: Long?,
  val notes: String,
  val createdAt: Long
)

@Entity(tableName = "event_logs")
data class EventLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val timestamp: Long,
  val cameraId: Long?,
  val cameraName: String,
  val category: String,
  val severity: String,
  val title: String,
  val details: String
)

@Entity(tableName = "recordings")
data class RecordingEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val cameraId: Long?,
  val cameraName: String,
  val mediaType: String,
  val filePath: String,
  val fileName: String,
  val sizeBytes: Long,
  val durationMs: Long,
  val createdAt: Long
)
