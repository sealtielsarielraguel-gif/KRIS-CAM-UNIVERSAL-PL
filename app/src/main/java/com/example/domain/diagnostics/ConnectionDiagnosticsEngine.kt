package com.example.domain.diagnostics

import android.content.Context
import com.example.data.model.CameraCategory
import com.example.data.model.CameraDevice
import com.example.data.model.CameraProtocol
import com.example.data.model.DiagnosticReport
import com.example.data.model.DiagnosticStepResult
import com.example.data.model.TlsCertificateSummary
import com.example.domain.discovery.LanNetworkScanner
import com.example.domain.discovery.UsbCameraInspector
import com.example.security.SecurityValidator
import com.example.security.TlsCertificateInspector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI

object ConnectionDiagnosticsEngine {

  suspend fun runDiagnostics(
    context: Context,
    camera: CameraDevice,
    strictTls: Boolean
  ): DiagnosticReport = withContext(Dispatchers.IO) {
    val steps = mutableListOf<DiagnosticStepResult>()
    val netInfo = LanNetworkScanner.inspectLocalNetwork(context)
    val redactedUri = SecurityValidator.buildConnectionUri(camera, includeCredentials = false)

    // Krok 1: Aktywna sieć i interfejs
    steps.add(
      DiagnosticStepResult(
        title = "Interfejs sieciowy urządzenia",
        passed = netInfo.localIp != null || netInfo.isVpnActive || camera.protocol == CameraProtocol.CAMERA2_USB,
        warning = camera.category == CameraCategory.IP_LOCAL && netInfo.transportLabel.contains("komórkowa") && !netInfo.isVpnActive,
        detail = buildString {
          append(netInfo.transportLabel)
          if (netInfo.localIp != null) append(" • IP lokalne: ${netInfo.localIp}")
        }
      )
    )

    // Specjalna ścieżka dla kamery przewodowej USB / Camera2
    if (camera.protocol == CameraProtocol.CAMERA2_USB || camera.category == CameraCategory.WIRED_USB_OTG) {
      val usbDevices = UsbCameraInspector.inspectAttachedCameras(context)
      val matched = usbDevices.firstOrNull {
        (camera.camera2Id.isNotBlank() && it.camera2Id == camera.camera2Id) ||
          (camera.usbVendorProduct.isNotBlank() && it.usbVendorProduct == camera.usbVendorProduct)
      } ?: usbDevices.firstOrNull()

      steps.add(
        DiagnosticStepResult(
          title = "Wykrywanie USB OTG / UVC i Camera2 HAL",
          passed = matched != null && matched.camera2Id.isNotBlank(),
          warning = matched != null && matched.camera2Id.isBlank(),
          detail = when {
            matched == null -> "Nie wykryto podłączonej kamery USB UVC ani zewnętrznego urządzenia Camera2."
            matched.camera2Id.isBlank() -> "Wykryto urządzenie USB (${matched.usbVendorProduct}), lecz system Android Camera2 nie udostępnia jeszcze strumienia EXTERNAL dla tego układu."
            else -> "Kamera gotowa: ${matched.name} (${matched.capabilitySummary})"
          }
        )
      )
      val ok = steps.all { it.passed }
      return@withContext DiagnosticReport(
        targetLabel = camera.name,
        redactedUri = redactedUri,
        networkTypeLabel = netInfo.transportLabel,
        isVpnActive = netInfo.isVpnActive,
        steps = steps,
        overallHealthy = ok,
        recommendationPl = if (ok) {
          "Kamera USB jest wykryta i gotowa do podglądu na żywo."
        } else {
          "Sprawdź przewód USB OTG, zasilanie kamery UVC oraz uprawnienie Aparat w systemie Android."
        }
      )
    }

    // Specjalna informacja dla WebRTC (wymaga serwera sygnalizacji)
    if (camera.protocol == CameraProtocol.WEBRTC) {
      steps.add(
        DiagnosticStepResult(
          title = "Zgodność protokołu WebRTC",
          passed = false,
          warning = true,
          detail = "Bezpośredni strumień WebRTC wymaga dedykowanego serwera sygnalizacji ICE/SDP producenta. Zalecane przełączenie kamery na RTSP lub ONVIF."
        )
      )
    }

    // Wyciągamy docelowy host i port z customUri lub pól formularza
    val targetHost: String
    val targetPort: Int
    if (camera.customUri.isNotBlank()) {
      val parsed = runCatching { URI(camera.customUri.trim()) }.getOrNull()
      targetHost = parsed?.host?.removePrefix("[")?.removeSuffix("]") ?: camera.host
      targetPort = parsed?.port?.takeIf { it > 0 } ?: camera.protocol.defaultPort
    } else {
      targetHost = camera.host.trim().removePrefix("[").removeSuffix("]")
      targetPort = camera.port.takeIf { it > 0 } ?: camera.protocol.defaultPort
    }

    // Krok 2: Polityka bezpieczeństwa zdalnego HTTP
    if (SecurityValidator.isRemoteCleartextWarning(camera, strictTls)) {
      steps.add(
        DiagnosticStepResult(
          title = "Polityka szyfrowania połączeń zdalnych",
          passed = false,
          warning = true,
          detail = "Połączenie zdalne używa nieszyfrowanego protokołu HTTP. Ze względów bezpieczeństwa zalecane jest HTTPS lub tunel VPN."
        )
      )
    }

    // Krok 3: Rozwiązywanie DNS / DDNS oraz IPv4/IPv6
    val dnsStart = System.currentTimeMillis()
    val resolvedAddresses = runCatching { InetAddress.getAllByName(targetHost).toList() }.getOrNull()
    val dnsDuration = (System.currentTimeMillis() - dnsStart).coerceAtLeast(1L)

    if (resolvedAddresses.isNullOrEmpty()) {
      steps.add(
        DiagnosticStepResult(
          title = "Rozwiązywanie adresu DNS / DDNS",
          passed = false,
          detail = "Nie udało się rozwiązać nazwy hosta '$targetHost'. Sprawdź domenę DDNS lub połączenie z Internetem.",
          durationMs = dnsDuration
        )
      )
      return@withContext DiagnosticReport(
        targetLabel = camera.name,
        redactedUri = redactedUri,
        networkTypeLabel = netInfo.transportLabel,
        isVpnActive = netInfo.isVpnActive,
        steps = steps,
        overallHealthy = false,
        recommendationPl = "Sprawdź poprawność adresu IP lub domeny DDNS oraz aktywne połączenie sieciowe."
      )
    }

    val v4Count = resolvedAddresses.count { it is Inet4Address }
    val v6Count = resolvedAddresses.count { it is Inet6Address }
    steps.add(
      DiagnosticStepResult(
        title = "Rozwiązywanie DNS / walidacja IP",
        passed = true,
        detail = "Rozwiązano $targetHost → IPv4: $v4Count, IPv6: $v6Count (${resolvedAddresses.first().hostAddress})",
        durationMs = dnsDuration
      )
    )

    // Krok 4: Test gniazda TCP i RTT
    val tcpLatency = LanNetworkScanner.probeTcpPort(targetHost, targetPort, timeoutMs = 3000)
    if (tcpLatency == null) {
      steps.add(
        DiagnosticStepResult(
          title = "Dostępność portu TCP $targetPort",
          passed = false,
          detail = "Przekroczono czas oczekiwania lub odmowa połączenia z $targetHost:$targetPort.",
          durationMs = 3000L
        )
      )
      return@withContext DiagnosticReport(
        targetLabel = camera.name,
        redactedUri = redactedUri,
        networkTypeLabel = netInfo.transportLabel,
        isVpnActive = netInfo.isVpnActive,
        steps = steps,
        overallHealthy = false,
        recommendationPl = buildTcpFailureHint(camera, targetPort, netInfo.isVpnActive)
      )
    }

    steps.add(
      DiagnosticStepResult(
        title = "Dostępność portu TCP $targetPort",
        passed = true,
        detail = "Połączenie TCP nawiązane pomyślnie (opóźnienie RTT: $tcpLatency ms).",
        durationMs = tcpLatency
      )
    )

    // Krok 5: Inspekcja certyfikatu TLS dla HTTPS / portów 443 / 8443
    var certSummary: TlsCertificateSummary? = null
    if (camera.protocol == CameraProtocol.HTTPS_STREAM || targetPort == 443 || targetPort == 8443 ||
      redactedUri.startsWith("https://", ignoreCase = true) || redactedUri.startsWith("rtsps://", ignoreCase = true)
    ) {
      val certRes = TlsCertificateInspector.inspectServerCertificate(targetHost, targetPort)
      certRes.onSuccess { summary ->
        certSummary = summary
        val pinMatches = camera.pinnedTlsSha256.isBlank() ||
          camera.pinnedTlsSha256.equals(summary.sha256Fingerprint, ignoreCase = true)
        val trusted = (summary.isValidNow && (!summary.isSelfSigned || camera.allowSelfSignedTls) && pinMatches)
        steps.add(
          DiagnosticStepResult(
            title = "Weryfikacja certyfikatu TLS / X.509",
            passed = trusted,
            warning = summary.isSelfSigned && !camera.allowSelfSignedTls,
            detail = buildString {
              append("Wystawca: ${summary.issuer.take(64)} • Ważny do: ${summary.validUntil}")
              if (summary.isSelfSigned) append(" • Certyfikat samopodpisany")
              if (!pinMatches) append(" • NIEZGODNOŚĆ odcisku SHA-256!")
            }
          )
        )
      }.onFailure { err ->
        steps.add(
          DiagnosticStepResult(
            title = "Weryfikacja certyfikatu TLS / X.509",
            passed = false,
            detail = "Błąd uzgadniania TLS: ${err.message ?: "nieznany błąd"}"
          )
        )
      }
    }

    // Krok 6: Sonda protokołu RTSP OPTIONS
    if (camera.protocol == CameraProtocol.RTSP || targetPort == 554 || targetPort == 8554) {
      val rtspProbe = probeRtspOptions(targetHost, targetPort, redactedUri)
      steps.add(rtspProbe)
    }

    val healthy = steps.all { it.passed }
    val recommendation = when {
      healthy -> "Połączenie sprawne i zweryfikowane. Możesz uruchomić podgląd na żywo."
      steps.any { it.title.contains("TLS") && !it.passed } ->
        "Wykryto problem z certyfikatem TLS. Dla kamery w sieci lokalnej możesz przypiąć odcisk SHA-256 w edycji kamery."
      steps.any { it.title.contains("RTSP") && it.detail.contains("401") } ->
        "Serwer RTSP odpowiada, ale wymaga poprawnej nazwy użytkownika i hasła."
      else -> "Sprawdź konfigurację protokołu, port oraz ścieżkę strumienia w ustawieniach kamery."
    }

    DiagnosticReport(
      targetLabel = camera.name,
      redactedUri = redactedUri,
      networkTypeLabel = netInfo.transportLabel,
      isVpnActive = netInfo.isVpnActive,
      steps = steps,
      tlsCertificate = certSummary,
      overallHealthy = healthy,
      recommendationPl = recommendation
    )
  }

