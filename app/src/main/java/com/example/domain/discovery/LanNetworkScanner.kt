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

  // Porty są wyłącznie wskazówką diagnostyczną. Sam otwarty port nie potwierdza protokołu kamery.
  private val PROBE_PORTS = listOf(554, 8554, 80, 443, 8080, 8443, 8000, 8899)
  private const val MAX_HOSTS_PER_SCAN = 1024

  data class LocalNetworkInfo(
    val localIp: String?,
    val subnetHosts: List<String>,
    val gatewayIps: Set<String>,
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

    val localLink = linkProps?.linkAddresses
      ?.firstOrNull { it.address is Inet4Address && !it.address.isLoopbackAddress && it.address.isSiteLocalAddress }
    val localIp = (localLink?.address as? Inet4Address)?.hostAddress
    val hosts = localLink?.let { ipv4HostsForSubnet(it.address as Inet4Address, it.prefixLength) }.orEmpty()
    val gateways = linkProps?.routes
      ?.mapNotNull { route -> (route.gateway as? Inet4Address)?.hostAddress }
      ?.toSet()
      .orEmpty()

    return LocalNetworkInfo(
      localIp = localIp,
      subnetHosts = hosts,
      gatewayIps = gateways,
      transportLabel = transportLabel,
      isVpnActive = isVpn
    )
  }

  internal fun ipv4HostsForSubnet(address: Inet4Address, prefixLength: Int): List<String> {
    if (prefixLength !in 1..30) return emptyList()
    val bytes = address.address
    val ip = ((bytes[0].toLong() and 0xff) shl 24) or
      ((bytes[1].toLong() and 0xff) shl 16) or
      ((bytes[2].toLong() and 0xff) shl 8) or
      (bytes[3].toLong() and 0xff)
    val mask = (0xffffffffL shl (32 - prefixLength)) and 0xffffffffL
    val network = ip and mask
    val broadcast = network or (mask xor 0xffffffffL)
    val hostCount = broadcast - network - 1L
    if (hostCount <= 0L || hostCount > MAX_HOSTS_PER_SCAN) return emptyList()
    return (network + 1 until broadcast).map { value ->
      listOf(
        ((value shr 24) and 0xff),
        ((value shr 16) and 0xff),
        ((value shr 8) and 0xff),
        (value and 0xff)
      ).joinToString(".")
    }
  }

  suspend fun scanLocalSubnet(
    context: Context,
    onProgress: (Float) -> Unit = {}
  ): List<DiscoveredDevice> = withContext(Dispatchers.IO) {
    val info = inspectLocalNetwork(context)
    val selfIp = info.localIp ?: return@withContext emptyList()
    if (info.subnetHosts.isEmpty()) return@withContext emptyList()

    val excluded = info.gatewayIps + selfIp
    val hosts = info.subnetHosts.filterNot { it in excluded }
    if (hosts.isEmpty()) return@withContext emptyList()

    val semaphore = Semaphore(28)
    var completed = 0
    val total = hosts.size.toFloat()

    val found = coroutineScope {
      hosts.map { ip ->
        async {
          semaphore.withPermit {
            val openPorts = mutableListOf<Int>()
            var bestLatency = Long.MAX_VALUE
            for (port in PROBE_PORTS) {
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
            val category = if (info.transportLabel.contains("Ethernet")) {
              CameraCategory.WIRED_ETHERNET
            } else {
              CameraCategory.IP_LOCAL
            }

            // Nie przypisujemy RTSP/HTTP/HTTPS na podstawie samego numeru portu.
            // ONVIF jest identyfikowany oddzielnym mechanizmem WS-Discovery.
            DiscoveredDevice(
              id = "lan_$ip",
              name = "Niezweryfikowane urządzenie sieciowe",
              host = ip,
              port = 0,
              category = category,
              protocol = CameraProtocol.UNKNOWN,
              manufacturer = "Nieustalony",
              model = "Usługa sieciowa — typ urządzenia niepotwierdzony",
              openPorts = openPorts,
              latencyMs = if (bestLatency == Long.MAX_VALUE) 0L else bestLatency,
              capabilitySummary = "Otwarte porty TCP (bez identyfikacji protokołu): ${openPorts.joinToString(", ")}"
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
}
