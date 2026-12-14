package com.example.ui.screens

import android.content.Intent
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.model.CameraCategory
import com.example.data.model.CameraDevice
import com.example.data.model.CameraProtocol
import com.example.data.model.DiagnosticReport
import com.example.data.model.EventCategory
import com.example.data.model.EventSeverity
import com.example.data.model.RecordingMediaType
import com.example.data.repository.EventLogItem
import com.example.data.repository.RecordingItem
import com.example.ui.components.EmptyMetatronState
import com.example.ui.components.GoldSilverDivider
import com.example.ui.components.MetatronLuxuryCard
import com.example.ui.components.PillTone
import com.example.ui.components.SectionHeaderBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.BasaltSurface
import com.example.ui.theme.EmeraldForest
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldLuxury
import com.example.ui.theme.MetatronGoldBright
import com.example.ui.theme.MetatronSilver
import com.example.ui.theme.MetatronSilverBright
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusWarning
import java.io.File

@Composable
fun RecordingsScreen(
  recordings: List<RecordingItem>,
  onDeleteRecording: (RecordingItem) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  var filterType by remember { mutableStateOf<RecordingMediaType?>(null) }
  var previewRecording by remember { mutableStateOf<RecordingItem?>(null) }

  val filtered = remember(recordings, filterType) {
    if (filterType == null) recordings else recordings.filter { it.mediaType == filterType }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      SectionHeaderBanner(
        title = "Nagrania i zrzuty",
        subtitle = "Lokalne archiwum zrzutów obrazu oraz zarejestrowanych klipów (${recordings.size})",
        icon = Icons.Rounded.VideoLibrary
      )
    }

    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = filterType == null,
          onClick = { filterType = null },
          label = { Text("Wszystkie") },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldForest, selectedLabelColor = MetatronGoldBright)
        )
        FilterChip(
          selected = filterType == RecordingMediaType.SNAPSHOT,
          onClick = { filterType = RecordingMediaType.SNAPSHOT },
          label = { Text("Zrzuty") },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldForest, selectedLabelColor = MetatronGoldBright)
        )
        FilterChip(
          selected = filterType == RecordingMediaType.VIDEO,
          onClick = { filterType = RecordingMediaType.VIDEO },
          label = { Text("Nagrania") },
          colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldForest, selectedLabelColor = MetatronGoldBright)
        )
      }
    }

    if (filtered.isEmpty()) {
      item {
        EmptyMetatronState(
          icon = Icons.Rounded.VideoLibrary,
          title = "Brak zapisanych materiałów",
          description = "Wykonaj zrzut obrazu lub uruchom nagrywanie podczas podglądu kamery na żywo."
        )
      }
    } else {
      items(filtered, key = { it.id }) { item ->
        MetatronLuxuryCard(onClick = { previewRecording = item }) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            if (item.mediaType == RecordingMediaType.SNAPSHOT) {
              AsyncImage(
                model = File(item.filePath),
                contentDescription = item.fileName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(72.dp)
                  .clip(RoundedCornerShape(10.dp))
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.PlayCircle,
                contentDescription = item.fileName,
                tint = MetatronGoldBright,
                modifier = Modifier.size(52.dp)
              )
            }

            Column(modifier = Modifier.weight(1f)) {
              Text(item.fileName, style = MaterialTheme.typography.titleMedium, color = MetatronSilverBright)
              Text("${item.cameraName} • ${item.mediaType.labelPl}", style = MaterialTheme.typography.bodyMedium, color = EmeraldGlow)
              Text(
                text = "${formatFullDateTime(item.createdAt)} • ${(item.sizeBytes / 1024).coerceAtLeast(1)} KB",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            Column {
              IconButton(onClick = {
                val file = File(item.filePath)
                if (file.exists()) {
                  val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                  val mime = if (item.mediaType == RecordingMediaType.SNAPSHOT) "image/png" else "video/mp4"
                  val intent = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                  }
                  context.startActivity(Intent.createChooser(intent, "Udostępnij plik z KRIS CAM"))
                }
              }) {
                Icon(Icons.Rounded.Share, contentDescription = "Udostępnij", tint = MetatronGoldBright)
              }
              IconButton(onClick = { onDeleteRecording(item) }) {
                Icon(Icons.Rounded.Delete, contentDescription = "Usuń", tint = StatusError)
              }
            }
          }
        }
      }
    }
  }

  previewRecording?.let { item ->
    AlertDialog(
      onDismissRequest = { previewRecording = null },
      containerColor = BasaltSurface,
      title = { Text(item.fileName, color = MetatronGoldBright) },
      text = {
        if (item.mediaType == RecordingMediaType.SNAPSHOT) {
          AsyncImage(
            model = File(item.filePath),
            contentDescription = item.fileName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxWidth()
              .aspectRatio(16f / 9f)
              .clip(RoundedCornerShape(12.dp))
          )
        } else {
          val player = remember(item.filePath) {
            ExoPlayer.Builder(context).build().apply {
              setMediaItem(MediaItem.fromUri(File(item.filePath).toURI().toString()))
              prepare()
              playWhenReady = true
            }
          }
          DisposableEffect(player) {
            onDispose { player.release() }
          }
          AndroidView(
            factory = { ctx ->
              PlayerView(ctx).apply {
                this.player = player
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 480)
              }
            },
            modifier = Modifier
              .fillMaxWidth()
              .height(220.dp)
          )
        }
      },
      confirmButton = {
        TextButton(onClick = { previewRecording = null }) { Text("Zamknij") }
      }
    )
  }
}

