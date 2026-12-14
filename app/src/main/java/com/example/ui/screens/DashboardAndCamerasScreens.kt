package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppSettings
import com.example.data.model.CameraCategory
import com.example.data.model.CameraDevice
import com.example.data.model.ConnectionStatus
import com.example.data.repository.EventLogItem
import com.example.domain.streaming.ScheduleEvaluator
import com.example.security.SecurityValidator
import com.example.ui.components.EmptyMetatronState
import com.example.ui.components.GoldSilverDivider
import com.example.ui.components.MetatronLuxuryCard
import com.example.ui.components.MetatronSealBadge
import com.example.ui.components.PillTone
import com.example.ui.components.SectionHeaderBanner
import com.example.ui.components.StatusPill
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
  cameras: List<CameraDevice>,
  recentEvents: List<EventLogItem>,
  settings: AppSettings,
  networkSummary: String,
  onOpenDiscovery: () -> Unit,
  onOpenAddCamera: () -> Unit,
  onOpenMultiCam: () -> Unit,
  onOpenDiagnostics: () -> Unit,
  onOpenLiveCamera: (Long) -> Unit,
  onOpenSecurity: () -> Unit,
  modifier: Modifier = Modifier
) {
  val onlineCount = cameras.count { it.status == ConnectionStatus.ONLINE }
  val favoriteCameras = cameras.filter { it.isFavorite }
  val scheduleActive = ScheduleEvaluator.isCurrentlyActive(settings.schedule)

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(176.dp)
          .clip(RoundedCornerShape(20.dp))
          .border(
            1.2.dp,
            Brush.linearGradient(listOf(MetatronGoldBright, EmeraldLuxury, MetatronSilver)),
            RoundedCornerShape(20.dp)
          )
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_metatron_banner_1796926415273),
          contentDescription = "Tło centrum monitoringu KRIS CAM UNIVERSAL PL",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                listOf(Color(0xAA060A09), Color(0x6606140F), Color(0xEE060A09))
              )
            )
            .padding(16.dp)
        ) {
          Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                MetatronSealBadge(size = 42.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                  Text(
                    text = "KRIS CAM UNIVERSAL PL",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MetatronGoldBright
                  )
                  Text(
                    text = "CENTRUM MONITORINGU • METATRON LUXURY",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldGlow
                  )
                }
              }
              StatusPill(
                text = if (settings.isLockEnabled) "OCHRONA PIN/BIO" else "OTWARTA SESJA",
                tone = if (settings.isLockEnabled) PillTone.ONLINE else PillTone.GOLD
              )
            }

            Column {
              Text(
                text = networkSummary.ifBlank { "Gotowy do pracy w sieci lokalnej i zdalnej" },
                style = MaterialTheme.typography.labelMedium,
                color = MetatronSilverBright,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Spacer(modifier = Modifier.height(6.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(
                  text = "Kamery: ${cameras.size}",
                  tone = PillTone.GOLD
                )
                StatusPill(
                  text = "Online: $onlineCount",
                  tone = if (onlineCount > 0) PillTone.ONLINE else PillTone.NEUTRAL
                )
                StatusPill(
                  text = if (scheduleActive) "Harmonogram AKTYWNY" else if (settings.schedule.enabled) "Harmonogram czeka" else "Tryb ręczny",
                  tone = if (scheduleActive) PillTone.ONLINE else PillTone.NEUTRAL
                )
              }
            }
          }
        }
      }
    }

    item {
      Text(
        text = "Szybkie działania operatora",
        style = MaterialTheme.typography.titleMedium,
        color = MetatronGoldBright
      )
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        QuickActionTile(
          icon = Icons.Rounded.Radar,
          label = "Skanuj sieć",
          tag = "quick_scan_btn",
          onClick = onOpenDiscovery,
          modifier = Modifier.weight(1f)
        )
        QuickActionTile(
          icon = Icons.Rounded.AddCircle,
          label = "Dodaj kamerę",
          tag = "quick_add_btn",
          onClick = onOpenAddCamera,
          modifier = Modifier.weight(1f)
        )
      }
      Spacer(modifier = Modifier.height(10.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        QuickActionTile(
          icon = Icons.Rounded.GridView,
          label = "Widok 2×2",
          tag = "quick_multicam_btn",
          onClick = onOpenMultiCam,
          modifier = Modifier.weight(1f)
        )
        QuickActionTile(
          icon = Icons.Rounded.MonitorHeart,
          label = "Diagnostyka",
          tag = "quick_diag_btn",
          onClick = onOpenDiagnostics,
          modifier = Modifier.weight(1f)
        )
      }
    }

    item {
      GoldSilverDivider()
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Ulubione kamery",
          style = MaterialTheme.typography.titleMedium,
          color = MetatronSilverBright
        )
        TextButton(onClick = onOpenSecurity) {
          Icon(Icons.Rounded.Security, contentDescription = null, tint = EmeraldGlow, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Skarbiec Keystore", color = EmeraldGlow)
        }
      }
    }

    if (favoriteCameras.isEmpty()) {
      item {
        EmptyMetatronState(
          icon = Icons.Rounded.Videocam,
          title = if (cameras.isEmpty()) "Brak skonfigurowanych kamer" else "Brak ulubionych kamer",
          description = if (cameras.isEmpty()) {
            "Uruchom automatyczne wyszukiwanie urządzeń LAN/ONVIF/USB albo dodaj kamerę ręcznie."
          } else {
            "Oznacz kamerę gwiazdką w zakładce Moje kamery, aby przypiąć ją do Pulpitu głównego."
          },
          action = {
            Button(
              onClick = if (cameras.isEmpty()) onOpenDiscovery else onOpenAddCamera,
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury),
              modifier = Modifier.testTag("dashboard_empty_action")
            ) {
              Text(if (cameras.isEmpty()) "Wyszukaj kamery" else "Dodaj nową kamerę")
            }
          }
        )
      }
    } else {
      items(favoriteCameras, key = { it.id }) { cam ->
        MetatronLuxuryCard(
          highlighted = cam.status == ConnectionStatus.ONLINE,
          onClick = { onOpenLiveCamera(cam.id) }
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                imageVector = categoryIcon(cam.category),
                contentDescription = cam.category.labelPl,
                tint = MetatronGoldBright,
                modifier = Modifier.size(26.dp)
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(cam.name, style = MaterialTheme.typography.titleMedium, color = MetatronSilverBright)
                Text(
                  text = "${cam.protocol.name} • ${SecurityValidator.buildConnectionUri(cam, includeCredentials = false)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
              text = cam.status.labelPl,
              tone = statusToTone(cam.status)
            )
          }
        }
      }
    }

    item {
      Text(
        text = "Ostatnie zdarzenia systemu",
        style = MaterialTheme.typography.titleMedium,
        color = MetatronSilverBright
      )
    }

    if (recentEvents.isEmpty()) {
      item {
        MetatronLuxuryCard {
          Text(
            text = "Brak zarejestrowanych zdarzeń. Wszystkie operacje sieciowe i diagnostyczne pojawią się tutaj.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    } else {
      items(recentEvents.take(5), key = { it.id }) { ev ->
        MetatronLuxuryCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(ev.title, style = MaterialTheme.typography.titleMedium, color = MetatronSilverBright)
              if (ev.details.isNotBlank()) {
                Text(
                  text = ev.details,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = formatShortTime(ev.timestamp),
              style = MaterialTheme.typography.labelSmall,
              color = MetatronGoldBright
            )
          }
        }
      }
    }
  }
}

