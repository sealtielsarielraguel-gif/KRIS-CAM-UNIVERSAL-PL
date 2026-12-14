package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.KrisCamDatabase
import com.example.data.model.AppSettings
import com.example.data.model.CameraCategory
import com.example.data.model.CameraDevice
import com.example.data.model.CameraProtocol
import com.example.data.model.EventCategory
import com.example.data.repository.CameraRepository
import com.example.data.repository.EventLogRepository
import com.example.security.AesGcmInMemoryCipher
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.KrisCamTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun `read app name string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("KRIS CAM • KRZYSZTOF KAMIL BUDZISZEWSKI", appName)
  }

  @Test
  fun `room camera repository encrypts password at rest and logs events`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, KrisCamDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val cipher = AesGcmInMemoryCipher()
      val camRepo = CameraRepository(db.cameraDao(), cipher)
      val eventRepo = EventLogRepository(db.eventLogDao())

      val secretPass = "SuperTajneHaslo#2026"
      val id = camRepo.saveCamera(
        CameraDevice(
          name = "Kamera Brama",
          category = CameraCategory.IP_LOCAL,
          protocol = CameraProtocol.RTSP,
          host = "192.168.1.88",
          port = 554,
          username = "admin",
          password = secretPass
        )
      )

      val rawEntity = db.cameraDao().getById(id)!!
      assertTrue(rawEntity.encryptedPassword.isNotBlank())
      assertNotEquals(secretPass, rawEntity.encryptedPassword)

      val loaded = camRepo.getCamera(id)!!
      assertEquals(secretPass, loaded.password)

      eventRepo.log(
        cameraId = id,
        cameraName = loaded.name,
        category = EventCategory.CONNECTION,
        title = "Połączono z kamerą"
      )
      val logs = eventRepo.logsFlow.first()
      assertEquals(1, logs.size)
      assertEquals("Kamera Brama", logs.first().cameraName)
    } finally {
      db.close()
    }
  }

  @Test
  fun `dashboard screen renders Polish luxury Metatron UI`() {
    composeRule.setContent {
      KrisCamTheme {
        DashboardScreen(
          cameras = emptyList(),
          recentEvents = emptyList(),
          settings = AppSettings(),
          networkSummary = "Wi-Fi (Sieć lokalna) • IP: 192.168.1.10",
          onOpenDiscovery = {},
          onOpenAddCamera = {},
          onOpenMultiCam = {},
          onOpenDiagnostics = {},
          onOpenLiveCamera = {},
          onOpenSecurity = {}
        )
      }
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithText("KRIS CAM UNIVERSAL PL").assertIsDisplayed()
    composeRule.onNodeWithTag("quick_scan_btn").assertIsDisplayed()
    composeRule.onNodeWithTag("quick_add_btn").assertIsDisplayed()
  }
}
