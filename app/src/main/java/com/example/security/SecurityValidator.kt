package com.example.security

import com.example.data.model.CameraCategory
import com.example.data.model.CameraDevice
import com.example.data.model.CameraProtocol
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.net.URLEncoder

object SecurityValidator {

  private val ipv4Regex = Regex(
    "^((25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d)$"
  )
  private val domainRegex = Regex(
    "^([a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\\.)*[a-zA-Z0-9][a-zA-Z0-9-]{0,61}[a-zA-Z0-9]$"
  )

  fun validateCameraInput(
    name: String,
    host: String,
    port: Int,
    protocol: CameraProtocol,
    customUri: String
  ): String? {
    if (name.isBlank()) return "Podaj nazwę kamery."
    if (protocol == CameraProtocol.CAMERA2_USB) return null
    if (protocol == CameraProtocol.UNKNOWN) return "Najpierw potwierdź protokół kamery i wybierz właściwy typ połączenia."
    if (customUri.isNotBlank()) {
      val parsed = runCatching { URI(customUri.trim()) }.getOrNull()
        ?: return "Nieprawidłowy format adresu URI."
      val scheme = parsed.scheme?.lowercase() ?: ""
      if (scheme !in setOf("rtsp", "rtsps", "http", "https")) {
        return "Obsługiwane schematy URI to wyłącznie rtsp, rtsps, http oraz https."
      }
      if (parsed.host.isNullOrBlank()) {
        return "Adres URI nie zawiera poprawnego hosta lub adresu IP."
      }
      validateCleartextEndpoint(customUri.trim())?.let { return it }
      return null
    }
    val cleanHost = host.trim().removePrefix("[").removeSuffix("]")
    if (cleanHost.isBlank()) return "Podaj adres IP lub nazwę domeny DDNS kamery."
    if (!isValidHost(cleanHost)) return "Nieprawidłowy adres IPv4, IPv6 lub nazwa hosta."
    if (protocol in setOf(CameraProtocol.ONVIF, CameraProtocol.HTTP_MJPEG) && !isPrivateOrLoopbackHost(cleanHost)) {
      return "Niezabezpieczony HTTP jest dozwolony wyłącznie dla kamer w sieci lokalnej. Dla połączeń zdalnych użyj HTTPS."
    }
    if (port !in 1..65535) return "Port musi mieścić się w zakresie od 1 do 65535."
    return null
  }

  fun isValidHost(host: String): Boolean {
    val clean = host.trim().removePrefix("[").removeSuffix("]")
    if (clean.isEmpty()) return false
    if (ipv4Regex.matches(clean)) return true
    if (clean.contains(':')) {
      return runCatching { InetAddress.getByName(clean) is Inet6Address }.getOrDefault(false)
    }
    return domainRegex.matches(clean)
  }

  fun isPrivateOrLoopbackHost(host: String): Boolean {
    val clean = host.trim().removePrefix("[").removeSuffix("]")
    if (clean.equals("localhost", ignoreCase = true)) return true
    if (ipv4Regex.matches(clean)) {
      val parts = clean.split('.').map { it.toInt() }
      return when {
        parts[0] == 10 -> true
        parts[0] == 127 -> true
        parts[0] == 192 && parts[1] == 168 -> true
        parts[0] == 172 && parts[1] in 16..31 -> true
        parts[0] == 169 && parts[1] == 254 -> true
        else -> false
      }
    }
    return runCatching {
      val addr = InetAddress.getByName(clean)
      addr.isSiteLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress
    }.getOrDefault(false)
  }

  fun buildConnectionUri(camera: CameraDevice, includeCredentials: Boolean, useSubStream: Boolean = camera.useSubStream): String {
    if (camera.protocol == CameraProtocol.CAMERA2_USB) {
      return "usb-camera://${camera.camera2Id.ifBlank { "uvc" }}"
    }
    if (camera.protocol == CameraProtocol.UNKNOWN) return ""
    val rawCustom = camera.customUri.trim()
    if (rawCustom.isNotBlank()) {
      return if (includeCredentials) {
        injectCredentialsIntoUri(rawCustom, camera.username, camera.password)
      } else {
        redactUriCredentials(rawCustom)
      }
    }
    val scheme = when (camera.protocol) {
      CameraProtocol.UNKNOWN -> ""
      CameraProtocol.RTSP -> "rtsp"
      CameraProtocol.HTTPS_STREAM, CameraProtocol.WEBRTC -> "https"
      CameraProtocol.ONVIF, CameraProtocol.HTTP_MJPEG -> "http"
      CameraProtocol.CAMERA2_USB -> "usb"
    }
    val formattedHost = formatHostForUri(camera.host.trim())
    val path = (if (useSubStream && camera.subStreamPath.isNotBlank()) camera.subStreamPath else camera.mainStreamPath)
      .trim()
      .let { if (it.isEmpty()) "" else if (it.startsWith("/")) it else "/$it" }
    val portPart = if (camera.port > 0) ":${camera.port}" else ""
    val authPart = if (includeCredentials && camera.username.isNotBlank()) {
      val userEnc = urlEncodeUserInfo(camera.username)
      val passPart = if (camera.password.isNotEmpty()) ":${urlEncodeUserInfo(camera.password)}" else ""
      "$userEnc$passPart@"
    } else ""
    return "$scheme://$authPart$formattedHost$portPart$path"
  }

  fun redactUriCredentials(uri: String): String {
    if (uri.isBlank()) return ""
    return uri.replace(Regex("(://)([^/@]+@)"), "$1***:***@")
  }

  /**
   * App-level cleartext gate. Android Network Security Config remains permissive so that
   * cameras with dynamic private LAN IPs keep working; every app HTTP client must call this.
   */
  fun validateCleartextEndpoint(uri: String): String? {
    val parsed = runCatching { URI(uri.trim()) }.getOrNull()
      ?: return "Nieprawidłowy adres połączenia."
    if (!parsed.scheme.equals("http", ignoreCase = true)) return null
    val host = parsed.host?.takeIf { it.isNotBlank() }
      ?: return "Adres HTTP nie zawiera prawidłowego hosta."
    return if (isPrivateOrLoopbackHost(host)) null
    else "Zablokowano niezabezpieczony HTTP poza siecią lokalną. Użyj HTTPS."
  }

  fun isRemoteCleartextWarning(camera: CameraDevice, strictTls: Boolean): Boolean {
    if (!strictTls) return false
    val uri = buildConnectionUri(camera, includeCredentials = false)
    val isHttpPlain = uri.startsWith("http://", ignoreCase = true)
    return isHttpPlain && (camera.category == CameraCategory.REMOTE_INTERNET || !isPrivateOrLoopbackHost(camera.host))
  }

  private fun formatHostForUri(host: String): String {
    val clean = host.removePrefix("[").removeSuffix("]")
    return if (clean.contains(':') && !clean.startsWith("[")) "[$clean]" else clean
  }

  private fun injectCredentialsIntoUri(uri: String, username: String, password: String): String {
    if (username.isBlank() || uri.contains("@")) return uri
    val schemeIdx = uri.indexOf("://")
    if (schemeIdx < 0) return uri
    val userEnc = urlEncodeUserInfo(username)
    val passPart = if (password.isNotEmpty()) ":${urlEncodeUserInfo(password)}" else ""
    return uri.substring(0, schemeIdx + 3) + "$userEnc$passPart@" + uri.substring(schemeIdx + 3)
  }

  private fun urlEncodeUserInfo(value: String): String {
    return URLEncoder.encode(value, "UTF-8").replace("+", "%20")
  }
}
