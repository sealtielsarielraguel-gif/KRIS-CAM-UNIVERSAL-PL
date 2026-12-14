package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AppSettings
import com.example.data.model.MonitoringSchedule
import com.example.ui.components.GoldSilverDivider
import com.example.ui.components.MetatronBackgroundCanvas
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
import com.example.ui.theme.StatusWarning
import java.util.Locale

@Composable
fun SettingsScreen(
  settings: AppSettings,
  onSetDisconnectNotifications: (Boolean) -> Unit,
  onSetAutoReconnect: (Boolean, Int) -> Unit,
  onSetPreferSubGrid: (Boolean) -> Unit,
  onSetMetatronIntensity: (Float) -> Unit,
  onUpdateSchedule: (MonitoringSchedule) -> Unit,
  onExportJson: (String) -> String,
  onImportJson: (String, String) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  var exportPassphrase by remember { mutableStateOf("") }
  var importPassphrase by remember { mutableStateOf("") }
  var showExportDialog by remember { mutableStateOf(false) }
  var showImportDialog by remember { mutableStateOf(false) }

  val notifPermLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { granted ->
    onSetDisconnectNotifications(granted)
    if (!granted) {
      onShowMessage("Brak zgody na powiadomienia systemowe.")
    }
  }

  val exportFileLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    if (uri != null) {
      val json = onExportJson(exportPassphrase)
      runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(json.toByteArray(Charsets.UTF_8))
        }
      }.onSuccess {
        onShowMessage("Wyeksportowano konfigurację kamer do pliku JSON.")
      }.onFailure {
        onShowMessage("Nie udało się zapisać pliku eksportu.")
      }
    }
  }

  val importFileLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
      }.onSuccess { json ->
        onImportJson(json, importPassphrase)
      }.onFailure {
        onShowMessage("Nie udało się odczytać wybranego pliku.")
      }
    }
  }

  val dayLabels = listOf(1 to "Pn", 2 to "Wt", 3 to "Śr", 4 to "Cz", 5 to "Pt", 6 to "Sb", 7 to "Nd")

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      SectionHeaderBanner(
        title = "Ustawienia",
        subtitle = "Harmonogram monitoringu, alerty, optymalizacja strumieni i kopie konfiguracji",
        icon = Icons.Rounded.Settings
      )
    }

    item {
      MetatronLuxuryCard {
        Text("Harmonogram monitoringu", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Aktywuj harmonogram czasowy", style = MaterialTheme.typography.bodyMedium)
          Switch(
            checked = settings.schedule.enabled,
            onCheckedChange = { onUpdateSchedule(settings.schedule.copy(enabled = it)) }
          )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text("Dni aktywności", style = MaterialTheme.typography.labelLarge, color = MetatronSilverBright)
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(dayLabels) { (dayNum, label) ->
            val selected = dayNum in settings.schedule.activeDays
            FilterChip(
              selected = selected,
              onClick = {
                val updatedDays = if (selected) {
                  settings.schedule.activeDays - dayNum
                } else {
                  settings.schedule.activeDays + dayNum
                }
                onUpdateSchedule(settings.schedule.copy(activeDays = updatedDays.ifEmpty { setOf(dayNum) }))
              },
              label = { Text(label) },
              colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldForest, selectedLabelColor = MetatronGoldBright)
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = String.format(Locale.US, "Start: %02d:%02d", settings.schedule.startHour, settings.schedule.startMinute),
            style = MaterialTheme.typography.labelMedium,
            color = EmeraldGlow
          )
          Text(
            text = String.format(Locale.US, "Koniec: %02d:%02d", settings.schedule.endHour, settings.schedule.endMinute),
            style = MaterialTheme.typography.labelMedium,
            color = MetatronGoldBright
          )
        }
        Slider(
          value = settings.schedule.startHour.toFloat(),
          onValueChange = { onUpdateSchedule(settings.schedule.copy(startHour = it.toInt())) },
          valueRange = 0f..23f,
          steps = 22,
          colors = SliderDefaults.colors(thumbColor = EmeraldLuxury, activeTrackColor = EmeraldLuxury)
        )
        Slider(
          value = settings.schedule.endHour.toFloat(),
          onValueChange = { onUpdateSchedule(settings.schedule.copy(endHour = it.toInt())) },
          valueRange = 0f..23f,
          steps = 22,
          colors = SliderDefaults.colors(thumbColor = MetatronGoldBright, activeTrackColor = MetatronGold)
        )
      }
    }

    item {
      MetatronLuxuryCard {
        Text("Połączenia i powiadomienia", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Powiadomienia o utracie połączenia", style = MaterialTheme.typography.bodyMedium)
            Text("Alerty systemowe przy rozłączeniu aktywnej kamery", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(
            checked = settings.disconnectNotificationsEnabled,
            onCheckedChange = { enable ->
              if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                  notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  return@Switch
                }
              }
              onSetDisconnectNotifications(enable)
            }
          )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Automatyczne odzyskiwanie połączenia", style = MaterialTheme.typography.bodyMedium)
            Text("Maksymalna liczba prób ponowienia: ${settings.maxReconnectAttempts}", style = MaterialTheme.typography.labelSmall, color = EmeraldGlow)
          }
          Switch(
            checked = settings.autoReconnectEnabled,
            onCheckedChange = { onSetAutoReconnect(it, settings.maxReconnectAttempts) }
          )
        }
        Slider(
          value = settings.maxReconnectAttempts.toFloat(),
          onValueChange = { onSetAutoReconnect(settings.autoReconnectEnabled, it.toInt().coerceIn(1, 15)) },
          valueRange = 1f..15f,
          steps = 13,
          colors = SliderDefaults.colors(thumbColor = EmeraldLuxury, activeTrackColor = EmeraldLuxury)
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Strumień podrzędny w siatce 2×2", style = MaterialTheme.typography.bodyMedium)
            Text("Zmniejsza obciążenie sieci i dekoderów sprzętowych", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(
            checked = settings.preferSubStreamInGrid,
            onCheckedChange = onSetPreferSubGrid
          )
        }
      }
    }

    item {
      MetatronLuxuryCard {
        Text("Geometria Metatrona (Złoto / Srebro)", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
        Text(
          text = "Intensywność linii świętej geometrii w tle: ${(settings.metatronGeometryIntensity * 100).toInt()}%",
          style = MaterialTheme.typography.labelSmall,
          color = MetatronSilver
        )
        Slider(
          value = settings.metatronGeometryIntensity,
          onValueChange = onSetMetatronIntensity,
          valueRange = 0f..1f,
          colors = SliderDefaults.colors(thumbColor = MetatronGoldBright, activeTrackColor = MetatronGold)
        )
      }
    }

    item {
      MetatronLuxuryCard {
        Text("Eksport i import konfiguracji (SAF)", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
        Text(
          text = "Domyślnie eksport pomija hasła. Możesz podać hasło eksportu, aby zaszyfrować je algorytmem PBKDF2 + AES-GCM.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          OutlinedButton(
            onClick = { showExportDialog = true },
            modifier = Modifier
              .weight(1f)
              .testTag("export_config_btn")
          ) {
            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Eksportuj")
          }
          Button(
            onClick = { showImportDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid),
            modifier = Modifier
              .weight(1f)
              .testTag("import_config_btn")
          ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Importuj")
          }
        }
      }
    }
  }

  if (showExportDialog) {
    AlertDialog(
      onDismissRequest = { showExportDialog = false },
      containerColor = BasaltSurface,
      title = { Text("Eksport konfiguracji kamer", color = MetatronGoldBright) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Opcjonalnie podaj hasło szyfrujące poświadczenia w pliku JSON. Zostaw puste, aby wyeksportować bez haseł.")
          OutlinedTextField(
            value = exportPassphrase,
            onValueChange = { exportPassphrase = it },
            label = { Text("Hasło szyfrowania eksportu (opcjonalne)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showExportDialog = false
            exportFileLauncher.launch("kriscam_konfiguracja.json")
          },
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid)
        ) { Text("Wybierz miejsce zapisu") }
      },
      dismissButton = { TextButton(onClick = { showExportDialog = false }) { Text("Anuluj") } }
    )
  }

  if (showImportDialog) {
    AlertDialog(
      onDismissRequest = { showImportDialog = false },
      containerColor = BasaltSurface,
      title = { Text("Import konfiguracji kamer", color = MetatronGoldBright) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Jeśli plik był zaszyfrowany hasłem podczas eksportu, wpisz je poniżej przed wyborem pliku.")
          OutlinedTextField(
            value = importPassphrase,
            onValueChange = { importPassphrase = it },
            label = { Text("Hasło odszyfrowania (jeśli użyto)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showImportDialog = false
            importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
          },
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid)
        ) { Text("Wybierz plik JSON") }
      },
      dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Anuluj") } }
    )
  }
}

