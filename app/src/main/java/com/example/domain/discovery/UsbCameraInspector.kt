package com.example.domain.discovery

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import com.example.data.model.CameraCategory
import com.example.data.model.CameraProtocol
import com.example.data.model.DiscoveredDevice

object UsbCameraInspector {

  fun inspectAttachedCameras(context: Context): List<DiscoveredDevice> {
    val devices = mutableListOf<DiscoveredDevice>()

    // 1. Inspekcja urządzeń USB UVC (OTG / USB Host)
    val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
    usbManager?.deviceList?.values?.forEach { usb ->
      val hasVideoClass = usb.deviceClass == UsbConstants.USB_CLASS_VIDEO ||
        (0 until usb.interfaceCount).any { idx ->
          usb.getInterface(idx).interfaceClass == UsbConstants.USB_CLASS_VIDEO
        }
      if (hasVideoClass) {
        val vidPid = String.format("%04X:%04X", usb.vendorId, usb.productId)
        val productName = usb.productName?.takeIf { it.isNotBlank() } ?: "Kamera USB UVC"
        val mfgName = usb.manufacturerName?.takeIf { it.isNotBlank() } ?: "USB OTG / UVC"
        devices.add(
          DiscoveredDevice(
            id = "usb_uvc_${usb.deviceId}",
            name = productName,
            host = "USB-OTG",
            port = 0,
            category = CameraCategory.WIRED_USB_OTG,
            protocol = CameraProtocol.CAMERA2_USB,
            manufacturer = mfgName,
            model = "VID:PID $vidPid",
            usbVendorProduct = vidPid,
            capabilitySummary = "USB UVC klasa 0x0E • Węzeł ${usb.deviceName}"
          )
        )
      }
    }

    // 2. Inspekcja Camera2 API pod kątem kamer zewnętrznych (EXTERNAL)
    val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    runCatching {
      cameraManager?.cameraIdList?.forEach { camId ->
        val chars = cameraManager.getCameraCharacteristics(camId)
        val facing = chars.get(CameraCharacteristics.LENS_FACING)
        if (facing == CameraCharacteristics.LENS_FACING_EXTERNAL) {
          val existingIdx = devices.indexOfFirst { it.category == CameraCategory.WIRED_USB_OTG && it.camera2Id.isEmpty() }
          if (existingIdx >= 0) {
            val prev = devices[existingIdx]
            devices[existingIdx] = prev.copy(
              camera2Id = camId,
              capabilitySummary = "${prev.capabilitySummary} • Camera2 ID: $camId (gotowa do podglądu)"
            )
          } else {
            devices.add(
              DiscoveredDevice(
                id = "cam2_ext_$camId",
                name = "Zewnętrzna kamera USB (ID $camId)",
                host = "Camera2-External",
                port = 0,
                category = CameraCategory.WIRED_USB_OTG,
                protocol = CameraProtocol.CAMERA2_USB,
                manufacturer = "Android Camera2 HAL",
                model = "LENS_FACING_EXTERNAL",
                camera2Id = camId,
                capabilitySummary = "Natywny strumień Camera2 External (ID: $camId)"
              )
            )
          }
        }
      }
    }

    return devices
  }
}