  private fun probeRtspOptions(host: String, port: Int, redactedUri: String): DiagnosticStepResult {
    val start = System.currentTimeMillis()
    return runCatching {
      Socket().use { socket ->
        socket.connect(InetSocketAddress(host, port), 3000)
        socket.soTimeout = 3000
        val out = socket.getOutputStream()
        val req = "OPTIONS $redactedUri RTSP/1.0\r\nCSeq: 1\r\nUser-Agent: KrisCamUniversalPL/1.0\r\n\r\n"
        out.write(req.toByteArray(Charsets.US_ASCII))
        out.flush()
        val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
        val statusLine = reader.readLine() ?: throw IllegalStateException("Brak odpowiedzi RTSP")
        val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        val ok = statusLine.contains("200")
        val authNeeded = statusLine.contains("401")
        DiagnosticStepResult(
          title = "Odpowiedź protokołu RTSP (OPTIONS)",
          passed = ok || authNeeded,
          warning = authNeeded,
          detail = if (authNeeded) {
            "Serwer RTSP aktywny ($statusLine) — wymagane uwierzytelnienie."
          } else {
            "Odpowiedź serwera: $statusLine"
          },
          durationMs = elapsed
        )
      }
    }.getOrElse { err ->
      DiagnosticStepResult(
        title = "Odpowiedź protokołu RTSP (OPTIONS)",
        passed = false,
        detail = "Brak poprawnej odpowiedzi RTSP: ${err.message ?: "błąd gniazda"}"
      )
    }
  }

  private fun buildTcpFailureHint(camera: CameraDevice, port: Int, isVpn: Boolean): String {
    return when {
      camera.category == CameraCategory.REMOTE_INTERNET && !isVpn ->
        "Port $port jest niedostępny z zewnątrz. Zweryfikuj przekierowanie portów (Port Forwarding) na routerze, reguły zapory lub połącz się przez VPN."
      camera.category == CameraCategory.IP_LOCAL ->
        "Upewnij się, że telefon jest w tej samej sieci Wi-Fi co kamera i port $port jest aktywny w ustawieniach urządzenia."
      else ->
        "Urządzenie nie odpowiada na porcie TCP $port. Sprawdź adres IP, zasilanie kamery i zaporę sieciową."
    }
  }
}
