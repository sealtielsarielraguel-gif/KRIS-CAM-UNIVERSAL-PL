package com.example

import com.example.data.model.CameraCategory
import com.example.data.model.CameraDevice
import com.example.data.model.CameraProtocol
import com.example.data.model.MonitoringSchedule
import com.example.data.repository.ConfigTransferRepository
import com.example.domain.discovery.LanNetworkScanner
import com.example.domain.discovery.OnvifProtocolClient
import com.example.domain.streaming.ScheduleEvaluator
import com.example.security.AesGcmInMemoryCipher
import com.example.security.PinHasher
import com.example.security.SecurityValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KrisCamSecurityAndProtocolTest {

  @Test
  fun `lan subnet calculation respects prefix and excludes network and broadcast addresses`() {
    val address = InetAddress.getByName("192.168.10.42") as java.net.Inet4Address
    val hosts = LanNetworkScanner.ipv4HostsForSubnet(address, 24)
    assertEquals(254, hosts.size)
    assertTrue(hosts.contains("192.168.10.1"))
    assertTrue(hosts.contains("192.168.10.254"))
    assertFalse(hosts.contains("192.168.10.0"))
    assertFalse(hosts.contains("192.168.10.255"))
    assertTrue(LanNetworkScanner.ipv4HostsForSubnet(address, 16).isEmpty())
  }

  @Test
  fun `pin hasher verifies matching pin and rejects invalid pin`() {
    val hashed = PinHasher.hashPin("482910")
    assertTrue(PinHasher.verifyPin("482910", hashed.hashBase64, hashed.saltBase64))
    assertFalse(PinHasher.verifyPin("482911", hashed.hashBase64, hashed.saltBase64))
    assertFalse(PinHasher.verifyPin("", hashed.hashBase64, hashed.saltBase64))
  }

  @Test
  fun `aes gcm cipher produces randomized ciphertext and decrypts accurately`() {
    val cipher = AesGcmInMemoryCipher()
    val plain = "KluczKamery!991"
    val enc1 = cipher.encrypt(plain)
    val enc2 = cipher.encrypt(plain)
    assertNotEquals(enc1, enc2)
    assertEquals(plain, cipher.decrypt(enc1))
    assertEquals(plain, cipher.decrypt(enc2))
  }

  @Test
  fun `security validator validates ipv4 ipv6 ddns and redacts credentials`() {
    assertNull(SecurityValidator.validateCameraInput("Biuro", "192.168.1.50", 554, CameraProtocol.RTSP, ""))
    assertNull(SecurityValidator.validateCameraInput("IPv6", "2001:db8::1", 554, CameraProtocol.RTSP, ""))
    assertNull(SecurityValidator.validateCameraInput("DDNS", "kamera.mojadomena.pl", 443, CameraProtocol.HTTPS_STREAM, ""))
    assertNotNull(SecurityValidator.validateCameraInput("", "192.168.1.50", 554, CameraProtocol.RTSP, ""))
    assertNotNull(SecurityValidator.validateCameraInput("Zły port", "192.168.1.50", 70000, CameraProtocol.RTSP, ""))
    assertNotNull(SecurityValidator.validateCameraInput("Zły schemat", "", 0, CameraProtocol.RTSP, "javascript:alert(1)"))

    val cam = CameraDevice(
      name = "Test",
      category = CameraCategory.REMOTE_INTERNET,
      protocol = CameraProtocol.RTSP,
      host = "2001:db8::1",
      port = 554,
      mainStreamPath = "/live",
      username = "operator",
      password = "secretPassword"
    )
    val fullUri = SecurityValidator.buildConnectionUri(cam, includeCredentials = true)
    val safeUri = SecurityValidator.buildConnectionUri(cam, includeCredentials = false)
    assertEquals("rtsp://operator:secretPassword@[2001:db8::1]:554/live", fullUri)
    assertEquals("rtsp://[2001:db8::1]:554/live", safeUri)
    assertEquals("rtsp://***:***@[2001:db8::1]:554/live", SecurityValidator.redactUriCredentials(fullUri))
    assertTrue(SecurityValidator.isPrivateOrLoopbackHost("192.168.10.22"))
    assertFalse(SecurityValidator.isPrivateOrLoopbackHost("8.8.8.8"))
    assertNull(SecurityValidator.validateCleartextEndpoint("http://192.168.1.50:8080/live"))
    assertNull(SecurityValidator.validateCleartextEndpoint("https://8.8.8.8/live"))
    assertNotNull(SecurityValidator.validateCleartextEndpoint("http://8.8.8.8/live"))
    assertNotNull(SecurityValidator.validateCameraInput("Zdalna HTTP", "8.8.8.8", 80, CameraProtocol.HTTP_MJPEG, ""))
    assertNull(SecurityValidator.validateCameraInput("Lokalna HTTP", "192.168.1.50", 8080, CameraProtocol.HTTP_MJPEG, ""))
    assertNotNull(SecurityValidator.validateCameraInput("Nieznany host", "192.168.1.50", 0, CameraProtocol.UNKNOWN, ""))
    assertEquals("", SecurityValidator.buildConnectionUri(cam.copy(protocol = CameraProtocol.UNKNOWN, port = 0), includeCredentials = false))
  }

  @Test
  fun `onvif xml parser extracts xaddrs scopes and rtsp stream uri`() {
    val probeXml = """
      <s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:d="http://schemas.xmlsoap.org/ws/2005/04/discovery">
        <s:Body>
          <d:ProbeMatches>
            <d:ProbeMatch>
              <d:Types>dn:NetworkVideoTransmitter</d:Types>
              <d:Scopes>onvif://www.onvif.org/manufacturer/Reolink onvif://www.onvif.org/hardware/RLC-810A</d:Scopes>
              <d:XAddrs>http://192.168.1.64:8000/onvif/device_service</d:XAddrs>
            </d:ProbeMatch>
          </d:ProbeMatches>
        </s:Body>
      </s:Envelope>
    """.trimIndent()

    val match = OnvifProtocolClient.parseWsDiscoveryResponse(probeXml, "192.168.1.64", 12L)
    assertNotNull(match)
    assertEquals("192.168.1.64", match!!.host)
    assertEquals(8000, match.port)
    assertEquals("Reolink", match.manufacturerHint)
    assertEquals("RLC-810A", match.modelHint)

    val profilesXml = """<trt:GetProfilesResponse xmlns:trt="http://www.onvif.org/ver10/media/wsdl"><trt:Profiles token="Profile_1"/></trt:GetProfilesResponse>"""
    assertEquals("Profile_1", OnvifProtocolClient.parseFirstProfileToken(profilesXml))

    val uriXml = """<trt:GetStreamUriResponse xmlns:trt="http://www.onvif.org/ver10/media/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema"><trt:MediaUri><tt:Uri>rtsp://192.168.1.64:554/h264Preview_01_main</tt:Uri></trt:MediaUri></trt:GetStreamUriResponse>"""
    assertEquals("rtsp://192.168.1.64:554/h264Preview_01_main", OnvifProtocolClient.parseTagText(uriXml, "Uri"))
  }

  @Test
  fun `schedule evaluator handles daytime and overnight windows`() {
    val nightSchedule = MonitoringSchedule(
      enabled = true,
      startHour = 22,
      startMinute = 0,
      endHour = 6,
      endMinute = 0,
      activeDays = setOf(1, 2, 3, 4, 5)
    )
    assertTrue(ScheduleEvaluator.isScheduleActiveAt(nightSchedule, 1, 23, 30))
    assertTrue(ScheduleEvaluator.isScheduleActiveAt(nightSchedule, 2, 5, 15))
    assertFalse(ScheduleEvaluator.isScheduleActiveAt(nightSchedule, 2, 12, 0))
    assertFalse(ScheduleEvaluator.isScheduleActiveAt(nightSchedule, 7, 23, 30))
  }

  @Test
  fun `config transfer omits passwords by default and encrypts with passphrase`() {
    val repo = ConfigTransferRepository()
    val cameras = listOf(
      CameraDevice(
        name = "Magazyn",
        category = CameraCategory.IP_LOCAL,
        protocol = CameraProtocol.RTSP,
        host = "192.168.1.20",
        port = 554,
        username = "admin",
        password = "SecretCameraPassword"
      )
    )

    val safeJson = repo.exportToJson(cameras, exportPassphrase = "")
    assertFalse(safeJson.contains("SecretCameraPassword"))
    val importedNoPass = repo.importFromJson(safeJson).getOrThrow()
    assertEquals("", importedNoPass.first().password)

    val encryptedJson = repo.exportToJson(cameras, exportPassphrase = "MojeHasloEksportu123")
    assertFalse(encryptedJson.contains("SecretCameraPassword"))
    val importedWithPass = repo.importFromJson(encryptedJson, "MojeHasloEksportu123").getOrThrow()
    assertEquals("SecretCameraPassword", importedWithPass.first().password)
    assertTrue(repo.importFromJson(encryptedJson, "ZleHaslo").isFailure)
  }
}