@Composable
fun SecurityScreen(
  settings: AppSettings,
  isHardwareKeystoreActive: Boolean,
  onSetBiometric: (Boolean) -> Unit,
  onSetPin: (String) -> Unit,
  onRemovePin: () -> Unit,
  onSetLockTimeout: (Int) -> Unit,
  onSetStrictTls: (Boolean) -> Unit,
  onLockNow: () -> Unit,
  onWipeAllCredentials: () -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val biometricStatus = remember {
    BiometricManager.from(context).canAuthenticate(
      BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
    )
  }
  val biometricAvailable = biometricStatus == BiometricManager.BIOMETRIC_SUCCESS

  var showPinDialog by remember { mutableStateOf(false) }
  var showWipeConfirm by remember { mutableStateOf(false) }
  var newPin by remember { mutableStateOf("") }
  var confirmPin by remember { mutableStateOf("") }
  var pinError by remember { mutableStateOf<String?>(null) }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      SectionHeaderBanner(
        title = "Bezpieczeństwo",
        subtitle = "Szyfrowanie Android Keystore, biometria, kod PIN oraz weryfikacja certyfikatów TLS",
        icon = Icons.Rounded.Security
      )
    }

    item {
      MetatronLuxuryCard(highlighted = true) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Key, contentDescription = null, tint = MetatronGoldBright)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Skarbiec Android Keystore", style = MaterialTheme.typography.titleMedium, color = MetatronSilverBright)
          }
          StatusPill(
            text = if (isHardwareKeystoreActive) "AES-256-GCM AKTYWNY" else "GOTOWY (AES-256-GCM)",
            tone = PillTone.ONLINE
          )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Wszystkie hasła kamer są szyfrowane lokalnie kluczem AES-256-GCM w izolowanym magazynie Android Keystore. Żadne hasła nie są zapisywane jawnym tekstem ani w logach zdarzeń.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }

    item {
      MetatronLuxuryCard {
        Text("Opcjonalna blokada dostępu", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Odblokowanie biometryczne", style = MaterialTheme.typography.bodyMedium)
            Text(
              text = if (biometricAvailable) {
                "Odcisk palca lub rozpoznawanie twarzy (BiometricPrompt)"
              } else {
                "Biometria nieskonfigurowana w systemie Android — użyj kodu PIN"
              },
              style = MaterialTheme.typography.labelSmall,
              color = if (biometricAvailable) EmeraldGlow else StatusWarning
            )
          }
          Switch(
            checked = settings.biometricEnabled,
            enabled = biometricAvailable || settings.biometricEnabled,
            onCheckedChange = { enabled ->
              if (enabled && !biometricAvailable) {
                onShowMessage("Skonfiguruj biometrię w ustawieniach systemu Android.")
              } else {
                onSetBiometric(enabled)
              }
            }
          )
        }

        Spacer(modifier = Modifier.height(8.dp))
        GoldSilverDivider()
        Spacer(modifier = Modifier.height(8.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Kod PIN aplikacji", style = MaterialTheme.typography.bodyMedium)
            Text(
              text = if (settings.hasPinConfigured) "PIN skonfigurowany (PBKDF2-SHA256)" else "Brak kodu PIN",
              style = MaterialTheme.typography.labelSmall,
              color = if (settings.hasPinConfigured) EmeraldGlow else MetatronSilver
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (settings.hasPinConfigured) {
              TextButton(onClick = onRemovePin) {
                Text("Usuń", color = StatusError)
              }
            }
            Button(
              onClick = {
                newPin = ""
                confirmPin = ""
                pinError = null
                showPinDialog = true
              },
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid),
              modifier = Modifier.testTag("configure_pin_btn")
            ) {
              Text(if (settings.hasPinConfigured) "Zmień PIN" else "Ustaw PIN")
            }
          }
        }

        if (settings.isLockEnabled) {
          Spacer(modifier = Modifier.height(10.dp))
          Text("Czas automatycznej blokady w tle", style = MaterialTheme.typography.labelLarge, color = MetatronSilverBright)
          Spacer(modifier = Modifier.height(6.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "Natychmiast", 30 to "30 s", 60 to "1 min", 300 to "5 min").forEach { (sec, lbl) ->
              FilterChip(
                selected = settings.lockTimeoutSeconds == sec,
                onClick = { onSetLockTimeout(sec) },
                label = { Text(lbl) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldForest, selectedLabelColor = MetatronGoldBright)
              )
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedButton(
            onClick = onLockNow,
            modifier = Modifier.fillMaxWidth()
          ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Zablokuj sesję teraz")
          }
        }
      }
    }

    item {
      MetatronLuxuryCard {
        Text("Polityka TLS / HTTPS i integralność", style = MaterialTheme.typography.titleMedium, color = MetatronGoldBright)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Ścisła weryfikacja certyfikatów i HTTPS", style = MaterialTheme.typography.bodyMedium)
            Text(
              text = "Ostrzega przed nieszyfrowanym HTTP dla kamer zdalnych przez Internet",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Switch(
            checked = settings.strictTlsVerification,
            onCheckedChange = onSetStrictTls
          )
        }
      }
    }

    item {
      MetatronLuxuryCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusError)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Strefa krytyczna", style = MaterialTheme.typography.titleMedium, color = StatusError)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Możesz natychmiast wyczyścić wszystkie zaszyfrowane hasła kamer z bazy lokalnej bez usuwania adresów urządzeń.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
          onClick = { showWipeConfirm = true },
          modifier = Modifier.fillMaxWidth()
        ) {
          Text("Wyczyść wszystkie zapisane hasła", color = StatusError)
        }
      }
    }
  }

  if (showPinDialog) {
    AlertDialog(
      onDismissRequest = { showPinDialog = false },
      containerColor = BasaltSurface,
      title = { Text("Ustaw kod PIN (4–8 cyfr)", color = MetatronGoldBright) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = newPin,
            onValueChange = {
              newPin = it.filter { ch -> ch.isDigit() }.take(8)
              pinError = null
            },
            label = { Text("Nowy kod PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = confirmPin,
            onValueChange = {
              confirmPin = it.filter { ch -> ch.isDigit() }.take(8)
              pinError = null
            },
            label = { Text("Powtórz kod PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          if (pinError != null) {
            Text(pinError.orEmpty(), color = StatusError, style = MaterialTheme.typography.labelSmall)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            when {
              newPin.length < 4 -> pinError = "Kod PIN musi mieć co najmniej 4 cyfry."
              newPin != confirmPin -> pinError = "Kody PIN nie są identyczne."
              else -> {
                onSetPin(newPin)
                showPinDialog = false
              }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid)
        ) { Text("Zapisz PIN") }
      },
      dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Anuluj") } }
    )
  }

  if (showWipeConfirm) {
    AlertDialog(
      onDismissRequest = { showWipeConfirm = false },
      containerColor = BasaltSurface,
      title = { Text("Usunąć wszystkie hasła?", color = StatusError) },
      text = { Text("Wszystkie zaszyfrowane hasła kamer zostaną trwale usunięte. Konfiguracje hostów pozostaną zachowane.") },
      confirmButton = {
        Button(
          onClick = {
            onWipeAllCredentials()
            showWipeConfirm = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = StatusError)
        ) { Text("Usuń hasła") }
      },
      dismissButton = { TextButton(onClick = { showWipeConfirm = false }) { Text("Anuluj") } }
    )
  }
}

@Composable
fun SecurityLockOverlay(
  biometricEnabled: Boolean,
  hasPinConfigured: Boolean,
  metatronIntensity: Float,
  onRequestBiometric: () -> Unit,
  onVerifyPin: (String) -> Boolean
) {
  var enteredPin by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  Box(modifier = Modifier.fillMaxSize()) {
    MetatronBackgroundCanvas(intensity = metatronIntensity.coerceAtLeast(0.75f))

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Box(contentAlignment = Alignment.Center) {
        MetatronSealBadge(size = 112.dp)
        Icon(
          imageVector = Icons.Rounded.Lock,
          contentDescription = "Ekran blokady",
          tint = EmeraldGlow,
          modifier = Modifier.size(32.dp)
        )
      }
      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = "KRIS CAM UNIVERSAL PL",
        style = MaterialTheme.typography.headlineMedium,
        color = MetatronGoldBright
      )
      Text(
        text = "Dostęp chroniony • Skarbiec Keystore zablokowany",
        style = MaterialTheme.typography.bodyMedium,
        color = MetatronSilverBright,
        textAlign = TextAlign.Center
      )
      Spacer(modifier = Modifier.height(20.dp))

      if (hasPinConfigured) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          repeat(6) { idx ->
            val filled = idx < enteredPin.length
            Box(
              modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(if (filled) EmeraldLuxury else ObsidianVoid)
                .border(1.2.dp, if (filled) MetatronGoldBright else MetatronSilver.copy(alpha = 0.5f), CircleShape)
            )
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (errorMsg != null) {
          Text(errorMsg.orEmpty(), color = StatusError, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(modifier = Modifier.height(14.dp))

        val rows = listOf(
          listOf("1", "2", "3"),
          listOf("4", "5", "6"),
          listOf("7", "8", "9")
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
          rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
              row.forEach { digit ->
                FilledTonalButton(
                  onClick = {
                    if (enteredPin.length < 8) {
                      enteredPin += digit
                      errorMsg = null
                    }
                  },
                  modifier = Modifier.size(66.dp),
                  shape = CircleShape
                ) {
                  Text(digit, style = MaterialTheme.typography.titleLarge, color = MetatronSilverBright)
                }
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(
              onClick = {
                if (enteredPin.isNotEmpty()) {
                  enteredPin = enteredPin.dropLast(1)
                  errorMsg = null
                }
              },
              modifier = Modifier.size(66.dp),
              shape = CircleShape
            ) {
              Icon(Icons.Rounded.Backspace, contentDescription = "Usuń cyfrę", tint = MetatronGoldBright)
            }
            FilledTonalButton(
              onClick = {
                if (enteredPin.length < 8) {
                  enteredPin += "0"
                  errorMsg = null
                }
              },
              modifier = Modifier.size(66.dp),
              shape = CircleShape
            ) {
              Text("0", style = MaterialTheme.typography.titleLarge, color = MetatronSilverBright)
            }
            Button(
              onClick = {
                val ok = onVerifyPin(enteredPin)
                if (!ok) {
                  errorMsg = "Nieprawidłowy kod PIN."
                  enteredPin = ""
                }
              },
              modifier = Modifier.size(66.dp),
              shape = CircleShape,
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid)
            ) {
              Text("OK", style = MaterialTheme.typography.titleMedium)
            }
          }
        }
      }

      if (biometricEnabled) {
        Spacer(modifier = Modifier.height(20.dp))
        Button(
          onClick = onRequestBiometric,
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury, contentColor = ObsidianVoid),
          shape = RoundedCornerShape(14.dp)
        ) {
          Icon(Icons.Rounded.Fingerprint, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Odblokuj biometrią")
        }
      }
    }
  }
}
