package com.example.domain.streaming

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import com.example.security.SecurityValidator
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.InputStream

object MjpegStreamReader {

  data class FrameTelemetry(
    val bitmap: Bitmap,
    val fps: Float,
    val frameLatencyMs: Long
  )

  suspend fun streamMjpeg(
    client: OkHttpClient,
    url: String,
    username: String,
    password: String,
    onFrame: suspend (FrameTelemetry) -> Unit,
    onError: suspend (String) -> Unit
  ) = withContext(Dispatchers.IO) {
    try {
      SecurityValidator.validateCleartextEndpoint(url)?.let {
        onError(it)
        return@withContext
      }
      val reqBuilder = Request.Builder().url(url)
      if (username.isNotBlank()) {
        reqBuilder.header("Authorization", Credentials.basic(username, password))
      }
      client.newCall(reqBuilder.build()).execute().use { response ->
        if (!response.isSuccessful) {
          onError("Błąd serwera HTTP ${response.code}: ${response.message}")
          return@withContext
        }
        val contentType = response.header("Content-Type").orEmpty().lowercase()
        val body = response.body ?: run {
          onError("Pusta odpowiedź ze strumienia HTTP.")
          return@withContext
        }

        if (contentType.contains("image/jpeg") || contentType.contains("image/jpg")) {
          // Tryb cyklicznej migawki JPEG (snapshot polling)
          val initialBytes = body.bytes()
          BitmapFactory.decodeByteArray(initialBytes, 0, initialBytes.size)?.let { bmp ->
            onFrame(FrameTelemetry(bmp, fps = 2.0f, frameLatencyMs = 120L))
          }
          while (currentCoroutineContext().isActive) {
            delay(450)
            val t0 = System.currentTimeMillis()
            client.newCall(reqBuilder.build()).execute().use { snapResp ->
              if (snapResp.isSuccessful) {
                val snapBytes = snapResp.body?.bytes()
                if (snapBytes != null) {
                  val bmp = BitmapFactory.decodeByteArray(snapBytes, 0, snapBytes.size)
                  if (bmp != null) {
                    val lat = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                    onFrame(FrameTelemetry(bmp, fps = 2.0f, frameLatencyMs = lat))
                  }
                }
              }
            }
          }
        } else {
          // Strumień multipart/x-mixed-replace MJPEG (szukanie znaczników SOI 0xFF 0xD8 i EOI 0xFF 0xD9)
          readJpegFramesFromStream(body.byteStream(), onFrame)
        }
      }
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: Exception) {
      onError(e.message ?: "Przerwano połączenie ze strumieniem HTTP/MJPEG.")
    }
  }

  private suspend fun readJpegFramesFromStream(
    input: InputStream,
    onFrame: suspend (FrameTelemetry) -> Unit
  ) {
    val buffer = ByteArray(8192)
    val frameBuffer = ByteArrayOutputStream(64 * 1024)
    var inFrame = false
    var prevByte = -1
    var lastFrameTime = System.currentTimeMillis()
    var fpsSmooth = 0f

    while (currentCoroutineContext().isActive) {
      val read = input.read(buffer)
      if (read <= 0) break
      for (i in 0 until read) {
        val curr = buffer[i].toInt() and 0xFF
        if (!inFrame) {
          if (prevByte == 0xFF && curr == 0xD8) {
            frameBuffer.reset()
            frameBuffer.write(0xFF)
            frameBuffer.write(0xD8)
            inFrame = true
          }
        } else {
          frameBuffer.write(curr)
          if (prevByte == 0xFF && curr == 0xD9) {
            val bytes = frameBuffer.toByteArray()
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) {
              val now = System.currentTimeMillis()
              val delta = (now - lastFrameTime).coerceAtLeast(1L)
              lastFrameTime = now
              val instFps = 1000f / delta.toFloat()
              fpsSmooth = if (fpsSmooth == 0f) instFps else (fpsSmooth * 0.8f + instFps * 0.2f)
              onFrame(FrameTelemetry(bmp, fps = fpsSmooth, frameLatencyMs = delta))
            }
            inFrame = false
          }
        }
        prevByte = curr
      }
    }
  }
}
