package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.bluetooth.le.ScanCallback
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.core.content.ContextCompat
import com.example.domain.discovery.BluetoothCameraScanner

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.CameraCategory
import com.example.data.model.CameraProtocol
import com.example.data.model.DiscoveredDevice
import com.example.data.model.RtspTransport
import com.example.domain.discovery.OnvifProtocolClient
import com.example.domain.discovery.UsbCameraInspector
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
import com.example.ui.viewmodel.CameraFormDraft
import com.example.ui.viewmodel.DiscoveryUiState
import kotlinx.coroutines.launch

@Composable
fun AddCameraScreen(
  draft: CameraFormDraft,
  onUpdateDraft: ((CameraFormDraft) -> CameraFormDraft) -> Unit,
  onTestConnection: () -> Unit,
  onSaveCamera: () -> Unit,
  onOpenDiscovery: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  var showPassword by remember { mutableStateOf(false) }
  var usbInspectorMessage by remember { mutableStateOf<String?>(null) }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      SectionHeaderBanner(
        title = if (draft.editingCameraId == 0L) "Dodaj kamerę" else "Edytuj kamerę",
        subtitle = "Konfigurator uniwersalny: USB, Wi-Fi, RTSP, ONVIF, HTTP/HTTPS, NVR i DDNS/VPN",
        icon = Icons.Rounded.AddCircle
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = onOpenDiscovery,
          modifier = Modifier.weight(1f)
        ) {
          Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Wykryj z sieci")
        }
        OutlinedButton(
          onClick = {
            val found = UsbCameraInspector.inspectAttachedCameras(context)
            if (found.isEmpty()) {
              usbInspectorMessage = "Nie wykryto podłączonej kamery USB UVC / Camera2 EXTERNAL."
            } else {
              val first = found.first()
              onUpdateDraft {
                it.copy(
                  name = it.name.ifBlank { first.name },
                  category = CameraCategory.WIRED_USB_OTG,
                  protocol = CameraProtocol.CAMERA2_USB,
                  host = first.host,
                  port = "0",
                  camera2Id = first.camera2Id,
                  usbVendorProduct = first.usbVendorProduct,
                  manufacturer = first.manufacturer,
                  model = first.model
                )
              }
              usbInspectorMessage = "Wykryto i podstawiono: ${first.name} (${first.capabilitySummary})"
            }
          },
          modifier = Modifier.weight(1f)
        ) {
          Icon(Icons.Rounded.Usb, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Wykryj USB")
        }
      }
      if (usbInspectorMessage != null) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = usbInspectorMessage.orEmpty(),
          style = MaterialTheme.typography.bodyMedium,
          color = MetatronGoldBright
        )
      }
    }

    item {
      MetatronLuxuryCard {
        Text("Typ i protokół urządzenia", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
          value = draft.name,
          onValueChange = { v -> onUpdateDraft { it.copy(name = v) } },
          label = { Text("Nazwa kamery *") },
          placeholder = { Text("np. Brama główna RTSP") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("add_camera_name_input")
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text("Kategoria połączenia", style = MaterialTheme.typography.labelLarge, color = MetatronSilverBright)
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(CameraCategory.entries) { cat ->
            FilterChip(
              selected = draft.category == cat,
              onClick = { onUpdateDraft { it.copy(category = cat) } },
              label = { Text(cat.shortLabelPl) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = EmeraldForest,
                selectedLabelColor = MetatronGoldBright
              )
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Protokół transmisji", style = MaterialTheme.typography.labelLarge, color = MetatronSilverBright)
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(CameraProtocol.entries) { proto ->
            FilterChip(
              selected = draft.protocol == proto,
              onClick = {
                onUpdateDraft {
                  val newPort = if (proto.defaultPort > 0) proto.defaultPort.toString() else "0"
                  it.copy(protocol = proto, port = newPort)
                }
              },
              label = { Text(proto.name) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = EmeraldForest,
                selectedLabelColor = MetatronGoldBright
              )
            )
          }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = draft.protocol.labelPl,
          style = MaterialTheme.typography.labelSmall,
          color = EmeraldGlow
        )
      }
    }

    if (draft.protocol != CameraProtocol.CAMERA2_USB) {
      item {
        MetatronLuxuryCard {
          Text("Parametry sieciowe i strumienia", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
          Spacer(modifier = Modifier.height(8.dp))

          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
              value = draft.host,
              onValueChange = { v -> onUpdateDraft { it.copy(host = v) } },
              label = { Text("IP (v4/v6) lub DDNS") },
              placeholder = { Text("192.168.1.50") },
              singleLine = true,
              modifier = Modifier
                .weight(2f)
                .testTag("add_camera_host_input")
            )
            OutlinedTextField(
              value = draft.port,
              onValueChange = { v -> onUpdateDraft { it.copy(port = v.filter { ch -> ch.isDigit() }) } },
              label = { Text("Port") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier
                .weight(1f)
                .testTag("add_camera_port_input")
            )
          }

          Spacer(modifier = Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
              value = draft.mainStreamPath,
              onValueChange = { v -> onUpdateDraft { it.copy(mainStreamPath = v) } },
              label = { Text("Ścieżka główna") },
              singleLine = true,
              modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
              value = draft.subStreamPath,
              onValueChange = { v -> onUpdateDraft { it.copy(subStreamPath = v) } },
              label = { Text("Ścieżka podrzędna") },
              singleLine = true,
              modifier = Modifier.weight(1f)
            )
          }

          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = draft.customUri,
            onValueChange = { v -> onUpdateDraft { it.copy(customUri = v) } },
            label = { Text("Pełny własny adres RTSP / HTTP(S) (opcjonalnie)") },
            placeholder = { Text("rtsp://192.168.1.50:554/h264Preview_01_main") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("add_camera_uri_input")
          )

          if (draft.protocol == CameraProtocol.RTSP) {
            Spacer(modifier = Modifier.height(10.dp))
            Text("Transport RTSP (NAT / VPN)", style = MaterialTheme.typography.labelLarge, color = MetatronSilverBright)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(RtspTransport.entries) { tr ->
                FilterChip(
                  selected = draft.rtspTransport == tr,
                  onClick = { onUpdateDraft { it.copy(rtspTransport = tr) } },
                  label = { Text(tr.name) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = EmeraldForest,
                    selectedLabelColor = MetatronGoldBright
                  )
                )
              }
            }
            Text(
              text = draft.rtspTransport.labelPl,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      item {
        MetatronLuxuryCard {
          Text("Poświadczenia i zabezpieczenia TLS", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
          Text(
            text = "Hasło jest szyfrowane sprzętowo w Android Keystore przed zapisem lokalnym.",
            style = MaterialTheme.typography.labelSmall,
            color = EmeraldGlow
          )
          Spacer(modifier = Modifier.height(8.dp))

          OutlinedTextField(
            value = draft.username,
            onValueChange = { v -> onUpdateDraft { it.copy(username = v) } },
            label = { Text("Nazwa użytkownika") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = draft.password,
            onValueChange = { v -> onUpdateDraft { it.copy(password = v) } },
            label = { Text("Hasło kamery") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { showPassword = !showPassword }) {
                Icon(
                  imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = "Pokaż lub ukryj hasło"
                )
              }
            },
            modifier = Modifier.fillMaxWidth()
          )

          Spacer(modifier = Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Akceptuj lokalny certyfikat self-signed", style = MaterialTheme.typography.bodyMedium, color = MetatronSilverBright)
              Text("Przydatne wyłącznie dla kamer HTTPS w prywatnej sieci LAN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
              checked = draft.allowSelfSignedTls,
              onCheckedChange = { checked -> onUpdateDraft { it.copy(allowSelfSignedTls = checked) } }
            )
          }

          if (draft.pinnedTlsSha256.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Przypięty SHA-256 TLS: ${draft.pinnedTlsSha256}",
              style = MaterialTheme.typography.labelSmall,
              color = MetatronGoldBright
            )
          }
        }
      }
    }

    item {
      MetatronLuxuryCard {
        Text("Opcje monitoringu i metadane", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = draft.manufacturer,
            onValueChange = { v -> onUpdateDraft { it.copy(manufacturer = v) } },
            label = { Text("Producent") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          OutlinedTextField(
            value = draft.model,
            onValueChange = { v -> onUpdateDraft { it.copy(model = v) } },
            label = { Text("Model") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Dodaj do ulubionych na Pulpicie", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = draft.isFavorite, onCheckedChange = { v -> onUpdateDraft { it.copy(isFavorite = v) } })
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Automatyczne ponawianie połączenia", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = draft.autoReconnect, onCheckedChange = { v -> onUpdateDraft { it.copy(autoReconnect = v) } })
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Oznacz w harmonogramie monitoringu", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = draft.scheduleEnabled, onCheckedChange = { v -> onUpdateDraft { it.copy(scheduleEnabled = v) } })
        }
      }
    }

    if (draft.validationError != null) {
      item {
        MetatronLuxuryCard {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusError)
            Spacer(modifier = Modifier.width(8.dp))
            Text(draft.validationError, color = StatusError, style = MaterialTheme.typography.bodyMedium)
          }
        }
      }
    }

    if (draft.testReport != null) {
      item {
        val rep = draft.testReport
        MetatronLuxuryCard(highlighted = rep.overallHealthy) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Wynik testu połączenia", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
            StatusPill(
              text = if (rep.overallHealthy) "SPRAWNE" else "WYMAGA UWAGI",
              tone = if (rep.overallHealthy) PillTone.ONLINE else PillTone.WARNING
            )
          }
          Spacer(modifier = Modifier.height(8.dp))
          rep.steps.forEach { st ->
            Row(
              modifier = Modifier.padding(vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                imageVector = when {
                  st.passed -> Icons.Rounded.CheckCircle
                  st.warning -> Icons.Rounded.WarningAmber
                  else -> Icons.Rounded.ErrorOutline
                },
                contentDescription = null,
                tint = when {
                  st.passed -> StatusOnline
                  st.warning -> StatusWarning
                  else -> StatusError
                },
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text(st.title, style = MaterialTheme.typography.labelLarge, color = MetatronSilverBright)
                Text(st.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(rep.recommendationPl, style = MaterialTheme.typography.bodyMedium, color = EmeraldGlow)
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = onTestConnection,
          enabled = !draft.isTesting,
          modifier = Modifier
            .weight(1f)
            .testTag("test_connection_btn")
        ) {
          if (draft.isTesting) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MetatronGoldBright)
          } else {
            Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text("Testuj")
        }

        Button(
          onClick = onSaveCamera,
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid),
          modifier = Modifier
            .weight(1.4f)
            .testTag("save_camera_btn")
        ) {
          Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Zapisz kamerę")
        }
      }
      Spacer(modifier = Modifier.height(24.dp))
    }
  }
}

@Composable
fun DeviceDiscoveryScreen(
  state: DiscoveryUiState,
  onStartScan: () -> Unit,
  onImportDevice: (DiscoveredDevice) -> Unit,
  modifier: Modifier = Modifier
) {
  val scope = rememberCoroutineScope()
  var onvifAuthDevice by remember { mutableStateOf<DiscoveredDevice?>(null) }
  var onvifUser by remember { mutableStateOf("admin") }
  var onvifPass by remember { mutableStateOf("") }
  var onvifStatusMsg by remember { mutableStateOf<String?>(null) }
  var probingOnvif by remember { mutableStateOf(false) }
  val context = LocalContext.current
  val nearbyBleDevices = remember { mutableStateListOf<BluetoothCameraScanner.NearbyDevice>() }
  var bleMessage by remember { mutableStateOf("Skanowanie Bluetooth nie zostało jeszcze uruchomione.") }
  var bleCallback by remember { mutableStateOf<ScanCallback?>(null) }

  fun beginBleScan() {
    BluetoothCameraScanner.stop(context, bleCallback)
    nearbyBleDevices.clear()
    bleCallback = BluetoothCameraScanner.start(
      context = context,
      onDevice = { device ->
        val index = nearbyBleDevices.indexOfFirst { it.address == device.address }
        if (index >= 0) nearbyBleDevices[index] = device else nearbyBleDevices.add(device)
        bleMessage = "Wykryto pobliskie urządzenia BLE: ${nearbyBleDevices.size}"
      },
      onFailure = { message -> bleMessage = message }
    )
    if (bleCallback != null) bleMessage = "Skanowanie Bluetooth LE aktywne. Szukam urządzeń w pobliżu telefonu."
  }

  val blePermissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestMultiplePermissions()
  ) { grants ->
    if (grants.values.all { it }) beginBleScan()
    else bleMessage = "Brak wymaganych uprawnień Bluetooth/lokalizacji. Włącz je w ustawieniach KRIS CAM."
  }

  fun startBleScan() {
    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
      arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    val missing = permissions.filter {
      ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
    }
    if (missing.isNotEmpty()) blePermissionLauncher.launch(missing.toTypedArray())
    else beginBleScan()
  }

  DisposableEffect(context, bleCallback) {
    onDispose { BluetoothCameraScanner.stop(context, bleCallback) }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      SectionHeaderBanner(
        title = "Wyszukiwanie urządzeń",
        subtitle = "Bluetooth LE w pobliżu telefonu, LAN (RTSP/HTTP), ONVIF oraz USB OTG",
        icon = Icons.Rounded.Radar
      )
    }

    item {
      MetatronLuxuryCard {
        Text("Wykrywanie w pobliżu telefonu — Bluetooth LE", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          "Ten skan działa bezpośrednio z Nothing Phone. Pokazuje urządzenia nadające sygnał BLE; sama obecność na liście nie potwierdza jeszcze modelu ani protokołu parowania.",
          style = MaterialTheme.typography.bodySmall,
          color = MetatronSilverBright
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
          onClick = { startBleScan() },
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid),
          modifier = Modifier.fillMaxWidth().testTag("start_ble_discovery_btn")
        ) {
          Text("Szukaj urządzeń w pobliżu telefonu")
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(bleMessage, style = MaterialTheme.typography.labelSmall, color = EmeraldGlow)
        if (nearbyBleDevices.isNotEmpty()) {
          Spacer(modifier = Modifier.height(8.dp))
          nearbyBleDevices.sortedByDescending { it.rssi }.forEach { device ->
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
              Text(device.name, style = MaterialTheme.typography.bodyMedium, color = MetatronSilverBright)
              Text("Sygnał: ${device.rssi} dBm • BLE • ${device.address}", style = MaterialTheme.typography.labelSmall, color = MetatronSilver)
              if (device.advertisedServiceUuids.isNotEmpty()) {
                Text("Usługi: ${device.advertisedServiceUuids.joinToString()}", style = MaterialTheme.typography.labelSmall, color = MetatronSilver)
              }
            }
            GoldSilverDivider()
          }
        }
      }
    }

    item {
      MetatronLuxuryCard(highlighted = state.isScanning) {
        if (state.networkSummary.isNotBlank()) {
          Text(
            text = state.networkSummary,
            style = MaterialTheme.typography.labelMedium,
            color = MetatronGoldBright
          )
          Spacer(modifier = Modifier.height(6.dp))
        }
        Text(
          text = state.statusMessage,
          style = MaterialTheme.typography.bodyMedium,
          color = MetatronSilverBright
        )
        if (state.isScanning) {
          Spacer(modifier = Modifier.height(10.dp))
          LinearProgressIndicator(
            progress = { state.progress },
            color = EmeraldLuxury,
            trackColor = EmeraldForest.copy(alpha = 0.3f),
            modifier = Modifier.fillMaxWidth()
          )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(
          onClick = onStartScan,
          enabled = !state.isScanning,
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("start_discovery_scan_btn")
        ) {
          Icon(Icons.Rounded.Radar, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(if (state.isScanning) "Skanowanie w toku..." else "Skanuj sieć lokalną, ONVIF i USB")
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Skanowanie obejmuje wyłącznie lokalną podsieć użytkownika oraz podłączone porty USB.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }

    if (onvifStatusMsg != null) {
      item {
        MetatronLuxuryCard {
          Text(onvifStatusMsg.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MetatronGoldBright)
        }
      }
    }

    if (state.devices.isEmpty() && !state.isScanning) {
      item {
        EmptyMetatronState(
          icon = Icons.Rounded.Radar,
          title = "Brak wykrytych urządzeń",
          description = "Naciśnij przycisk skanowania powyżej, aby wyszukać kamery IP, urządzenia ONVIF lub podłączone kamery USB OTG."
        )
      }
    } else {
      items(state.devices, key = { it.id }) { dev ->
        MetatronLuxuryCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(dev.name, style = MaterialTheme.typography.titleMedium, color = MetatronSilverBright)
              Text(
                text = "${dev.manufacturer} • ${dev.model}",
                style = MaterialTheme.typography.bodyMedium,
                color = EmeraldGlow
              )
            }
            StatusPill(
              text = dev.protocol.name,
              tone = PillTone.GOLD
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Adres: ${dev.host}" + if (dev.port > 0) ":${dev.port}" else "",
            style = MaterialTheme.typography.labelMedium,
            color = MetatronSilver
          )
          if (dev.capabilitySummary.isNotBlank()) {
            Text(
              text = dev.capabilitySummary,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Spacer(modifier = Modifier.height(10.dp))
          GoldSilverDivider()
          Spacer(modifier = Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            if (dev.protocol == CameraProtocol.ONVIF && dev.xAddrs.isNotBlank()) {
              OutlinedButton(
                onClick = { onvifAuthDevice = dev },
                modifier = Modifier.weight(1f)
              ) {
                Text("Pobierz RTSP ONVIF")
              }
            }
            Button(
              onClick = { onImportDevice(dev) },
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid),
              modifier = Modifier.weight(1f)
            ) {
              Text("Konfiguruj kamerę")
            }
          }
        }
      }
    }
  }

  onvifAuthDevice?.let { dev ->
    AlertDialog(
      onDismissRequest = { if (!probingOnvif) onvifAuthDevice = null },
      containerColor = BasaltSurface,
      title = { Text("Autoryzacja ONVIF (${dev.host})", color = MetatronSilverBright) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Podaj dane logowania do profilu mediów ONVIF, aby pobrać dokładny adres RTSP.", style = MaterialTheme.typography.bodyMedium)
          OutlinedTextField(
            value = onvifUser,
            onValueChange = { onvifUser = it },
            label = { Text("Użytkownik") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = onvifPass,
            onValueChange = { onvifPass = it },
            label = { Text("Hasło") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          enabled = !probingOnvif,
          onClick = {
            probingOnvif = true
            scope.launch {
              val res = OnvifProtocolClient.fetchStreamUri(dev.xAddrs, onvifUser, onvifPass)
              probingOnvif = false
              onvifAuthDevice = null
              res.onSuccess { uri ->
                onvifStatusMsg = "Pobrano adres RTSP z ONVIF: $uri"
                onImportDevice(dev.copy(protocol = CameraProtocol.RTSP, streamUri = uri))
              }.onFailure { err ->
                onvifStatusMsg = "Nie udało się pobrać strumienia ONVIF: ${err.message}"
              }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury)
        ) {
          Text(if (probingOnvif) "Pobieranie..." else "Pobierz strumień")
        }
      },
      dismissButton = {
        TextButton(onClick = { onvifAuthDevice = null }) { Text("Anuluj") }
      }
    )
  }
}
