package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.view.TextureView
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import com.example.data.model.CameraDevice
import com.example.data.model.CameraProtocol
import com.example.data.model.ConnectionStatus
import com.example.data.model.RtspTransport
import com.example.domain.streaming.MjpegStreamReader
import com.example.security.SecurityValidator
import com.example.security.TlsCertificateInspector
import com.example.ui.theme.EmeraldLuxury
import com.example.ui.theme.MetatronGoldBright
import com.example.ui.theme.MetatronSilverBright
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusError
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StreamTelemetry(
  val statusLabel: String = "Inicjalizacja...",
  val latencyMs: Long? = null,
  val fps: Float? = null,
  val resolutionLabel: String = "",
  val reconnectAttempt: Int = 0,
  val isPlaying: Boolean = false,
  val isRecordingSupported: Boolean = false,
  val errorDetail: String? = null
)

class StreamControllerHandle(
  var captureSnapshot: (() -> Unit)? = null,
  var toggleRecording: (() -> Unit)? = null,
  var reconnect: (() -> Unit)? = null
)

@Composable
fun CameraStreamSurface(
  camera: CameraDevice,
  autoReconnectEnabled: Boolean,
  maxReconnectAttempts: Int,
  preferSubStream: Boolean,
  controllerHandle: StreamControllerHandle,
  onTelemetryChanged: (StreamTelemetry) -> Unit,
  onStatusEvent: (ConnectionStatus, Long?, String) -> Unit,
  onSnapshotCaptured: (Bitmap) -> Unit,
  onVideoRecorded: (File, Long) -> Unit,
  onRecordingStateChanged: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier
) {
  when (camera.protocol) {
    CameraProtocol.CAMERA2_USB -> {
      UsbCamera2Surface(
        camera = camera,
        controllerHandle = controllerHandle,
        onTelemetryChanged = onTelemetryChanged,
        onStatusEvent = onStatusEvent,
        onSnapshotCaptured = onSnapshotCaptured,
        onVideoRecorded = onVideoRecorded,
        onRecordingStateChanged = onRecordingStateChanged,
        modifier = modifier
      )
    }
    CameraProtocol.HTTP_MJPEG -> {
      MjpegStreamSurface(
        camera = camera,
        autoReconnectEnabled = autoReconnectEnabled,
        maxReconnectAttempts = maxReconnectAttempts,
        preferSubStream = preferSubStream,
        controllerHandle = controllerHandle,
        onTelemetryChanged = onTelemetryChanged,
        onStatusEvent = onStatusEvent,
        onSnapshotCaptured = onSnapshotCaptured,
        modifier = modifier
      )
    }
    CameraProtocol.WEBRTC -> {
      UnsupportedProtocolOverlay(
        title = "Strumień WebRTC wymaga serwera sygnalizacji",
        detail = "Bezpośrednie połączenie P2P WebRTC wymaga dedykowanego brokera ICE/SDP producenta. Przełącz kamerę na RTSP lub ONVIF w edycji urządzenia.",
        modifier = modifier
      )
    }
    CameraProtocol.RTSP, CameraProtocol.ONVIF, CameraProtocol.HTTPS_STREAM -> {
      Media3StreamSurface(
        camera = camera,
        autoReconnectEnabled = autoReconnectEnabled,
        maxReconnectAttempts = maxReconnectAttempts,
        preferSubStream = preferSubStream,
        controllerHandle = controllerHandle,
        onTelemetryChanged = onTelemetryChanged,
        onStatusEvent = onStatusEvent,
        onSnapshotCaptured = onSnapshotCaptured,
        modifier = modifier
      )
    }
    CameraProtocol.UNKNOWN -> {
      UnsupportedProtocolOverlay(
        title = "Niepotwierdzony protokół kamery",
        detail = "Aplikacja nie uruchomi strumienia, dopóki rzeczywisty protokół i adres transmisji nie zostaną potwierdzone.",
        modifier = modifier
      )
      onTelemetryChanged(
        StreamTelemetry(
          statusLabel = "Protokół niepotwierdzony",
          isPlaying = false,
          isRecordingSupported = false
        )
      )
      onStatusEvent(ConnectionStatus.ERROR, null, "Niepotwierdzony protokół kamery")
    }
  }
}

