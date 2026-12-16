package com.example.domain.discovery

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Base64
import com.example.data.model.CameraCategory
import com.example.data.model.CameraProtocol
import com.example.data.model.DiscoveredDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.security.SecurityValidator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit

object OnvifProtocolClient {

  private const val WS_DISCOVERY_ADDR = "239.255.255.250"
  private const val WS_DISCOVERY_PORT = 3702

  data class OnvifProbeMatch(
    val endpointReference: String,
    val xAddrs: List<String>,
    val scopes: List<String>,
    val types: String,
    val host: String,
    val port: Int,
    val manufacturerHint: String,
    val modelHint: String,
    val latencyMs: Long
  )

  suspend fun discoverDevices(context: Context, timeoutMs: Int = 2800): List<DiscoveredDevice> =
    withContext(Dispatchers.IO) {
      val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
      val multicastLock = runCatching {
        wifiManager?.createMulticastLock("kris_cam_onvif_discovery")?.apply {
          setReferenceCounted(false)
          acquire()
        }
      }.getOrNull()

      val results = linkedMapOf<String, DiscoveredDevice>()
      try {
        val messageId = "uuid:${UUID.randomUUID()}"
        val probeXml = buildWsDiscoveryProbe(messageId)
        val probeBytes = probeXml.toByteArray(Charsets.UTF_8)
        val startMs = System.currentTimeMillis()

        DatagramSocket().use { socket ->
          socket.broadcast = true
          socket.soTimeout = 700
          val group = InetAddress.getByName(WS_DISCOVERY_ADDR)
          val packet = DatagramPacket(probeBytes, probeBytes.size, group, WS_DISCOVERY_PORT)
          socket.send(packet)

          val buffer = ByteArray(16 * 1024)
          val deadline = System.currentTimeMillis() + timeoutMs
          while (System.currentTimeMillis() < deadline) {
            val recvPacket = DatagramPacket(buffer, buffer.size)
            try {
              socket.receive(recvPacket)
              val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
              val xml = String(recvPacket.data, 0, recvPacket.length, Charsets.UTF_8)
              val senderIp = recvPacket.address?.hostAddress ?: ""
              val match = parseWsDiscoveryResponse(xml, senderIp, elapsed)
              if (match != null) {
                val primaryUrl = match.xAddrs.firstOrNull() ?: ""
                val key = "${match.host}:${match.port}"
                val title = if (match.modelHint != "Urządzenie ONVIF") {
                  "${match.manufacturerHint} ${match.modelHint}".trim()
                } else {
                  "Kamera ONVIF (${match.host})"
                }
                results[key] = DiscoveredDevice(
                  id = "onvif_${match.host}_${match.port}",
                  name = title,
                  host = match.host,
                  port = match.port,
                  category = CameraCategory.IP_LOCAL,
                  protocol = CameraProtocol.ONVIF,
                  manufacturer = match.manufacturerHint,
                  model = match.modelHint,
                  xAddrs = primaryUrl,
                  openPorts = listOf(match.port),
                  latencyMs = match.latencyMs,
                  capabilitySummary = "ONVIF WS-Discovery • Port ${match.port}"
                )
              }
            } catch (_: SocketTimeoutException) {
              // Oczekujemy na kolejne odpowiedzi do upływu okna czasu
            }
          }
        }
      } catch (_: Exception) {
        // Obsługa braku interfejsu multicast w środowisku testowym
      } finally {
        runCatching {
          if (multicastLock?.isHeld == true) multicastLock.release()
        }
      }
      results.values.toList()
    }