@Composable
fun EventHistoryScreen(
  events: List<EventLogItem>,
  onClearLogs: () -> Unit,
  modifier: Modifier = Modifier
) {
  var selectedCategory by remember { mutableStateOf<EventCategory?>(null) }
  var showClearConfirm by remember { mutableStateOf(false) }

  val filtered = remember(events, selectedCategory) {
    if (selectedCategory == null) events else events.filter { it.category == selectedCategory }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    item {
      SectionHeaderBanner(
        title = "Historia zdarzeń",
        subtitle = "Dziennik połączeń, rozłączeń, skanowania i zdarzeń bezpieczeństwa",
        icon = Icons.Rounded.History
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        LazyRow(
          modifier = Modifier.weight(1f),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          item {
            FilterChip(
              selected = selectedCategory == null,
              onClick = { selectedCategory = null },
              label = { Text("Wszystkie") },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldForest, selectedLabelColor = MetatronGoldBright)
            )
          }
          items(EventCategory.entries) { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
              label = { Text(cat.labelPl) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldForest, selectedLabelColor = MetatronGoldBright)
            )
          }
        }
        if (events.isNotEmpty()) {
          IconButton(onClick = { showClearConfirm = true }) {
            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Wyczyść historię", tint = StatusError)
          }
        }
      }
    }

    if (filtered.isEmpty()) {
      item {
        EmptyMetatronState(
          icon = Icons.Rounded.History,
          title = "Brak zdarzeń w tej kategorii",
          description = "Zdarzenia połączeń, diagnostyki oraz skarbca bezpieczeństwa są rejestrowane automatycznie."
        )
      }
    } else {
      items(filtered, key = { it.id }) { ev ->
        MetatronLuxuryCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            StatusPill(
              text = ev.category.labelPl,
              tone = when (ev.severity) {
                EventSeverity.INFO -> PillTone.ONLINE
                EventSeverity.WARNING -> PillTone.WARNING
                EventSeverity.ERROR -> PillTone.ERROR
              }
            )
            Text(formatFullDateTime(ev.timestamp), style = MaterialTheme.typography.labelSmall, color = MetatronGoldBright)
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text("${ev.cameraName}: ${ev.title}", style = MaterialTheme.typography.titleMedium, color = MetatronSilverBright)
          if (ev.details.isNotBlank()) {
            Text(ev.details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      containerColor = BasaltSurface,
      title = { Text("Wyczyścić historię zdarzeń?", color = MetatronSilverBright) },
      text = { Text("Wszystkie wpisy dziennika zdarzeń zostaną usunięte z lokalnej bazy Room.") },
      confirmButton = {
        Button(
          onClick = {
            onClearLogs()
            showClearConfirm = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = StatusError)
        ) { Text("Wyczyść") }
      },
      dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Anuluj") } }
    )
  }
}

@Composable
fun DiagnosticsScreen(
  cameras: List<CameraDevice>,
  report: DiagnosticReport?,
  isRunning: Boolean,
  onRunCameraDiagnostics: (CameraDevice) -> Unit,
  modifier: Modifier = Modifier
) {
  var quickHost by remember { mutableStateOf("") }
  var quickPort by remember { mutableStateOf("554") }
  var quickProto by remember { mutableStateOf(CameraProtocol.RTSP) }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      SectionHeaderBanner(
        title = "Diagnostyka połączeń",
        subtitle = "Analiza DNS/DDNS, IPv4/IPv6, RTT TCP, certyfikatów TLS oraz RTSP/USB",
        icon = Icons.Rounded.MonitorHeart
      )
    }

    if (cameras.isNotEmpty()) {
      item {
        MetatronLuxuryCard {
          Text("Wybierz zapisaną kamerę do testu", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
          Spacer(modifier = Modifier.height(8.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(cameras, key = { it.id }) { cam ->
              OutlinedButton(
                onClick = { onRunCameraDiagnostics(cam) },
                enabled = !isRunning
              ) {
                Text(cam.name)
              }
            }
          }
        }
      }
    }

    item {
      MetatronLuxuryCard {
        Text("Szybka sonda ręczna (IP / DDNS / HTTPS / RTSP)", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = quickHost,
            onValueChange = { quickHost = it },
            label = { Text("Host / IP") },
            placeholder = { Text("192.168.1.50 lub moja.ddns.net") },
            singleLine = true,
            modifier = Modifier
              .weight(2f)
              .testTag("diag_host_input")
          )
          OutlinedTextField(
            value = quickPort,
            onValueChange = { quickPort = it.filter { ch -> ch.isDigit() } },
            label = { Text("Port") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(listOf(CameraProtocol.RTSP, CameraProtocol.HTTPS_STREAM, CameraProtocol.HTTP_MJPEG, CameraProtocol.ONVIF)) { proto ->
            FilterChip(
              selected = quickProto == proto,
              onClick = {
                quickProto = proto
                quickPort = proto.defaultPort.toString()
              },
              label = { Text(proto.name) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldForest, selectedLabelColor = MetatronGoldBright)
            )
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Button(
          onClick = {
            if (quickHost.isNotBlank()) {
              val probeCam = CameraDevice(
                name = "Sonda: $quickHost",
                category = CameraCategory.REMOTE_INTERNET,
                protocol = quickProto,
                host = quickHost.trim(),
                port = quickPort.toIntOrNull() ?: quickProto.defaultPort
              )
              onRunCameraDiagnostics(probeCam)
            }
          },
          enabled = !isRunning && quickHost.isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("run_manual_diag_btn")
        ) {
          if (isRunning) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianVoid)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Diagnozowanie...")
          } else {
            Text("Uruchom pełną diagnostykę")
          }
        }
      }
    }

    if (report != null) {
      item {
        MetatronLuxuryCard(highlighted = report.overallHealthy) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(report.targetLabel, style = MaterialTheme.typography.titleLarge, color = MetatronSilverBright)
              Text(report.redactedUri, style = MaterialTheme.typography.labelSmall, color = MetatronSilver)
            }
            StatusPill(
              text = if (report.overallHealthy) "SPRAWNE" else "BŁĄD / OSTRZEŻENIE",
              tone = if (report.overallHealthy) PillTone.ONLINE else PillTone.ERROR
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Sieć: ${report.networkTypeLabel}" + if (report.isVpnActive) " (VPN aktywny)" else "",
            style = MaterialTheme.typography.labelMedium,
            color = MetatronGoldBright
          )

          Spacer(modifier = Modifier.height(10.dp))
          GoldSilverDivider()
          Spacer(modifier = Modifier.height(8.dp))

          report.steps.forEach { step ->
            Row(
              modifier = Modifier.padding(vertical = 4.dp),
              verticalAlignment = Alignment.Top
            ) {
              Icon(
                imageVector = when {
                  step.passed -> Icons.Rounded.CheckCircle
                  step.warning -> Icons.Rounded.WarningAmber
                  else -> Icons.Rounded.ErrorOutline
                },
                contentDescription = null,
                tint = when {
                  step.passed -> StatusOnline
                  step.warning -> StatusWarning
                  else -> StatusError
                },
                modifier = Modifier.size(20.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text(step.title, style = MaterialTheme.typography.titleMedium, color = MetatronSilverBright)
                Text(step.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }

          report.tlsCertificate?.let { cert ->
            Spacer(modifier = Modifier.height(10.dp))
            GoldSilverDivider()
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MetatronGoldBright, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Szczegóły certyfikatu TLS / X.509", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("Podmiot: ${cert.subject}", style = MaterialTheme.typography.labelSmall, color = MetatronSilver)
            Text("Wystawca: ${cert.issuer}", style = MaterialTheme.typography.labelSmall, color = MetatronSilver)
            Text("Ważność: ${cert.validFrom} — ${cert.validUntil}", style = MaterialTheme.typography.labelSmall, color = MetatronSilver)
            Text("Odcisk SHA-256: ${cert.sha256Fingerprint}", style = MaterialTheme.typography.labelSmall, color = EmeraldGlow)
          }

          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Rekomendacja: ${report.recommendationPl}",
            style = MaterialTheme.typography.bodyMedium,
            color = EmeraldGlow
          )
        }
      }
    }
  }
}