@OptIn(UnstableApi::class)
@Composable
private fun Media3StreamSurface(
  camera: CameraDevice,
  autoReconnectEnabled: Boolean,
  maxReconnectAttempts: Int,
  preferSubStream: Boolean,
  controllerHandle: StreamControllerHandle,
  onTelemetryChanged: (StreamTelemetry) -> Unit,
  onStatusEvent: (ConnectionStatus, Long?, String) -> Unit,
  onSnapshotCaptured: (Bitmap) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val effectiveSub = camera.useSubStream || preferSubStream
  val streamUri = remember(camera, effectiveSub) {
    SecurityValidator.buildConnectionUri(camera, includeCredentials = true, useSubStream = effectiveSub)
  }

  var retryTrigger by remember { mutableIntStateOf(0) }
  var retryAttempt by remember { mutableIntStateOf(0) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var isBuffering by remember { mutableStateOf(true) }
  var connectStartMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

  val exoPlayer = remember(camera.id) {
    ExoPlayer.Builder(context).build()
  }

  DisposableEffect(exoPlayer) {
    onDispose {
      exoPlayer.release()
    }
  }

  LaunchedEffect(exoPlayer, camera.audioEnabled) {
    exoPlayer.volume = if (camera.audioEnabled) 1f else 0f
  }

  LaunchedEffect(streamUri, camera.rtspTransport, retryTrigger) {
    errorText = null
    isBuffering = true
    connectStartMs = System.currentTimeMillis()
    onTelemetryChanged(
      StreamTelemetry(
        statusLabel = if (retryAttempt > 0) "Ponawianie ($retryAttempt/$maxReconnectAttempts)..." else "Łączenie...",
        reconnectAttempt = retryAttempt,
        isPlaying = false,
        isRecordingSupported = false
      )
    )

    SecurityValidator.validateCleartextEndpoint(streamUri)?.let { message ->
      errorText = message
      isBuffering = false
      onTelemetryChanged(StreamTelemetry(statusLabel = "Połączenie zablokowane", errorDetail = message))
      onStatusEvent(ConnectionStatus.ERROR, null, message)
      return@LaunchedEffect
    }
    val mediaItem = MediaItem.fromUri(streamUri)
    if (streamUri.startsWith("rtsp://", ignoreCase = true) || streamUri.startsWith("rtsps://", ignoreCase = true)) {
      val factory = RtspMediaSource.Factory()
        .setTimeoutMs(5000L)
        .setForceUseRtpTcp(camera.rtspTransport == RtspTransport.TCP_INTERLEAVED)
      exoPlayer.setMediaSource(factory.createMediaSource(mediaItem))
    } else {
      exoPlayer.setMediaItem(mediaItem)
    }
    exoPlayer.prepare()
    exoPlayer.playWhenReady = true
  }

  DisposableEffect(exoPlayer, camera.id) {
    val listener = object : Player.Listener {
      override fun onPlaybackStateChanged(playbackState: Int) {
        when (playbackState) {
          Player.STATE_BUFFERING -> {
            isBuffering = true
            onTelemetryChanged(
              StreamTelemetry(
                statusLabel = "Buforowanie strumienia...",
                reconnectAttempt = retryAttempt,
                isPlaying = false
              )
            )
          }
          Player.STATE_READY -> {
            isBuffering = false
            val latency = (System.currentTimeMillis() - connectStartMs).coerceAtLeast(1L)
            retryAttempt = 0
            errorText = null
            val vs = exoPlayer.videoSize
            val res = if (vs.width > 0 && vs.height > 0) "${vs.width}×${vs.height}" else ""
            onTelemetryChanged(
              StreamTelemetry(
                statusLabel = "Transmisja na żywo",
                latencyMs = latency,
                resolutionLabel = res,
                isPlaying = true,
                isRecordingSupported = false
              )
            )
            onStatusEvent(ConnectionStatus.ONLINE, latency, "Strumień Media3 gotowy ($res)")
          }
          Player.STATE_ENDED -> {
            isBuffering = false
            errorText = "Strumień został zakończony przez kamerę."
          }
          else -> Unit
        }
      }

      override fun onVideoSizeChanged(videoSize: VideoSize) {
        if (videoSize.width > 0 && videoSize.height > 0) {
          onTelemetryChanged(
            StreamTelemetry(
              statusLabel = "Transmisja na żywo",
              latencyMs = (System.currentTimeMillis() - connectStartMs).coerceAtLeast(1L),
              resolutionLabel = "${videoSize.width}×${videoSize.height}",
              isPlaying = true
            )
          )
        }
      }

      override fun onPlayerError(error: PlaybackException) {
        isBuffering = false
        val msg = error.localizedMessage ?: "Błąd dekodowania lub połączenia RTSP/HTTP"
        errorText = msg
        onTelemetryChanged(
          StreamTelemetry(
            statusLabel = "Błąd połączenia",
            reconnectAttempt = retryAttempt,
            isPlaying = false,
            errorDetail = msg
          )
        )
        onStatusEvent(ConnectionStatus.ERROR, null, msg)
      }
    }
    exoPlayer.addListener(listener)
    onDispose { exoPlayer.removeListener(listener) }
  }

  // Automatyczne ponawianie zerwanego połączenia
  LaunchedEffect(errorText, autoReconnectEnabled, retryAttempt) {
    if (errorText != null && autoReconnectEnabled && retryAttempt < maxReconnectAttempts) {
      val backoffMs = (2000L * (retryAttempt + 1)).coerceAtMost(10_000L)
      delay(backoffMs)
      retryAttempt++
      retryTrigger++
    }
  }

  controllerHandle.captureSnapshot = {
    textureViewRef?.bitmap?.let { onSnapshotCaptured(it) }
  }
  controllerHandle.reconnect = {
    retryAttempt = 0
    retryTrigger++
  }
  controllerHandle.toggleRecording = null

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(ObsidianVoid),
    contentAlignment = Alignment.Center
  ) {
    AndroidView(
      factory = { ctx ->
        TextureView(ctx).apply {
          layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
          )
          exoPlayer.setVideoTextureView(this)
          textureViewRef = this
        }
      },
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer { rotationZ = camera.rotationDegrees.toFloat() }
    )

    if (isBuffering && errorText == null) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = EmeraldLuxury, modifier = Modifier.size(40.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Nawiązywanie strumienia ${camera.protocol.name}...",
          style = MaterialTheme.typography.bodyMedium,
          color = MetatronSilverBright
        )
      }
    }

    if (errorText != null) {
      StreamErrorOverlay(
        message = errorText.orEmpty(),
        retryInfo = if (autoReconnectEnabled && retryAttempt < maxReconnectAttempts) {
          "Automatyczna próba ponowienia ($retryAttempt/$maxReconnectAttempts)..."
        } else null,
        onRetry = {
          retryAttempt = 0
          retryTrigger++
        }
      )
    }
  }
}