  fun parseWsDiscoveryResponse(xml: String, fallbackHost: String, latencyMs: Long = 0L): OnvifProbeMatch? {
    return runCatching {
      val factory = XmlPullParserFactory.newInstance().apply {
        isNamespaceAware = true
      }
      val parser = factory.newPullParser()
      parser.setInput(StringReader(xml))

      var xAddrsRaw = ""
      var scopesRaw = ""
      var typesRaw = ""
      var addressRaw = ""
      var currentTag = ""

      var eventType = parser.eventType
      while (eventType != XmlPullParser.END_DOCUMENT) {
        when (eventType) {
          XmlPullParser.START_TAG -> currentTag = parser.name ?: ""
          XmlPullParser.TEXT -> {
            val text = parser.text?.trim().orEmpty()
            if (text.isNotEmpty()) {
              when (currentTag.lowercase()) {
                "xaddrs" -> xAddrsRaw = text
                "scopes" -> scopesRaw = text
                "types" -> typesRaw = text
                "address" -> if (addressRaw.isEmpty()) addressRaw = text
              }
            }
          }
          XmlPullParser.END_TAG -> currentTag = ""
        }
        eventType = parser.next()
      }

      val xAddrs = xAddrsRaw.split(Regex("\\s+")).filter { it.isNotBlank() }
      val scopes = scopesRaw.split(Regex("\\s+")).filter { it.isNotBlank() }
      if (xAddrs.isEmpty() && fallbackHost.isBlank()) return@runCatching null

      val parsedUri = xAddrs.firstOrNull()?.let { runCatching { URI(it) }.getOrNull() }
      val host = parsedUri?.host?.takeIf { it.isNotBlank() } ?: fallbackHost
      val port = parsedUri?.port?.takeIf { it > 0 } ?: 80

      val nameScope = extractScopeValue(scopes, "onvif://www.onvif.org/name/")
      val hardwareScope = extractScopeValue(scopes, "onvif://www.onvif.org/hardware/")
      val mfgScope = extractScopeValue(scopes, "onvif://www.onvif.org/manufacturer/")

      OnvifProbeMatch(
        endpointReference = addressRaw,
        xAddrs = xAddrs,
        scopes = scopes,
        types = typesRaw,
        host = host,
        port = port,
        manufacturerHint = mfgScope.ifBlank { nameScope }.ifBlank { "Producent ONVIF" },
        modelHint = hardwareScope.ifBlank { nameScope }.ifBlank { "Urządzenie ONVIF" },
        latencyMs = latencyMs
      )
    }.getOrNull()
  }

  suspend fun fetchStreamUri(
    xAddrs: String,
    username: String,
    password: String,
    client: OkHttpClient = OkHttpClient.Builder()
      .connectTimeout(5, TimeUnit.SECONDS)
      .readTimeout(6, TimeUnit.SECONDS)
      .build()
  ): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val mediaUrl = xAddrs.replace("/onvif/device_service", "/onvif/media_service")
      val profilesBody = buildSoapEnvelope(
        username = username,
        password = password,
        bodyXml = "<trt:GetProfiles xmlns:trt=\"http://www.onvif.org/ver10/media/wsdl\"/>"
      )
      val profilesResp = postSoap(client, mediaUrl, profilesBody)
      val profileToken = parseFirstProfileToken(profilesResp)
        ?: throw IllegalStateException("Kamera ONVIF nie zwróciła żadnego profilu wideo.")