@Composable
private fun QuickActionTile(
  icon: ImageVector,
  label: String,
  tag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  MetatronLuxuryCard(
    onClick = onClick,
    modifier = modifier.testTag(tag)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(CircleShape)
          .background(EmeraldForest.copy(alpha = 0.65f))
          .border(1.dp, MetatronGold.copy(alpha = 0.65f), CircleShape),
        contentAlignment = Alignment.Center
      ) {
        Icon(icon, contentDescription = label, tint = EmeraldGlow, modifier = Modifier.size(20.dp))
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MetatronSilverBright,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
fun MyCamerasScreen(
  cameras: List<CameraDevice>,
  onAddCamera: () -> Unit,
  onOpenDiscovery: () -> Unit,
  onOpenLive: (Long) -> Unit,
  onEditCamera: (CameraDevice) -> Unit,
  onDeleteCamera: (CameraDevice) -> Unit,
  onToggleFavorite: (CameraDevice) -> Unit,
  onRunDiagnostics: (CameraDevice) -> Unit,
  modifier: Modifier = Modifier
) {
  var selectedCategory by remember { mutableStateOf<CameraCategory?>(null) }
  var searchQuery by remember { mutableStateOf("") }
  var cameraToDelete by remember { mutableStateOf<CameraDevice?>(null) }

  val filtered = remember(cameras, selectedCategory, searchQuery) {
    cameras.filter { cam ->
      val catOk = selectedCategory == null || cam.category == selectedCategory
      val q = searchQuery.trim().lowercase()
      val queryOk = q.isEmpty() ||
        cam.name.lowercase().contains(q) ||
        cam.host.lowercase().contains(q) ||
        cam.manufacturer.lowercase().contains(q) ||
        cam.model.lowercase().contains(q)
      catOk && queryOk
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      item {
        SectionHeaderBanner(
          title = "Moje kamery",
          subtitle = "Zapisane kamery przewodowe, bezprzewodowe, IP oraz zdalne (${cameras.size})",
          icon = Icons.Rounded.Videocam
        )
      }

      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          label = { Text("Szukaj po nazwie, IP lub producencie") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MetatronGoldBright) },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("cameras_search_input")
        )
      }

      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            FilterChip(
              selected = selectedCategory == null,
              onClick = { selectedCategory = null },
              label = { Text("Wszystkie") },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = EmeraldForest,
                selectedLabelColor = MetatronGoldBright
              )
            )
          }
          items(CameraCategory.entries) { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
              label = { Text(cat.shortLabelPl) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = EmeraldForest,
                selectedLabelColor = MetatronGoldBright
              )
            )
          }
        }
      }

      if (filtered.isEmpty()) {
        item {
          EmptyMetatronState(
            icon = Icons.Rounded.Videocam,
            title = "Brak kamer spełniających kryteria",
            description = "Dodaj nową kamerę ręcznie lub przeskanuj sieć lokalną, ONVIF i port USB OTG.",
            action = {
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onOpenDiscovery) {
                  Text("Skanuj")
                }
                Button(
                  onClick = onAddCamera,
                  colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury),
                  modifier = Modifier.testTag("empty_add_camera_btn")
                ) {
                  Text("Dodaj kamerę")
                }
              }
            }
          )
        }
      } else {
        items(filtered, key = { it.id }) { cam ->
          MetatronLuxuryCard(highlighted = cam.status == ConnectionStatus.ONLINE) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                  imageVector = categoryIcon(cam.category),
                  contentDescription = cam.category.labelPl,
                  tint = MetatronGoldBright,
                  modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                  Text(cam.name, style = MaterialTheme.typography.titleMedium, color = MetatronSilverBright)
                  Text(
                    text = "${cam.category.shortLabelPl} • ${cam.protocol.labelPl}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmeraldGlow
                  )
                }
              }
              IconButton(onClick = { onToggleFavorite(cam) }) {
                Icon(
                  imageVector = if (cam.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                  contentDescription = "Ulubiona",
                  tint = if (cam.isFavorite) MetatronGoldBright else MetatronSilver
                )
              }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = SecurityValidator.buildConnectionUri(cam, includeCredentials = false),
              style = MaterialTheme.typography.labelMedium,
              color = MetatronSilver,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )

            if (cam.manufacturer.isNotBlank() || cam.model.isNotBlank()) {
              Text(
                text = "${cam.manufacturer} ${cam.model}".trim(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              StatusPill(text = cam.status.labelPl, tone = statusToTone(cam.status))
              if (cam.lastLatencyMs != null) {
                StatusPill(text = "${cam.lastLatencyMs} ms", tone = PillTone.GOLD)
              }
              if (cam.scheduleEnabled) {
                Icon(
                  imageVector = Icons.Rounded.Schedule,
                  contentDescription = "Harmonogram aktywny",
                  tint = EmeraldGlow,
                  modifier = Modifier.size(16.dp)
                )
              }
            }

            Spacer(modifier = Modifier.height(12.dp))
            GoldSilverDivider()
            Spacer(modifier = Modifier.height(8.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Button(
                onClick = { onOpenLive(cam.id) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid),
                modifier = Modifier.testTag("camera_live_btn_${cam.id}")
              ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Podgląd")
              }
              Row {
                IconButton(onClick = { onRunDiagnostics(cam) }) {
                  Icon(Icons.Rounded.MonitorHeart, contentDescription = "Diagnostyka", tint = EmeraldGlow)
                }
                IconButton(onClick = { onEditCamera(cam) }) {
                  Icon(Icons.Rounded.Edit, contentDescription = "Edytuj", tint = MetatronGoldBright)
                }
                IconButton(onClick = { cameraToDelete = cam }) {
                  Icon(Icons.Rounded.Delete, contentDescription = "Usuń", tint = StatusError)
                }
              }
            }
          }
        }
      }
    }
  }

  cameraToDelete?.let { cam ->
    AlertDialog(
      onDismissRequest = { cameraToDelete = null },
      containerColor = BasaltSurface,
      title = { Text("Usunąć kamerę?", color = MetatronSilverBright) },
      text = {
        Text("Konfiguracja „${cam.name}” oraz powiązane zaszyfrowane poświadczenia zostaną usunięte z urządzenia.")
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteCamera(cam)
            cameraToDelete = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = StatusError)
        ) { Text("Usuń") }
      },
      dismissButton = {
        TextButton(onClick = { cameraToDelete = null }) { Text("Anuluj") }
      }
    )
  }
}

fun categoryIcon(cat: CameraCategory): ImageVector = when (cat) {
  CameraCategory.WIRED_USB_OTG -> Icons.Rounded.Usb
  CameraCategory.WIRED_ETHERNET -> Icons.Rounded.Cable
  CameraCategory.WIRELESS_WIFI -> Icons.Rounded.Wifi
  CameraCategory.IP_LOCAL -> Icons.Rounded.Router
  CameraCategory.REMOTE_INTERNET -> Icons.Rounded.Language
}

fun statusToTone(status: ConnectionStatus): PillTone = when (status) {
  ConnectionStatus.ONLINE -> PillTone.ONLINE
  ConnectionStatus.CONNECTING -> PillTone.GOLD
  ConnectionStatus.ERROR -> PillTone.ERROR
  ConnectionStatus.OFFLINE -> PillTone.WARNING
  ConnectionStatus.UNVERIFIED -> PillTone.NEUTRAL
}

fun formatShortTime(ts: Long): String {
  val df = SimpleDateFormat("HH:mm:ss", Locale("pl", "PL"))
  return df.format(Date(ts))
}

fun formatFullDateTime(ts: Long): String {
  val df = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale("pl", "PL"))
  return df.format(Date(ts))
}
