package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettings
import com.example.data.model.CameraDevice
import com.example.data.model.ConnectionStatus
import com.example.security.SecurityValidator
import com.example.ui.components.CameraStreamSurface
import com.example.ui.components.EmptyMetatronState
import com.example.ui.components.MetatronLuxuryCard
import com.example.ui.components.PillTone
import com.example.ui.components.SectionHeaderBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.StreamControllerHandle
import com.example.ui.components.StreamTelemetry
import com.example.ui.theme.BasaltSurface
import com.example.ui.theme.EmeraldForest
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldLuxury
import com.example.ui.theme.MetatronGold
import com.example.ui.theme.MetatronGoldBright
import com.example.ui.theme.MetatronSilver
import com.example.ui.theme.MetatronSilverBright
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusError
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveViewScreen(
  cameras: List<CameraDevice>,
  selectedCameraId: Long?,
  settings: AppSettings,
  onSelectCamera: (Long) -> Unit,
  onUpdatePlaybackPrefs: (CameraDevice, Int?, Boolean?, Boolean?) -> Unit,
  onReportConnection: (CameraDevice, ConnectionStatus, Long?, String) -> Unit,
  onSnapshotCaptured: (CameraDevice, Bitmap) -> Unit,
  onVideoRecorded: (CameraDevice, File, Long) -> Unit,
  onShowMessage: (String) -> Unit,
  onOpenAddCamera: () -> Unit,
  modifier: Modifier = Modifier
) {
  val activeCamera = cameras.firstOrNull { it.id == selectedCameraId } ?: cameras.firstOrNull()
  var isFullscreen by remember { mutableStateOf(false) }
  var showTechInfo by remember { mutableStateOf(false) }
  var isRecording by remember { mutableStateOf(false) }
  var telemetry by remember { mutableStateOf(StreamTelemetry()) }
  val controllerHandle = remember(activeCamera?.id) { StreamControllerHandle() }

  if (isFullscreen) {
    BackHandler { isFullscreen = false }
  }

  if (activeCamera == null) {
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
      SectionHeaderBanner(
        title = "Podgląd na żywo",
        subtitle = "Strumień w czasie rzeczywistym, telemetria, zrzuty i kontrola jakości",
        icon = Icons.Rounded.LiveTv
      )
      Spacer(modifier = Modifier.height(16.dp))
      EmptyMetatronState(
        icon = Icons.Rounded.LiveTv,
        title = "Brak kamery do wyświetlenia",
        description = "Dodaj kamerę przewodową, Wi-Fi, IP lub zdalną, aby rozpocząć podgląd na żywo.",
        action = {
          Button(
            onClick = onOpenAddCamera,
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid)
          ) { Text("Dodaj kamerę") }
        }
      )
    }
    return
  }

  if (isFullscreen) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black)
    ) {
      CameraStreamSurface(
        camera = activeCamera,
        autoReconnectEnabled = activeCamera.autoReconnect && settings.autoReconnectEnabled,
        maxReconnectAttempts = settings.maxReconnectAttempts,
        preferSubStream = false,
        controllerHandle = controllerHandle,
        onTelemetryChanged = { telemetry = it },
        onStatusEvent = { st, lat, det -> onReportConnection(activeCamera, st, lat, det) },
        onSnapshotCaptured = { bmp -> onSnapshotCaptured(activeCamera, bmp) },
        onVideoRecorded = { file, dur -> onVideoRecorded(activeCamera, file, dur) },
        onRecordingStateChanged = { isRecording = it },
        modifier = Modifier.fillMaxSize()
      )

      Row(
        modifier = Modifier
          .align(Alignment.TopStart)
          .fillMaxWidth()
          .background(Color(0x88060A09))
          .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(activeCamera.name, style = MaterialTheme.typography.titleMedium, color = MetatronSilverBright)
          Text(
            text = buildTelemetryLine(telemetry),
            style = MaterialTheme.typography.labelSmall,
            color = EmeraldGlow
          )
        }
        Row {
          IconButton(onClick = { controllerHandle.captureSnapshot?.invoke() }) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = "Zrzut obrazu", tint = MetatronGoldBright)
          }
          IconButton(onClick = { isFullscreen = false }) {
            Icon(Icons.Rounded.FullscreenExit, contentDescription = "Zamknij pełny ekran", tint = MetatronSilverBright)
          }
        }
      }
    }
    return
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      SectionHeaderBanner(
        title = "Podgląd na żywo",
        subtitle = activeCamera.name,
        icon = Icons.Rounded.LiveTv
      )
    }

    if (cameras.size > 1) {
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(cameras, key = { it.id }) { cam ->
            FilterChip(
              selected = cam.id == activeCamera.id,
              onClick = { onSelectCamera(cam.id) },
              label = { Text(cam.name) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = EmeraldForest,
                selectedLabelColor = MetatronGoldBright
              )
            )
          }
        }
      }
    }

    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 9f)
          .clip(RoundedCornerShape(16.dp))
          .border(1.2.dp, MetatronGold.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
          .background(ObsidianVoid)
      ) {
        CameraStreamSurface(
          camera = activeCamera,
          autoReconnectEnabled = activeCamera.autoReconnect && settings.autoReconnectEnabled,
          maxReconnectAttempts = settings.maxReconnectAttempts,
          preferSubStream = false,
          controllerHandle = controllerHandle,
          onTelemetryChanged = { telemetry = it },
          onStatusEvent = { st, lat, det -> onReportConnection(activeCamera, st, lat, det) },
          onSnapshotCaptured = { bmp -> onSnapshotCaptured(activeCamera, bmp) },
          onVideoRecorded = { file, dur -> onVideoRecorded(activeCamera, file, dur) },
          onRecordingStateChanged = { isRecording = it },
          modifier = Modifier.fillMaxSize()
        )

        IconButton(
          onClick = { isFullscreen = true },
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(8.dp)
            .background(Color(0x99060A09), RoundedCornerShape(10.dp))
        ) {
          Icon(Icons.Rounded.Fullscreen, contentDescription = "Pełny ekran", tint = MetatronGoldBright)
        }
      }
    }

    item {
      MetatronLuxuryCard {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          StatusPill(
            text = telemetry.statusLabel,
            tone = if (telemetry.isPlaying) PillTone.ONLINE else if (telemetry.errorDetail != null) PillTone.ERROR else PillTone.GOLD
          )
          Text(
            text = buildTelemetryLine(telemetry),
            style = MaterialTheme.typography.labelMedium,
            color = MetatronGoldBright
          )
        }
        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          LiveControlButton(
            icon = Icons.Rounded.CameraAlt,
            label = "Zrzut",
            tag = "live_snapshot_btn",
            onClick = {
              val fn = controllerHandle.captureSnapshot
              if (fn != null && telemetry.isPlaying) {
                fn()
              } else {
                onShowMessage("Poczekaj na aktywny obraz wideo przed wykonaniem zrzutu.")
              }
            }
          )
          LiveControlButton(
            icon = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
            label = if (isRecording) "Stop" else "Nagraj",
            tint = if (isRecording) StatusError else MetatronGoldBright,
            tag = "live_record_btn",
            onClick = {
              val recFn = controllerHandle.toggleRecording
              if (recFn != null && telemetry.isRecordingSupported) {
                recFn()
              } else {
                onShowMessage(
                  "Bezpośredni zapis MP4 wspierany jest dla kamer USB Camera2. Dla strumieni sieciowych RTSP/MJPEG użyj funkcji Zrzut obrazu."
                )
              }
            }
          )
          LiveControlButton(
            icon = Icons.Rounded.RotateRight,
            label = "Obrót ${activeCamera.rotationDegrees}°",
            tag = "live_rotate_btn",
            onClick = {
              val nextRot = (activeCamera.rotationDegrees + 90) % 360
              onUpdatePlaybackPrefs(activeCamera, nextRot, null, null)
            }
          )
          LiveControlButton(
            icon = if (activeCamera.audioEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
            label = if (activeCamera.audioEnabled) "Dźwięk" else "Wycisz.",
            tag = "live_audio_btn",
            onClick = {
              onUpdatePlaybackPrefs(activeCamera, null, !activeCamera.audioEnabled, null)
            }
          )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedButton(
            onClick = { onUpdatePlaybackPrefs(activeCamera, null, null, !activeCamera.useSubStream) },
            modifier = Modifier.weight(1f)
          ) {
            Icon(Icons.Rounded.Hd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(if (activeCamera.useSubStream) "Jakość: Podrzędna" else "Jakość: Główna")
          }
          OutlinedButton(
            onClick = { controllerHandle.reconnect?.invoke() },
            modifier = Modifier.weight(1f)
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Odśwież")
          }
          IconButton(onClick = { showTechInfo = true }) {
            Icon(Icons.Rounded.Info, contentDescription = "Informacje techniczne", tint = MetatronGoldBright)
          }
        }
      }
    }
  }

  if (showTechInfo) {
    ModalBottomSheet(
      onDismissRequest = { showTechInfo = false },
      containerColor = BasaltSurface
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text("Informacje techniczne o kamerze", style = MaterialTheme.typography.titleLarge, color = MetatronGoldBright)
        TechInfoRow("Nazwa", activeCamera.name)
        TechInfoRow("Kategoria", activeCamera.category.labelPl)
        TechInfoRow("Protokół", activeCamera.protocol.labelPl)
        TechInfoRow("Adres (zamaskowany)", SecurityValidator.buildConnectionUri(activeCamera, includeCredentials = false))
        TechInfoRow("Transport RTSP", activeCamera.rtspTransport.labelPl)
        TechInfoRow("Producent / Model", "${activeCamera.manufacturer.ifBlank { "-" }} / ${activeCamera.model.ifBlank { "-" }}")
        TechInfoRow("Rozdzielczość / FPS", "${telemetry.resolutionLabel.ifBlank { "Wykrywanie..." }} • ${telemetry.fps?.let { String.format(Locale.US, "%.1f", it) } ?: "-"} kl./s")
        TechInfoRow("Opóźnienie", telemetry.latencyMs?.let { "$it ms" } ?: "-")
        TechInfoRow("Przypięcie TLS SHA-256", activeCamera.pinnedTlsSha256.ifBlank { "Brak (domyślne zaufanie systemu)" })
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun LiveControlButton(
  icon: ImageVector,
  label: String,
  tag: String,
  tint: Color = EmeraldGlow,
  onClick: () -> Unit
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 6.dp)
      .testTag(tag)
  ) {
    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
    Spacer(modifier = Modifier.height(4.dp))
    Text(label, style = MaterialTheme.typography.labelSmall, color = MetatronSilverBright)
  }
}

