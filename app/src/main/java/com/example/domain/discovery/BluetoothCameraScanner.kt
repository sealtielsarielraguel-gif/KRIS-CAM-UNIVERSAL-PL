package com.example.domain.discovery

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build

/**
 * Skaner BLE urządzeń w pobliżu telefonu.
 *
 * Wynik BLE jest wskazówką do identyfikacji, a nie potwierdzeniem modelu
 * ani dowodem obsługi parowania/provisioningu przez dany protokół.
 */
object BluetoothCameraScanner {
  data class NearbyDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val advertisedServiceUuids: List<String>
  )

  fun isAvailable(context: Context): Boolean {
    val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
      ?: return false
    return adapter.isEnabled && adapter.bluetoothLeScanner != null
  }

  fun start(
    context: Context,
    onDevice: (NearbyDevice) -> Unit,
    onFailure: (String) -> Unit
  ): ScanCallback? {
    val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    val adapter: BluetoothAdapter = manager?.adapter ?: run {
      onFailure("Brak adaptera Bluetooth.")
      return null
    }
    if (!adapter.isEnabled) {
      onFailure("Bluetooth jest wyłączony. Włącz go i ponów skanowanie.")
      return null
    }
    val scanner = adapter.bluetoothLeScanner ?: run {
      onFailure("Ten telefon nie udostępnia skanera Bluetooth LE.")
      return null
    }

    val callback = object : ScanCallback() {
      override fun onScanResult(callbackType: Int, result: ScanResult) {
        val record = result.scanRecord
        val name = record?.deviceName
          ?: runCatching { result.device.name }.getOrNull()
          ?: "Urządzenie BLE bez nazwy"
        val uuids = record?.serviceUuids.orEmpty().map { it.uuid.toString() }
        onDevice(
          NearbyDevice(
            name = name,
            address = result.device.address,
            rssi = result.rssi,
            advertisedServiceUuids = uuids
          )
        )
      }

      override fun onScanFailed(errorCode: Int) {
        onFailure("Skanowanie Bluetooth nie powiodło się (kod $errorCode).")
      }
    }

    val settings = ScanSettings.Builder()
      .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
      .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
      .build()

    runCatching { scanner.startScan(null, settings, callback) }
      .onFailure { onFailure("Nie można uruchomić skanowania BLE: ${it.message ?: "błąd systemowy"}") }
      .getOrElse { return null }

    return callback
  }

  fun stop(context: Context, callback: ScanCallback?) {
    if (callback == null) return
    val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    runCatching { manager?.adapter?.bluetoothLeScanner?.stopScan(callback) }
  }
}