@Composable
private fun MjpegStreamSurface(
  camera: CameraDevice,
  autoReconnectEnabled: Boolean,
  maxReconnectAttempts: Int,
  preferSubStream: Boolean,
  controllerHandle: StreamControllerHandle,
  onTelemetryChanged: (StreamTelemetry) -> Unit,
  onStatusEvent: (ConnectionStatus, Long?, String) -> Unit,
  onSnapshotCaptured: (Bitmap) -> Unit,
  modifier: Modifier = Modifier
) {
  val effectiveSub = camera.useSubStream || preferSubStream
  val streamUrl = remember(camera, effectiveSub) {
    SecurityValidator.buildConnectionUri(camera, includeCredentials = false, useSubStream = effectiveSub)
  }
  val okHttp = remember(camera.pinnedTlsSha256, camera.allowSelfSignedTls) {
    TlsCertificateInspector.buildOkHttpClient(
      pinnedSha256 = camera.pinnedTlsSha256,
      allowSelfSigned = camera.allowSelfSignedTls,
      connectTimeoutSec = 6,
      readTimeoutSec = 10
    )
  }

  var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var retryTrigger by remember { mutableIntStateOf(0) }
  var retryAttempt by remember { mutableIntStateOf(0) }
  var reportedOnline by remember { mutableStateOf(false) }

  LaunchedEffect(streamUrl, retryTrigger) {
    errorText = null
    reportedOnline = false
    onTelemetryChanged(StreamTelemetry(statusLabel = "Łączenie HTTP MJPEG..."))
    MjpegStreamReader.streamMjpeg(
      client = okHttp,
      url = streamUrl,
      username = camera.username,
      password = camera.password,
      onFrame = { frame ->
        currentBitmap = frame.bitmap
        val res = "${frame.bitmap.width}×${frame.bitmap.height}"
        if (!reportedOnline) {
          reportedOnline = true
          retryAttempt = 0
          onStatusEvent(ConnectionStatus.ONLINE, frame.frameLatencyMs, "Aktywny strumień MJPEG ($res)")
        }
        onTelemetryChanged(
          StreamTelemetry(
            statusLabel = "MJPEG na żywo",
            latencyMs = frame.frameLatencyMs,
            fps = frame.fps,
            resolutionLabel = res,
            isPlaying = true
          )
        )
      },
      onError = { msg ->
        errorText = msg
        onTelemetryChanged(StreamTelemetry(statusLabel = "Błąd MJPEG", errorDetail = msg))
        onStatusEvent(ConnectionStatus.ERROR, null, msg)
      }
    )
  }

  LaunchedEffect(errorText, autoReconnectEnabled, retryAttempt) {
    if (errorText != null && autoReconnectEnabled && retryAttempt < maxReconnectAttempts) {
      delay((2000L * (retryAttempt + 1)).coerceAtMost(10_000L))
      retryAttempt++
      retryTrigger++
    }
  }

  controllerHandle.captureSnapshot = {
    currentBitmap?.let { onSnapshotCaptured(it) }
  }
  controllerHandle.reconnect = {
    retryAttempt = 0
    retryTrigger++
  }
  controllerHandle.toggleRecording = null

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(ObsidianVoid),
    contentAlignment = Alignment.Center
  ) {
    val bmp = currentBitmap
    if (bmp != null) {
      Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = camera.name,
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer { rotationZ = camera.rotationDegrees.toFloat() }
      )
    } else if (errorText == null) {
      CircularProgressIndicator(color = EmeraldLuxury)
    }

    if (errorText != null) {
      StreamErrorOverlay(
        message = errorText.orEmpty(),
        retryInfo = if (autoReconnectEnabled && retryAttempt < maxReconnectAttempts) {
          "Ponawianie połączenia ($retryAttempt/$maxReconnectAttempts)..."
        } else null,
        onRetry = {
          retryAttempt = 0
          retryTrigger++
        }
      )
    }
  }
}