      val streamReqBody = buildSoapEnvelope(
        username = username,
        password = password,
        bodyXml = """
          <trt:GetStreamUri xmlns:trt="http://www.onvif.org/ver10/media/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema">
            <trt:StreamSetup>
              <tt:Stream>RTP-Unicast</tt:Stream>
              <tt:Transport><tt:Protocol>RTSP</tt:Protocol></tt:Transport>
            </trt:StreamSetup>
            <trt:ProfileToken>$profileToken</trt:ProfileToken>
          </trt:GetStreamUri>
        """.trimIndent()
      )
      val streamResp = postSoap(client, mediaUrl, streamReqBody)
      parseTagText(streamResp, "Uri")
        ?: throw IllegalStateException("Nie udało się odczytać adresu RTSP z odpowiedzi ONVIF.")
    }
  }

  fun parseFirstProfileToken(xml: String): String? = runCatching {
    val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
    val parser = factory.newPullParser()
    parser.setInput(StringReader(xml))
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      if (event == XmlPullParser.START_TAG && parser.name?.equals("Profiles", ignoreCase = true) == true) {
        val token = parser.getAttributeValue(null, "token")
        if (!token.isNullOrBlank()) return@runCatching token
      }
      event = parser.next()
    }
    null
  }.getOrNull()

  fun parseTagText(xml: String, targetTag: String): String? = runCatching {
    val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
    val parser = factory.newPullParser()
    parser.setInput(StringReader(xml))
    var active = false
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> active = parser.name?.equals(targetTag, ignoreCase = true) == true
        XmlPullParser.TEXT -> if (active && !parser.text.isNullOrBlank()) return@runCatching parser.text.trim()
        XmlPullParser.END_TAG -> active = false
      }
      event = parser.next()
    }
    null
  }.getOrNull()

  private fun postSoap(client: OkHttpClient, url: String, xml: String): String {
    SecurityValidator.validateCleartextEndpoint(url)?.let { throw SecurityException(it) }
    val request = Request.Builder()
      .url(url)
      .post(xml.toRequestBody("application/soap+xml; charset=utf-8".toMediaType()))
      .build()
    client.newCall(request).execute().use { resp ->
      if (!resp.isSuccessful) {
        throw IllegalStateException("Błąd HTTP ONVIF (${resp.code})")
      }
      return resp.body?.string().orEmpty()
    }
  }

  private fun extractScopeValue(scopes: List<String>, prefix: String): String {
    val found = scopes.firstOrNull { it.startsWith(prefix, ignoreCase = true) } ?: return ""
    return java.net.URLDecoder.decode(found.substring(prefix.length), "UTF-8")
  }

  private fun buildWsDiscoveryProbe(messageId: String): String {
    return """
      <?xml version="1.0" encoding="utf-8"?>
      <s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope"
                  xmlns:a="http://schemas.xmlsoap.org/ws/2004/08/addressing"
                  xmlns:d="http://schemas.xmlsoap.org/ws/2005/04/discovery"
                  xmlns:dn="http://www.onvif.org/ver10/network/wsdl">
        <s:Header>
          <a:Action s:mustUnderstand="1">http://schemas.xmlsoap.org/ws/2005/04/discovery/Probe</a:Action>
          <a:MessageID>$messageId</a:MessageID>
          <a:ReplyTo><a:Address>http://schemas.xmlsoap.org/ws/2004/08/addressing/role/anonymous</a:Address></a:ReplyTo>
          <a:To s:mustUnderstand="1">urn:schemas-xmlsoap-org:ws:2005:04:discovery</a:To>
        </s:Header>
        <s:Body>
          <d:Probe>
            <d:Types>dn:NetworkVideoTransmitter</d:Types>
          </d:Probe>
        </s:Body>
      </s:Envelope>
    """.trimIndent()
  }

  private fun buildSoapEnvelope(username: String, password: String, bodyXml: String): String {
    val header = if (username.isNotBlank()) {
      val nonce = ByteArray(16).also { SecureRandom().nextBytes(it) }
      val df = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
      }
      val created = df.format(Date())
      val sha1 = MessageDigest.getInstance("SHA-1")
      sha1.update(nonce)
      sha1.update(created.toByteArray(Charsets.UTF_8))
      sha1.update(password.toByteArray(Charsets.UTF_8))
      val digestB64 = Base64.encodeToString(sha1.digest(), Base64.NO_WRAP)
      val nonceB64 = Base64.encodeToString(nonce, Base64.NO_WRAP)
      """
        <s:Header>
          <Security s:mustUnderstand="1" xmlns="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd">
            <UsernameToken>
              <Username>$username</Username>
              <Password Type="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-username-token-profile-1.0#PasswordDigest">$digestB64</Password>
              <Nonce EncodingType="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd#Base64Binary">$nonceB64</Nonce>
              <Created xmlns="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd">$created</Created>
            </UsernameToken>
          </Security>
        </s:Header>
      """.trimIndent()
    } else "<s:Header/>"

    return """
      <?xml version="1.0" encoding="utf-8"?>
      <s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope">
        $header
        <s:Body>$bodyXml</s:Body>
      </s:Envelope>
    """.trimIndent()
  }
}
