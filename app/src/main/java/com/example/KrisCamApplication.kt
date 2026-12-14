package com.example

import android.app.Application
import com.example.data.local.KrisCamDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.CameraRepository
import com.example.data.repository.ConfigTransferRepository
import com.example.data.repository.EventLogRepository
import com.example.data.repository.RecordingRepository
import com.example.domain.streaming.NotificationHelper
import com.example.security.KeystoreCryptoManager

class KrisCamApplication : Application() {

  val database: KrisCamDatabase by lazy { KrisCamDatabase.getInstance(this) }
  val cryptoManager: KeystoreCryptoManager by lazy { KeystoreCryptoManager() }
  val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(this) }
  val cameraRepository: CameraRepository by lazy {
    CameraRepository(database.cameraDao(), cryptoManager)
  }
  val eventLogRepository: EventLogRepository by lazy {
    EventLogRepository(database.eventLogDao())
  }
  val recordingRepository: RecordingRepository by lazy {
    RecordingRepository(database.recordingDao())
  }
  val configTransferRepository: ConfigTransferRepository by lazy {
    ConfigTransferRepository()
  }

  override fun onCreate() {
    super.onCreate()
    NotificationHelper.ensureChannel(this)
  }
}