@OptIn(ExperimentalCamera2Interop::class)
@Composable
private fun UsbCamera2Surface(
  camera: CameraDevice,
  controllerHandle: StreamControllerHandle,
  onTelemetryChanged: (StreamTelemetry) -> Unit,
  onStatusEvent: (ConnectionStatus, Long?, String) -> Unit,
  onSnapshotCaptured: (Bitmap) -> Unit,
  onVideoRecorded: (File, Long) -> Unit,
  onRecordingStateChanged: (Boolean) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var hasPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    )
  }
  val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    hasPermission = granted
  }

  var errorReason by remember { mutableStateOf<String?>(null) }
  var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
  var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
  var videoCaptureRef by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
  var activeRecording by remember { mutableStateOf<Recording?>(null) }
  var recordStartMs by remember { mutableLongStateOf(0L) }

  if (!hasPermission) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .background(ObsidianVoid)
        .padding(24.dp),
      contentAlignment = Alignment.Center
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.Usb, contentDescription = null, tint = MetatronGoldBright, modifier = Modifier.size(44.dp))
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = "Wymagane uprawnienie Aparat do obsługi kamery USB / Camera2",
          style = MaterialTheme.typography.titleMedium,
          color = MetatronSilverBright,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
          onClick = { permLauncher.launch(Manifest.permission.CAMERA) },
          colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury)
        ) {
          Text("Przyznaj dostęp do kamery")
        }
      }
    }
    return
  }

  LaunchedEffect(hasPermission, camera.camera2Id, previewViewRef) {
    val pv = previewViewRef ?: return@LaunchedEffect
    val providerFuture = ProcessCameraProvider.getInstance(context)
    providerFuture.addListener({
      runCatching {
        val provider = providerFuture.get()
        val availableExternal = provider.availableCameraInfos.firstOrNull { info ->
          val camId = Camera2CameraInfo.from(info).cameraId
          if (camera.camera2Id.isNotBlank()) camId == camera.camera2Id
          else info.lensFacing == CameraSelector.LENS_FACING_EXTERNAL
        }

        if (availableExternal == null) {
          errorReason = "Nie wykryto aktywnego strumienia Camera2 EXTERNAL dla podłączonej kamery USB. Upewnij się, że urządzenie USB UVC jest podpięte przez adapter OTG oraz wspierane przez system Android."
          onTelemetryChanged(StreamTelemetry(statusLabel = "Brak kamery USB Camera2", errorDetail = errorReason))
          return@runCatching
        }

        val selector = CameraSelector.Builder()
          .addCameraFilter { infos -> infos.filter { it == availableExternal } }
          .build()

        val preview = Preview.Builder().build().also {
          it.surfaceProvider = pv.surfaceProvider
        }
        val imageCapture = ImageCapture.Builder().build()
        val recorder = Recorder.Builder().build()
        val videoCapture = VideoCapture.withOutput(recorder)

        provider.unbindAll()
        provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, videoCapture)

        imageCaptureRef = imageCapture
        videoCaptureRef = videoCapture
        errorReason = null
        onTelemetryChanged(
          StreamTelemetry(
            statusLabel = "USB Camera2 aktywna",
            latencyMs = 15L,
            isPlaying = true,
            isRecordingSupported = true
          )
        )
        onStatusEvent(ConnectionStatus.ONLINE, 15L, "Aktywny strumień USB Camera2")
      }.onFailure { err ->
        errorReason = "Błąd uruchamiania kamery USB: ${err.message ?: "nieznany błąd HAL"}"
        onTelemetryChanged(StreamTelemetry(statusLabel = "Błąd USB Camera2", errorDetail = errorReason))
      }
    }, ContextCompat.getMainExecutor(context))
  }

  DisposableEffect(Unit) {
    onDispose {
      activeRecording?.stop()
    }
  }

  controllerHandle.captureSnapshot = {
    val bmp = previewViewRef?.bitmap
    if (bmp != null) {
      onSnapshotCaptured(bmp)
    } else {
      imageCaptureRef?.takePicture(
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageCapturedCallback() {
          override fun onCaptureSuccess(image: ImageProxy) {
            val converted = image.toBitmap()
            onSnapshotCaptured(converted)
            image.close()
          }

          override fun onError(exception: ImageCaptureException) = Unit
        }
      )
    }
  }

  controllerHandle.toggleRecording = {
    val current = activeRecording
    if (current != null) {
      current.stop()
      activeRecording = null
      onRecordingStateChanged(false)
    } else {
      val vc = videoCaptureRef
      if (vc != null) {
        val dir = File(context.filesDir, "recordings").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(dir, "Nagranie_USB_$stamp.mp4")
        val options = FileOutputOptions.Builder(outFile).build()
        recordStartMs = System.currentTimeMillis()
        activeRecording = vc.output.prepareRecording(context, options)
          .start(ContextCompat.getMainExecutor(context)) { event ->
            if (event is VideoRecordEvent.Finalize) {
              activeRecording = null
              onRecordingStateChanged(false)
              if (!event.hasError()) {
                val dur = (System.currentTimeMillis() - recordStartMs).coerceAtLeast(1000L)
                onVideoRecorded(outFile, dur)
              }
            }
          }
        onRecordingStateChanged(true)
      }
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(ObsidianVoid),
    contentAlignment = Alignment.Center
  ) {
    AndroidView(
      factory = { ctx ->
        PreviewView(ctx).apply {
          implementationMode = PreviewView.ImplementationMode.COMPATIBLE
          previewViewRef = this
        }
      },
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer { rotationZ = camera.rotationDegrees.toFloat() }
    )

    if (errorReason != null) {
      UnsupportedProtocolOverlay(
        title = "Kamera USB / OTG niedostępna",
        detail = errorReason.orEmpty()
      )
    }
  }
}

