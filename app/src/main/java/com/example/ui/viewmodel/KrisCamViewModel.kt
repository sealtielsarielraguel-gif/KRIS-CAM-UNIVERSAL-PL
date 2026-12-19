package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.KrisCamApplication
import com.example.data.model.AppSettings
import com.example.data.model.CameraCategory
import com.example.data.model.CameraDevice
import com.example.data.model.CameraProtocol
import com.example.data.model.ConnectionStatus
import com.example.data.model.DiagnosticReport
import com.example.data.model.DiscoveredDevice
import com.example.data.model.EventCategory
import com.example.data.model.EventSeverity
import com.example.data.model.MonitoringSchedule
import com.example.data.model.RecordingMediaType
import com.example.data.model.RtspTransport
import com.example.data.repository.EventLogItem
import com.example.data.repository.RecordingItem
import com.example.domain.diagnostics.ConnectionDiagnosticsEngine
import com.example.domain.discovery.LanNetworkScanner
import com.example.domain.discovery.OnvifProtocolClient
import com.example.domain.discovery.UsbCameraInspector
import com.example.domain.streaming.NotificationHelper
import com.example.security.PinHasher
import com.example.security.SecurityValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DiscoveryUiState(
  val isScanning: Boolean = false,
  val progress: Float = 0f,
  val statusMessage: String = "Gotowy do skanowania sieci lokalnej, ONVIF i USB OTG.",
  val networkSummary: String = "",
  val devices: List<DiscoveredDevice> = emptyList()
)

data class CameraFormDraft(
  val editingCameraId: Long = 0L,
  val name: String = "",
  val category: CameraCategory = CameraCategory.IP_LOCAL,
  val protocol: CameraProtocol = CameraProtocol.RTSP,
  val host: String = "",
  val port: String = "554",
  val mainStreamPath: String = "/stream1",
  val subStreamPath: String = "/stream2",
  val customUri: String = "",
  val username: String = "",
  val password: String = "",
  val rtspTransport: RtspTransport = RtspTransport.AUTO,
  val manufacturer: String = "",
  val model: String = "",
  val camera2Id: String = "",
  val usbVendorProduct: String = "",
  val pinnedTlsSha256: String = "",
  val allowSelfSignedTls: Boolean = false,
  val isFavorite: Boolean = false,
  val scheduleEnabled: Boolean = false,
  val autoReconnect: Boolean = true,
  val notes: String = "",
  val validationError: String? = null,
  val isTesting: Boolean = false,
  val testReport: DiagnosticReport? = null
)

class KrisCamViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as KrisCamApplication
  private val cameraRepo = app.cameraRepository
  private val eventRepo = app.eventLogRepository
  private val recordingRepo = app.recordingRepository
  private val prefsRepo = app.preferencesRepository
  private val transferRepo = app.configTransferRepository

  val cameras: StateFlow<List<CameraDevice>> = cameraRepo.camerasFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val eventLogs: StateFlow<List<EventLogItem>> = eventRepo.logsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val recordings: StateFlow<List<RecordingItem>> = recordingRepo.recordingsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val settings: StateFlow<AppSettings> = prefsRepo.settingsFlow
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

  private val _discoveryState = MutableStateFlow(DiscoveryUiState())
  val discoveryState: StateFlow<DiscoveryUiState> = _discoveryState.asStateFlow()

  private val _cameraDraft = MutableStateFlow(CameraFormDraft())
  val cameraDraft: StateFlow<CameraFormDraft> = _cameraDraft.asStateFlow()

  private val _diagnosticsReport = MutableStateFlow<DiagnosticReport?>(null)
  val diagnosticsReport: StateFlow<DiagnosticReport?> = _diagnosticsReport.asStateFlow()

  private val _isRunningDiagnostics = MutableStateFlow(false)
  val isRunningDiagnostics: StateFlow<Boolean> = _isRunningDiagnostics.asStateFlow()

  private val _selectedLiveCameraId = MutableStateFlow<Long?>(null)
  val selectedLiveCameraId: StateFlow<Long?> = _selectedLiveCameraId.asStateFlow()

  private val _gridCameraIds = MutableStateFlow<List<Long?>>(listOf(null, null, null, null))
  val gridCameraIds: StateFlow<List<Long?>> = _gridCameraIds.asStateFlow()

  private val _isSessionUnlocked = MutableStateFlow(false)
  val isSessionUnlocked: StateFlow<Boolean> = _isSessionUnlocked.asStateFlow()

  private val _uiMessage = MutableStateFlow<String?>(null)
  val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

  private var lastBackgroundedAt: Long = 0L
  private var scanJob: Job? = null

  init {
    refreshNetworkOverview()
  }

  fun clearMessage() {
    _uiMessage.value = null
  }

  fun showMessage(msg: String) {
    _uiMessage.value = msg
  }

  fun unlockSession() {
    _isSessionUnlocked.value = true
  }

  fun lockSession() {
    _isSessionUnlocked.value = false
  }

  fun onAppBackgrounded() {
    lastBackgroundedAt = System.currentTimeMillis()
  }

  fun onAppForegrounded() {
    val currentSettings = settings.value
    if (!currentSettings.isLockEnabled) {
      _isSessionUnlocked.value = true
      return
    }
    if (lastBackgroundedAt > 0L) {
      val elapsedSec = (System.currentTimeMillis() - lastBackgroundedAt) / 1000L
      if (elapsedSec >= currentSettings.lockTimeoutSeconds) {
        _isSessionUnlocked.value = false
      }
    }
  }

  fun verifyPinAndUnlock(pin: String): Boolean {
    val s = settings.value
    val ok = PinHasher.verifyPin(pin, s.pinHash, s.pinSalt)
    if (ok) {
      _isSessionUnlocked.value = true
      logEvent(
        category = EventCategory.SECURITY,
        title = "Odblokowano dostęp kodem PIN",
        details = "Sesja autoryzowana lokalnie."
      )
    } else {
      logEvent(
        category = EventCategory.SECURITY,
        severity = EventSeverity.WARNING,
        title = "Nieudana próba wpisania kodu PIN",
        details = "Odmowa dostępu do skarbca kamer."
      )
    }
    return ok
  }

  fun refreshNetworkOverview() {
    val net = LanNetworkScanner.inspectLocalNetwork(app)
    val usbCount = UsbCameraInspector.inspectAttachedCameras(app).size
    _discoveryState.update {
      it.copy(
        networkSummary = "${net.transportLabel} • IP: ${net.localIp ?: "brak"} • USB/External: $usbCount"
      )
    }
  }

  fun startFullDiscovery() {
    scanJob?.cancel()
    scanJob = viewModelScope.launch {
      val netInfo = LanNetworkScanner.inspectLocalNetwork(app)
      _discoveryState.value = DiscoveryUiState(
        isScanning = true,
        progress = 0.05f,
        statusMessage = "Skanowanie USB OTG/Camera2, ONVIF WS-Discovery oraz podsieci LAN...",
        networkSummary = "${netInfo.transportLabel} • IP: ${netInfo.localIp ?: "brak"}",
        devices = emptyList()
      )

      val usbDeferred = async(Dispatchers.IO) { UsbCameraInspector.inspectAttachedCameras(app) }
      val onvifDeferred = async(Dispatchers.IO) { OnvifProtocolClient.discoverDevices(app) }
      val lanDeferred = async(Dispatchers.IO) {
        LanNetworkScanner.scanLocalSubnet(app) { p ->
          _discoveryState.update { st -> st.copy(progress = (0.15f + p * 0.85f).coerceIn(0f, 1f)) }
        }
      }

      val usb = usbDeferred.await()
      val onvif = onvifDeferred.await()
      val lan = lanDeferred.await()

      val merged = linkedMapOf<String, DiscoveredDevice>()
      usb.forEach { merged[it.id] = it }
      onvif.forEach { merged["${it.host}:${it.port}"] = it }
      lan.forEach { dev ->
        val key = "${dev.host}:${dev.port}"
        val alreadyIdentifiedByOnvif = onvif.any { it.host == dev.host }
        if (!alreadyIdentifiedByOnvif && !merged.containsKey(key)) merged[key] = dev
      }

      val finalDevices = merged.values.toList()
      _discoveryState.value = DiscoveryUiState(
        isScanning = false,
        progress = 1f,
        statusMessage = if (finalDevices.isEmpty()) {
          "Zakończono skanowanie. Nie wykryto automatycznie kamer — możesz dodać kamerę ręcznie."
        } else {
          "Wykryto urządzeń: ${finalDevices.size} (USB: ${usb.size}, ONVIF: ${onvif.size}, LAN: ${lan.size})."
        },
        networkSummary = "${netInfo.transportLabel} • IP: ${netInfo.localIp ?: "brak"}",
        devices = finalDevices
      )

      logEvent(
        category = EventCategory.DISCOVERY,
        title = "Zakończono skanowanie urządzeń",
        details = "Znaleziono ${finalDevices.size} urządzeń w sieci lokalnej i na magistrali USB."
      )
    }
  }

  fun prepareNewCameraDraft() {
    _cameraDraft.value = CameraFormDraft()
  }

  fun prepareEditCameraDraft(camera: CameraDevice) {
    _cameraDraft.value = CameraFormDraft(
      editingCameraId = camera.id,
      name = camera.name,
      category = camera.category,
      protocol = camera.protocol,
      host = camera.host,
      port = if (camera.port > 0) camera.port.toString() else "",
      mainStreamPath = camera.mainStreamPath,
      subStreamPath = camera.subStreamPath,
      customUri = camera.customUri,
      username = camera.username,
      password = camera.password,
      rtspTransport = camera.rtspTransport,
      manufacturer = camera.manufacturer,
      model = camera.model,
      camera2Id = camera.camera2Id,
      usbVendorProduct = camera.usbVendorProduct,
      pinnedTlsSha256 = camera.pinnedTlsSha256,
      allowSelfSignedTls = camera.allowSelfSignedTls,
      isFavorite = camera.isFavorite,
      scheduleEnabled = camera.scheduleEnabled,
      autoReconnect = camera.autoReconnect,
      notes = camera.notes
    )
  }

  fun prefillDraftFromDiscovered(device: DiscoveredDevice) {
    _cameraDraft.value = CameraFormDraft(
      name = device.name,
      category = device.category,
      protocol = device.protocol,
      host = device.host,
      port = if (device.port > 0) device.port.toString() else "",
      mainStreamPath = if (device.protocol == CameraProtocol.RTSP) "/stream1" else "/",
      subStreamPath = if (device.protocol == CameraProtocol.RTSP) "/stream2" else "/",
      customUri = device.streamUri,
      manufacturer = device.manufacturer,
      model = device.model,
      camera2Id = device.camera2Id,
      usbVendorProduct = device.usbVendorProduct,
      notes = device.capabilitySummary
    )
  }

  fun updateDraft(transform: (CameraFormDraft) -> CameraFormDraft) {
    _cameraDraft.update { transform(it).copy(validationError = null) }
  }

  fun testDraftConnection() {
    val draft = _cameraDraft.value
    val portInt = draft.port.toIntOrNull() ?: draft.protocol.defaultPort
    val err = SecurityValidator.validateCameraInput(
      name = draft.name.ifBlank { "Test kamery" },
      host = draft.host,
      port = portInt,
      protocol = draft.protocol,
      customUri = draft.customUri
    )
    if (err != null) {
      _cameraDraft.update { it.copy(validationError = err) }
      return
    }

    val tempCamera = draftToDomain(draft, portInt)
    viewModelScope.launch {
      _cameraDraft.update { it.copy(isTesting = true, testReport = null) }
      val report = ConnectionDiagnosticsEngine.runDiagnostics(
        context = app,
        camera = tempCamera,
        strictTls = settings.value.strictTlsVerification
      )
      _cameraDraft.update {
        it.copy(
          isTesting = false,
          testReport = report,
          pinnedTlsSha256 = if (it.pinnedTlsSha256.isBlank() && report.tlsCertificate != null) {
            report.tlsCertificate.sha256Fingerprint
          } else it.pinnedTlsSha256
        )
      }
      logEvent(
        cameraName = tempCamera.name,
        category = EventCategory.DIAGNOSTIC,
        severity = if (report.overallHealthy) EventSeverity.INFO else EventSeverity.WARNING,
        title = "Test konfiguracji przed zapisem",
        details = report.recommendationPl
      )
    }
  }

  fun saveDraftCamera(onSaved: (Long) -> Unit) {
    val draft = _cameraDraft.value
    val portInt = draft.port.toIntOrNull() ?: draft.protocol.defaultPort
    val err = SecurityValidator.validateCameraInput(
      name = draft.name,
      host = draft.host,
      port = portInt,
      protocol = draft.protocol,
      customUri = draft.customUri
    )
    if (err != null) {
      _cameraDraft.update { it.copy(validationError = err) }
      return
    }

    viewModelScope.launch {
      val camera = draftToDomain(draft, portInt).copy(
        status = if (draft.testReport?.overallHealthy == true) ConnectionStatus.ONLINE else ConnectionStatus.UNVERIFIED
      )
      val savedId = cameraRepo.saveCamera(camera)
      logEvent(
        cameraId = savedId,
        cameraName = camera.name,
        category = EventCategory.CONNECTION,
        title = if (draft.editingCameraId == 0L) "Dodano nową kamerę" else "Zaktualizowano konfigurację kamery",
        details = "Protokół: ${camera.protocol.labelPl}, kategoria: ${camera.category.shortLabelPl}"
      )
      _uiMessage.value = "Zapisano kamerę „${camera.name}” (hasło zaszyfrowane w Android Keystore)."
      onSaved(savedId)
    }
  }

  fun deleteCamera(camera: CameraDevice) {
    viewModelScope.launch {
      cameraRepo.deleteCamera(camera.id)
      if (_selectedLiveCameraId.value == camera.id) {
        _selectedLiveCameraId.value = null
      }
      _gridCameraIds.update { slots -> slots.map { if (it == camera.id) null else it } }
      logEvent(
        cameraId = camera.id,
        cameraName = camera.name,
        category = EventCategory.CONNECTION,
        title = "Usunięto kamerę",
        details = "Konfiguracja i powiązane poświadczenia zostały usunięte z bazy lokalnej."
      )
      _uiMessage.value = "Usunięto kamerę „${camera.name}”."
    }
  }

  fun toggleFavorite(camera: CameraDevice) {
    viewModelScope.launch {
      cameraRepo.toggleFavorite(camera.id, camera.isFavorite)
    }
  }

  fun updateCameraPlaybackPrefs(camera: CameraDevice, rotation: Int? = null, audio: Boolean? = null, useSub: Boolean? = null) {
    viewModelScope.launch {
      cameraRepo.saveCamera(
        camera.copy(
          rotationDegrees = rotation ?: camera.rotationDegrees,
          audioEnabled = audio ?: camera.audioEnabled,
          useSubStream = useSub ?: camera.useSubStream
        )
      )
    }
  }

  fun selectLiveCamera(cameraId: Long) {
    _selectedLiveCameraId.value = cameraId
  }

  fun assignGridSlot(slotIndex: Int, cameraId: Long?) {
    if (slotIndex !in 0..3) return
    _gridCameraIds.update { list ->
      list.toMutableList().also { it[slotIndex] = cameraId }
    }
  }

  fun autofillGridSlots() {
    val all = cameras.value
    if (all.isEmpty()) return
    _gridCameraIds.value = List(4) { idx -> all.getOrNull(idx)?.id }
  }

  fun reportCameraConnectionState(camera: CameraDevice, status: ConnectionStatus, latencyMs: Long? = null, detail: String = "") {
    viewModelScope.launch {
      cameraRepo.updateStatus(camera.id, status, latencyMs)
      when (status) {
        ConnectionStatus.ONLINE -> logEvent(
          cameraId = camera.id,
          cameraName = camera.name,
          category = EventCategory.CONNECTION,
          title = "Połączono ze strumieniem na żywo",
          details = detail.ifBlank { "Połączenie aktywne (${camera.protocol.labelPl})." }
        )
        ConnectionStatus.ERROR, ConnectionStatus.OFFLINE -> {
          logEvent(
            cameraId = camera.id,
            cameraName = camera.name,
            category = EventCategory.DISCONNECT,
            severity = EventSeverity.WARNING,
            title = "Utracono połączenie z kamerą",
            details = detail.ifBlank { "Strumień przerwany." }
          )
          if (settings.value.disconnectNotificationsEnabled) {
            NotificationHelper.notifyConnectionLost(app, camera.name, detail)
          }
        }
        else -> Unit
      }
    }
  }

  fun runCameraDiagnostics(camera: CameraDevice) {
    viewModelScope.launch {
      _isRunningDiagnostics.value = true
      val report = ConnectionDiagnosticsEngine.runDiagnostics(
        context = app,
        camera = camera,
        strictTls = settings.value.strictTlsVerification
      )
      _diagnosticsReport.value = report
      _isRunningDiagnostics.value = false
      val tcpStep = report.steps.firstOrNull { it.title.contains("TCP") }
      cameraRepo.updateStatus(
        id = camera.id,
        status = if (report.overallHealthy) ConnectionStatus.ONLINE else ConnectionStatus.ERROR,
        latencyMs = tcpStep?.durationMs
      )
      logEvent(
        cameraId = camera.id,
        cameraName = camera.name,
        category = EventCategory.DIAGNOSTIC,
        severity = if (report.overallHealthy) EventSeverity.INFO else EventSeverity.WARNING,
        title = if (report.overallHealthy) "Diagnostyka: Połączenie poprawne" else "Diagnostyka: Wykryto problemy",
        details = report.recommendationPl
      )
    }
  }

  fun saveSnapshotBitmap(camera: CameraDevice, bitmap: Bitmap) {
    viewModelScope.launch(Dispatchers.IO) {
      val dir = File(app.filesDir, "snapshots").apply { mkdirs() }
      val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
      val safeName = camera.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)
      val fileName = "Zrzut_${safeName}_$stamp.png"
      val file = File(dir, fileName)
      FileOutputStream(file).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
      }
      recordingRepo.addRecording(
        cameraId = camera.id,
        cameraName = camera.name,
        mediaType = RecordingMediaType.SNAPSHOT,
        filePath = file.absolutePath,
        fileName = fileName,
        sizeBytes = file.length()
      )
      logEvent(
        cameraId = camera.id,
        cameraName = camera.name,
        category = EventCategory.RECORDING,
        title = "Zapisano zrzut obrazu",
        details = "Plik lokalny: $fileName (${file.length() / 1024} KB)"
      )
      withContext(Dispatchers.Main) {
        _uiMessage.value = "Zapisano zrzut obrazu: $fileName"
      }
    }
  }

  fun registerLocalVideoFile(camera: CameraDevice, file: File, durationMs: Long) {
    viewModelScope.launch {
      recordingRepo.addRecording(
        cameraId = camera.id,
        cameraName = camera.name,
        mediaType = RecordingMediaType.VIDEO,
        filePath = file.absolutePath,
        fileName = file.name,
        sizeBytes = file.length(),
        durationMs = durationMs
      )
      logEvent(
        cameraId = camera.id,
        cameraName = camera.name,
        category = EventCategory.RECORDING,
        title = "Zapisano nagranie wideo",
        details = "Plik: ${file.name} (${file.length() / 1024} KB)"
      )
      _uiMessage.value = "Zapisano nagranie wideo: ${file.name}"
    }
  }

  fun deleteRecording(item: RecordingItem) {
    viewModelScope.launch {
      recordingRepo.deleteRecording(item)
      _uiMessage.value = "Usunięto plik ${item.fileName}."
    }
  }

  fun clearEventLogs() {
    viewModelScope.launch {
      eventRepo.clearAll()
      _uiMessage.value = "Wyczyszczono historię zdarzeń."
    }
  }

  fun setBiometricEnabled(enabled: Boolean) {
    viewModelScope.launch {
      prefsRepo.setBiometricEnabled(enabled)
      logEvent(
        category = EventCategory.SECURITY,
        title = if (enabled) "Włączono blokadę biometryczną" else "Wyłączono blokadę biometryczną"
      )
    }
  }

  fun setAppPin(pin: String) {
    viewModelScope.launch {
      val hashed = PinHasher.hashPin(pin)
      prefsRepo.setPinCredentials(hashed.hashBase64, hashed.saltBase64)
      logEvent(
        category = EventCategory.SECURITY,
        title = "Ustawiono nowy kod PIN aplikacji",
        details = "Skrót PBKDF2WithHmacSHA256 zapisany lokalnie."
      )
      _uiMessage.value = "Zapisano kod PIN zabezpieczający dostęp."
    }
  }

  fun removeAppPin() {
    viewModelScope.launch {
      prefsRepo.clearPinCredentials()
      logEvent(
        category = EventCategory.SECURITY,
        severity = EventSeverity.WARNING,
        title = "Usunięto blokadę kodem PIN"
      )
      _uiMessage.value = "Usunięto kod PIN."
    }
  }

  fun setLockTimeout(seconds: Int) {
    viewModelScope.launch { prefsRepo.setLockTimeoutSeconds(seconds) }
  }

  fun setStrictTls(strict: Boolean) {
    viewModelScope.launch {
      prefsRepo.setStrictTls(strict)
      logEvent(
        category = EventCategory.SECURITY,
        severity = if (strict) EventSeverity.INFO else EventSeverity.WARNING,
        title = if (strict) "Włączono ścisłą weryfikację TLS/HTTPS" else "Złagodzono politykę TLS dla sieci lokalnej"
      )
    }
  }

  fun setDisconnectNotifications(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setDisconnectNotifications(enabled) }
  }

  fun setAutoReconnect(enabled: Boolean, maxAttempts: Int) {
    viewModelScope.launch { prefsRepo.setAutoReconnect(enabled, maxAttempts) }
  }

  fun setPreferSubStreamInGrid(preferSub: Boolean) {
    viewModelScope.launch { prefsRepo.setPreferSubStreamInGrid(preferSub) }
  }

  fun setMetatronIntensity(intensity: Float) {
    viewModelScope.launch { prefsRepo.setMetatronIntensity(intensity) }
  }

  fun updateSchedule(schedule: MonitoringSchedule) {
    viewModelScope.launch {
      prefsRepo.updateSchedule(schedule)
      _uiMessage.value = "Zapisano harmonogram monitoringu."
    }
  }

  fun exportConfigurationJson(passphrase: String): String {
    return transferRepo.exportToJson(cameras.value, passphrase)
  }

  fun importConfigurationJson(json: String, passphrase: String) {
    viewModelScope.launch {
      val result = transferRepo.importFromJson(json, passphrase)
      result.onSuccess { imported ->
        imported.forEach { cam ->
          cameraRepo.saveCamera(cam.copy(id = 0L))
        }
        logEvent(
          category = EventCategory.CONNECTION,
          title = "Zaimportowano konfigurację kamer",
          details = "Liczba zaimportowanych urządzeń: ${imported.size}"
        )
        _uiMessage.value = "Zaimportowano kamer: ${imported.size}."
      }.onFailure { err ->
        _uiMessage.value = "Błąd importu konfiguracji: ${err.message ?: "niepoprawny plik lub hasło"}."
      }
    }
  }

  fun wipeAllCredentials() {
    viewModelScope.launch {
      cameraRepo.wipeAllPasswords()
      logEvent(
        category = EventCategory.SECURITY,
        severity = EventSeverity.WARNING,
        title = "Wyczyszczono wszystkie zapisane hasła kamer",
        details = "Poświadczenia usunięte z lokalnej bazy Room."
      )
      _uiMessage.value = "Wszystkie zapisane hasła kamer zostały bezpiecznie usunięte."
    }
  }

  fun isHardwareKeystoreActive(): Boolean = cameraRepo.isHardwareKeystoreActive()

  private fun draftToDomain(draft: CameraFormDraft, portInt: Int): CameraDevice {
    return CameraDevice(
      id = draft.editingCameraId,
      name = draft.name.trim(),
      category = draft.category,
      protocol = draft.protocol,
      host = draft.host.trim(),
      port = if (draft.protocol == CameraProtocol.CAMERA2_USB) 0 else portInt,
      mainStreamPath = draft.mainStreamPath.trim(),
      subStreamPath = draft.subStreamPath.trim(),
      customUri = draft.customUri.trim(),
      username = draft.username.trim(),
      password = draft.password,
      rtspTransport = draft.rtspTransport,
      manufacturer = draft.manufacturer.trim(),
      model = draft.model.trim(),
      camera2Id = draft.camera2Id.trim(),
      usbVendorProduct = draft.usbVendorProduct.trim(),
      pinnedTlsSha256 = draft.pinnedTlsSha256.trim(),
      allowSelfSignedTls = draft.allowSelfSignedTls,
      isFavorite = draft.isFavorite,
      scheduleEnabled = draft.scheduleEnabled,
      autoReconnect = draft.autoReconnect,
      notes = draft.notes.trim()
    )
  }

  private fun logEvent(
    cameraId: Long? = null,
    cameraName: String = "System",
    category: EventCategory,
    severity: EventSeverity = EventSeverity.INFO,
    title: String,
    details: String = ""
  ) {
    viewModelScope.launch {
      eventRepo.log(cameraId, cameraName, category, severity, title, details)
    }
  }
}