@Composable
private fun TechInfoRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.width(12.dp))
    Text(value, style = MaterialTheme.typography.labelMedium, color = MetatronSilverBright, maxLines = 2, overflow = TextOverflow.Ellipsis)
  }
}

private fun buildTelemetryLine(t: StreamTelemetry): String {
  val parts = mutableListOf<String>()
  t.latencyMs?.let { parts.add("${it} ms") }
  t.fps?.let { parts.add(String.format(Locale.US, "%.1f FPS", it)) }
  if (t.resolutionLabel.isNotBlank()) parts.add(t.resolutionLabel)
  return parts.joinToString(" • ").ifBlank { "Oczekiwanie na dane" }
}

@Composable
fun MultiCameraScreen(
  cameras: List<CameraDevice>,
  slotCameraIds: List<Long?>,
  settings: AppSettings,
  onAssignSlot: (Int, Long?) -> Unit,
  onAutofillSlots: () -> Unit,
  onOpenSingleLive: (Long) -> Unit,
  onReportConnection: (CameraDevice, ConnectionStatus, Long?, String) -> Unit,
  onSnapshotCaptured: (CameraDevice, Bitmap) -> Unit,
  modifier: Modifier = Modifier
) {
  var pickingSlot by remember { mutableIntStateOf(-1) }
  var audioSlot by remember { mutableIntStateOf(0) }
  var layoutMode by remember { mutableStateOf("2x2") } // 2x2 lub 1+3

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      SectionHeaderBanner(
        title = "Monitoring wielokamerowy",
        subtitle = "Równoległy podgląd wielu kamer z automatycznym odzyskiwaniem strumieni",
        icon = Icons.Rounded.GridView
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        FilterChip(
          selected = layoutMode == "2x2",
          onClick = { layoutMode = "2x2" },
          label = { Text("Siatka 2×2") },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldForest, selectedLabelColor = MetatronGoldBright)
        )
        FilterChip(
          selected = layoutMode == "1+3",
          onClick = { layoutMode = "1+3" },
          label = { Text("Główna + 3") },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldForest, selectedLabelColor = MetatronGoldBright)
        )
        Spacer(modifier = Modifier.weight(1f))
        OutlinedButton(onClick = onAutofillSlots) {
          Icon(Icons.Rounded.AutoAwesomeMosaic, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Auto")
        }
      }
    }

    if (cameras.isEmpty()) {
      item {
        EmptyMetatronState(
          icon = Icons.Rounded.GridView,
          title = "Brak kamer do wyświetlenia w siatce",
          description = "Dodaj co najmniej jedną kamerę, aby przypisać ją do kanału w widoku wielokamerowym."
        )
      }
    } else if (layoutMode == "1+3") {
      item {
        GridCameraTile(
          slotIndex = 0,
          camera = cameras.firstOrNull { it.id == slotCameraIds.getOrNull(0) },
          isAudioActive = audioSlot == 0,
          settings = settings,
          onSelectSlot = { pickingSlot = 0 },
          onToggleAudio = { audioSlot = 0 },
          onExpand = { id -> onOpenSingleLive(id) },
          onReportConnection = onReportConnection,
          onSnapshotCaptured = onSnapshotCaptured,
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
        )
      }
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          (1..3).forEach { idx ->
            GridCameraTile(
              slotIndex = idx,
              camera = cameras.firstOrNull { it.id == slotCameraIds.getOrNull(idx) },
              isAudioActive = audioSlot == idx,
              settings = settings,
              onSelectSlot = { pickingSlot = idx },
              onToggleAudio = { audioSlot = idx },
              onExpand = { id -> onOpenSingleLive(id) },
              onReportConnection = onReportConnection,
              onSnapshotCaptured = onSnapshotCaptured,
              modifier = Modifier
                .weight(1f)
                .aspectRatio(4f / 3f)
            )
          }
        }
      }
    } else {
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          (0..1).forEach { idx ->
            GridCameraTile(
              slotIndex = idx,
              camera = cameras.firstOrNull { it.id == slotCameraIds.getOrNull(idx) },
              isAudioActive = audioSlot == idx,
              settings = settings,
              onSelectSlot = { pickingSlot = idx },
              onToggleAudio = { audioSlot = idx },
              onExpand = { id -> onOpenSingleLive(id) },
              onReportConnection = onReportConnection,
              onSnapshotCaptured = onSnapshotCaptured,
              modifier = Modifier
                .weight(1f)
                .aspectRatio(4f / 3f)
            )
          }
        }
      }
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          (2..3).forEach { idx ->
            GridCameraTile(
              slotIndex = idx,
              camera = cameras.firstOrNull { it.id == slotCameraIds.getOrNull(idx) },
              isAudioActive = audioSlot == idx,
              settings = settings,
              onSelectSlot = { pickingSlot = idx },
              onToggleAudio = { audioSlot = idx },
              onExpand = { id -> onOpenSingleLive(id) },
              onReportConnection = onReportConnection,
              onSnapshotCaptured = onSnapshotCaptured,
              modifier = Modifier
                .weight(1f)
                .aspectRatio(4f / 3f)
            )
          }
        }
      }
    }
  }

  if (pickingSlot in 0..3) {
    AlertDialog(
      onDismissRequest = { pickingSlot = -1 },
      containerColor = BasaltSurface,
      title = { Text("Wybierz kamerę dla kanału ${pickingSlot + 1}", color = MetatronGoldBright) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          cameras.forEach { cam ->
            OutlinedButton(
              onClick = {
                onAssignSlot(pickingSlot, cam.id)
                pickingSlot = -1
              },
              modifier = Modifier.fillMaxWidth()
            ) {
              Text("${cam.name} (${cam.protocol.name})")
            }
          }
          TextButton(
            onClick = {
              onAssignSlot(pickingSlot, null)
              pickingSlot = -1
            },
            modifier = Modifier.fillMaxWidth()
          ) {
            Text("Wyczyść kanał", color = StatusError)
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { pickingSlot = -1 }) { Text("Zamknij") }
      }
    )
  }
}