@Composable
private fun StreamErrorOverlay(
  message: String,
  retryInfo: String?,
  onRetry: () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xCC060A09))
      .padding(20.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Icon(
      imageVector = Icons.Rounded.LinkOff,
      contentDescription = "Błąd połączenia",
      tint = StatusError,
      modifier = Modifier.size(40.dp)
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = MetatronSilverBright,
      textAlign = TextAlign.Center
    )
    if (retryInfo != null) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = retryInfo,
        style = MaterialTheme.typography.labelMedium,
        color = MetatronGoldBright,
        textAlign = TextAlign.Center
      )
    }
    Spacer(modifier = Modifier.height(12.dp))
    Button(
      onClick = onRetry,
      colors = ButtonDefaults.buttonColors(containerColor = EmeraldLuxury)
    ) {
      Text("Połącz ponownie")
    }
  }
}

@Composable
private fun UnsupportedProtocolOverlay(
  title: String,
  detail: String,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .fillMaxSize()
      .background(ObsidianVoid)
      .padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Icon(
      imageVector = Icons.Rounded.VideocamOff,
      contentDescription = title,
      tint = MetatronGoldBright,
      modifier = Modifier.size(42.dp)
    )
    Spacer(modifier = Modifier.height(10.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      color = MetatronSilverBright,
      textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = detail,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center
    )
  }
}
