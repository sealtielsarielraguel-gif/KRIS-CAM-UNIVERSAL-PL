package com.example.data.model

enum class CameraCategory(val labelPl: String, val shortLabelPl: String) {
  WIRED_USB_OTG("Przewodowa USB / UVC / OTG", "USB / OTG"),
  WIRED_ETHERNET("Przewodowa Ethernet / PoE", "Ethernet"),
  WIRELESS_WIFI("Bezprzewodowa Wi-Fi / AP", "Wi-Fi"),
  IP_LOCAL("Kamera IP / NVR / DVR (LAN)", "IP LAN"),
  REMOTE_INTERNET("Kamera zdalna (DDNS / VPN / Publiczne IP)", "Zdalna")
}

enum class CameraProtocol(val labelPl: String, val defaultPort: Int, val requiresTlsCheck: Boolean = false) {
  UNKNOWN("Niepotwierdzony — wymaga identyfikacji", 0),
  RTSP("RTSP (H.264 / H.265)", 554),
  ONVIF("ONVIF (Profil S / T)", 80),
  HTTP_MJPEG("HTTP MJPEG / Migawki", 80),
  HTTPS_STREAM("HTTPS / HLS (TLS)", 443, requiresTlsCheck = true),
  CAMERA2_USB("USB Camera2 / UVC", 0),
  WEBRTC("WebRTC (wymaga serwera sygnalizacji)", 443, requiresTlsCheck = true)
}

enum class RtspTransport(val labelPl: String) {
  AUTO("Automatyczny (UDP z przełączeniem na TCP)"),
  TCP_INTERLEAVED("Wymuszony TCP (RTP over RTSP — za NAT/VPN)"),
  UDP_UNICAST("UDP Unicast (niskie opóźnienie w LAN)")
}

enum class ConnectionStatus(val labelPl: String) {
  ONLINE("Połączona"),
  CONNECTING("Łączenie..."),
  OFFLINE("Rozłączona"),
  ERROR("Błąd połączenia"),
  UNVERIFIED("Oczekuje na test")
}

enum class EventCategory(val labelPl: String) {
  CONNECTION("Połączenia"),
  DISCONNECT("Rozłączenia"),
  DISCOVERY("Wyszukiwanie"),
  SECURITY("Bezpieczeństwo"),
  RECORDING("Nagrania i zrzuty"),
  DIAGNOSTIC("Diagnostyka")
}

enum class EventSeverity(val labelPl: String) {
  INFO("Informacja"),
  WARNING("Ostrzeżenie"),
  ERROR("Błąd")
}

enum class RecordingMediaType(val labelPl: String) {
  SNAPSHOT("Zrzut obrazu"),
  VIDEO("Nagranie wideo")
}

data class CameraDevice(
  val id: Long = 0L,
  val name: String,
  val category: CameraCategory,
  val protocol: CameraProtocol,
  val host: String,
  val port: Int,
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
  val useSubStream: Boolean = false,
  val audioEnabled: Boolean = true,
  val rotationDegrees: Int = 0,
  val isFavorite: Boolean = false,
  val scheduleEnabled: Boolean = false,
  val autoReconnect: Boolean = true,
  val status: ConnectionStatus = ConnectionStatus.UNVERIFIED,
  val lastLatencyMs: Long? = null,
  val lastCheckedAt: Long? = null,
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis()
)

data class DiscoveredDevice(
  val id: String,
  val name: String,
  val host: String,
  val port: Int,
  val category: CameraCategory,
  val protocol: CameraProtocol,
  val manufacturer: String = "Nieznany producent",
  val model: String = "Urządzenie sieciowe",
  val xAddrs: String = "",
  val streamUri: String = "",
  val openPorts: List<Int> = emptyList(),
  val camera2Id: String = "",
  val usbVendorProduct: String = "",
  val latencyMs: Long = 0L,
  val capabilitySummary: String = ""
)

data class DiagnosticStepResult(
  val title: String,
  val passed: Boolean,
  val warning: Boolean = false,
  val detail: String,
  val durationMs: Long = 0L
)

data class TlsCertificateSummary(
  val subject: String,
  val issuer: String,
  val validFrom: String,
  val validUntil: String,
  val sha256Fingerprint: String,
  val isSelfSigned: Boolean,
  val isValidNow: Boolean,
  val hostnameMatches: Boolean
)

data class DiagnosticReport(
  val targetLabel: String,
  val redactedUri: String,
  val networkTypeLabel: String,
  val isVpnActive: Boolean,
  val steps: List<DiagnosticStepResult>,
  val tlsCertificate: TlsCertificateSummary? = null,
  val overallHealthy: Boolean,
  val recommendationPl: String,
  val timestamp: Long = System.currentTimeMillis()
)

data class MonitoringSchedule(
  val enabled: Boolean = false,
  val startHour: Int = 22,
  val startMinute: Int = 0,
  val endHour: Int = 6,
  val endMinute: Int = 0,
  val activeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)
)

data class AppSettings(
  val biometricEnabled: Boolean = false,
  val pinHash: String = "",
  val pinSalt: String = "",
  val lockTimeoutSeconds: Int = 60,
  val strictTlsVerification: Boolean = true,
  val disconnectNotificationsEnabled: Boolean = true,
  val autoReconnectEnabled: Boolean = true,
  val maxReconnectAttempts: Int = 5,
  val preferSubStreamInGrid: Boolean = true,
  val metatronGeometryIntensity: Float = 0.75f,
  val schedule: MonitoringSchedule = MonitoringSchedule()
) {
  val hasPinConfigured: Boolean
    get() = pinHash.isNotBlank() && pinSalt.isNotBlank()

  val isLockEnabled: Boolean
    get() = biometricEnabled || hasPinConfigured
}