@Composable
private fun GridCameraTile(
  slotIndex: Int,
  camera: CameraDevice?,
  isAudioActive: Boolean,
  settings: AppSettings,
  onSelectSlot: () -> Unit,
  onToggleAudio: () -> Unit,
  onExpand: (Long) -> Unit,
  onReportConnection: (CameraDevice, ConnectionStatus, Long?, String) -> Unit,
  onSnapshotCaptured: (CameraDevice, Bitmap) -> Unit,
  modifier: Modifier = Modifier
) {
  var telemetry by remember { mutableStateOf(StreamTelemetry()) }
  val handle = remember(camera?.id) { StreamControllerHandle() }

  Box(
    modifier = modifier
      .clip(RoundedCornerShape(14.dp))
      .border(1.dp, if (camera != null) MetatronGold.copy(alpha = 0.55f) else MetatronSilver.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
      .background(ObsidianVoid)
  ) {
    if (camera == null) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .clickable(onClick = onSelectSlot)
          .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "Przypisz kamerę", tint = MetatronGoldBright, modifier = Modifier.size(28.dp))
        Text("Kanał ${slotIndex + 1}", style = MaterialTheme.typography.labelMedium, color = MetatronSilver)
      }
    } else {
      val effectiveCam = camera.copy(audioEnabled = isAudioActive && camera.audioEnabled)
      CameraStreamSurface(
        camera = effectiveCam,
        autoReconnectEnabled = camera.autoReconnect && settings.autoReconnectEnabled,
        maxReconnectAttempts = settings.maxReconnectAttempts,
        preferSubStream = settings.preferSubStreamInGrid,
        controllerHandle = handle,
        onTelemetryChanged = { telemetry = it },
        onStatusEvent = { st, lat, det -> onReportConnection(camera, st, lat, det) },
        onSnapshotCaptured = { bmp -> onSnapshotCaptured(camera, bmp) },
        onVideoRecorded = { _, _ -> },
        modifier = Modifier.fillMaxSize()
      )

      Row(
        modifier = Modifier
          .align(Alignment.TopStart)
          .fillMaxWidth()
          .background(Color(0x99060A09))
          .padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = camera.name,
          style = MaterialTheme.typography.labelSmall,
          color = MetatronSilverBright,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
        Row {
          IconButton(onClick = onToggleAudio, modifier = Modifier.size(26.dp)) {
            Icon(
              imageVector = if (isAudioActive) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
              contentDescription = "Dźwięk kanału",
              tint = if (isAudioActive) EmeraldGlow else MetatronSilver,
              modifier = Modifier.size(16.dp)
            )
          }
          IconButton(onClick = onSelectSlot, modifier = Modifier.size(26.dp)) {
            Icon(Icons.Rounded.SwapHoriz, contentDescription = "Zmień kamerę", tint = MetatronGoldBright, modifier = Modifier.size(16.dp))
          }
          IconButton(onClick = { onExpand(camera.id) }, modifier = Modifier.size(26.dp)) {
            Icon(Icons.Rounded.Fullscreen, contentDescription = "Powiększ", tint = MetatronSilverBright, modifier = Modifier.size(16.dp))
          }
        }
      }

      telemetry.latencyMs?.let { lat ->
        Text(
          text = "$lat ms",
          style = MaterialTheme.typography.labelSmall,
          color = EmeraldGlow,
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(6.dp)
            .background(Color(0xAA060A09), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
        )
      }
    }
  }
}
