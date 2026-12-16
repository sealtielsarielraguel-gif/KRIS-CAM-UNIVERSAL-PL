package com.example.domain.discovery

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import com.example.data.model.CameraCategory
import com.example.data.model.CameraProtocol
import com.example.data.model.DiscoveredDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket

object LanNetworkScanner {

  private val CAMERA_PORTS = listOf(554, 8554, 80, 443, 8080, 8443, 8000, 8899)

  data class LocalNetworkInfo(
    val localIp: String?,
    val subnetPrefix: String?,
    val transportLabel: String,
    val isVpnActive: Boolean
  )

  fun inspectLocalNetwork(context: Context): LocalNetworkInfo {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val activeNetwork = cm?.activeNetwork
    val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
    val linkProps: LinkProperties? = activeNetwork?.let { cm.getLinkProperties(it) }

    val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    val transportLabel = when {
      caps == null -> "Brak aktywnego połączenia"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet (Przewodowe)"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && isVpn -> "Wi-Fi + Tunel VPN"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi (Sieć lokalna)"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) && isVpn -> "Sieć komórkowa + VPN"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Sieć komórkowa (połączenie zdalne)"
      else -> "Aktywna sieć systemowa"
    }

    val ipv4FromLink = linkProps?.linkAddresses
      ?.map { it.address }
      ?.filterIsInstance<Inet4Address>()
      ?.firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
      ?.hostAddress

    val localIp = ipv4FromLink ?: findSiteLocalIpv4Fallback()
    val prefix = localIp?.substringBeforeLast('.')?.takeIf { it.count { c -> c == '.' } == 2 }
    return LocalNetworkInfo(
      localIp = localIp,
      subnetPrefix = prefix,
      transportLabel = transportLabel,
      isVpnActive = isVpn
    )
  }

  suspend fun scanLocalSubnet(
    context: Context,
    onProgress: (Float) -> Unit = {}
  ): List<DiscoveredDevice> = withContext(Dispatchers.IO) {
    val info = inspectLocalNetwork(context)
    val prefix = info.subnetPrefix ?: return@withContext emptyList()
    val selfIp = info.localIp

    val semaphore = Semaphore(28)
    val hosts = (1..254).map { "$prefix.$it" }.filter { it != selfIp }
    var completed = 0
    val total = hosts.size.toFloat()

    val found = coroutineScope {
      hosts.map { ip ->
        async {
          semaphore.withPermit {
            val openPorts = mutableListOf<Int>()
            var bestLatency = Long.MAX_VALUE

            // Szybkie sprawdzenie kluczowych portów kamerowych (RTSP 554, 8554, HTTP 80, 8080, HTTPS 443)
            for (port in CAMERA_PORTS) {
              val latency = probeTcpPort(ip, port, timeoutMs = 210)
              if (latency != null) {
                openPorts.add(port)
                if (latency < bestLatency) bestLatency = latency
              }
            }

            synchronized(this@LanNetworkScanner) {
              completed++
              onProgress((completed / total).coerceIn(0f, 1f))
            }

            if (openPorts.isEmpty()) return@withPermit null
            val primaryPort = when {
              554 in openPorts -> 554
              8554 in openPorts -> 8554
              8899 in openPorts -> 8899
              443 in openPorts -> 443
              8443 in openPorts -> 8443
              8080 in openPorts -> 8080
              else -> openPorts.first()
            }
            val protocol = when (primaryPort) {
              554, 8554 -> CameraProtocol.RTSP
              8899 -> CameraProtocol.ONVIF
              443, 8443 -> CameraProtocol.HTTPS_STREAM
              else -> CameraProtocol.HTTP_MJPEG
            }
            val category = if (info.transportLabel.contains("Ethernet")) {
              CameraCategory.WIRED_ETHERNET
            } else {
              CameraCategory.IP_LOCAL
            }
            // Oficjalny profil lokalny z projektu społecznościowego dla produktu 3222494:
            // RTSP :8554/main_ch i ONVIF :8899. Używamy go tylko po wykryciu obu portów.
            // Dla pozostałych urządzeń nie zgadujemy ścieżki RTSP.
            val isLsc3222494Profile = 8554 in openPorts && 8899 in openPorts
            val rtspHint = if (isLsc3222494Profile) {
              "rtsp://$ip:8554/main_ch"
            } else ""

            DiscoveredDevice(
              id = "lan_${ip}_$primaryPort",
              name = if (8554 in openPorts && 8899 in openPorts) {
                "Możliwa LSC SI M25601 ($ip)"
              } else "Urządzenie sieciowe $ip",
              host = ip,
              port = primaryPort,
              category = category,
              protocol = protocol,
              manufacturer = if (8554 in openPorts && 8899 in openPorts) {
                "LSC Smart Connect — identyfikacja niepotwierdzona"
              } else if (8000 in openPorts) "Prawdopodobnie Hikvision / NVR" else "Host lokalny LAN",
              model = if (isLsc3222494Profile) {
                "LSC SI M25601 / 3222494 (profil portów zgodny; potwierdź urządzenie)"
              } else "Wykryte porty: ${openPorts.joinToString(", ")}",
              xAddrs = if (isLsc3222494Profile) {
                "http://$ip:8899/onvif/device_service"
              } else "",
              streamUri = rtspHint,
              openPorts = openPorts,
              latencyMs = if (bestLatency == Long.MAX_VALUE) 0L else bestLatency,
              capabilitySummary = "Porty: ${openPorts.joinToString("/")} • ${bestLatency} ms"
            )
          }
        }
      }.awaitAll().filterNotNull()
    }
    found.sortedBy { it.latencyMs }
  }

  fun probeTcpPort(host: String, port: Int, timeoutMs: Int = 1500): Long? {
    val start = System.currentTimeMillis()
    return try {
      Socket().use { socket ->
        socket.connect(InetSocketAddress(host, port), timeoutMs)
      }
      (System.currentTimeMillis() - start).coerceAtLeast(1L)
    } catch (_: Exception) {
      null
    }
  }

  private fun findSiteLocalIpv4Fallback(): String? {
    return runCatching {
      val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
      for (ni in interfaces) {
        if (!ni.isUp || ni.isLoopback) continue
        for (addr in ni.inetAddresses) {
          if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
            return addr.hostAddress
          }
        }
      }
      null
    }.getOrNull()
  }
}
