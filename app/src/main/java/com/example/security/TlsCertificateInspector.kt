package com.example.security

import com.example.data.model.TlsCertificateSummary
import okhttp3.OkHttpClient
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

object TlsCertificateInspector {

  fun inspectServerCertificate(host: String, port: Int, timeoutMs: Int = 5000): Result<TlsCertificateSummary> {
    return runCatching {
      val cleanHost = host.trim().removePrefix("[").removeSuffix("]")
      val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
      })
      val sslContext = SSLContext.getInstance("TLS").apply {
        init(null, trustAll, SecureRandom())
      }
      val socket = sslContext.socketFactory.createSocket() as SSLSocket
      socket.use { sslSocket ->
        sslSocket.soTimeout = timeoutMs
        sslSocket.connect(java.net.InetSocketAddress(cleanHost, port), timeoutMs)
        sslSocket.startHandshake()
        val certs = sslSocket.session.peerCertificates
        val leaf = certs.firstOrNull() as? X509Certificate
          ?: throw CertificateException("Serwer nie przedstawił certyfikatu X.509.")

        val now = Date()
        val isValidNow = runCatching { leaf.checkValidity(now); true }.getOrDefault(false)
        val isSelfSigned = leaf.subjectX500Principal == leaf.issuerX500Principal
        val hostnameMatches = javax.net.ssl.HttpsURLConnection.getDefaultHostnameVerifier()
          .verify(cleanHost, sslSocket.session)
        val fingerprint = sha256Fingerprint(leaf)
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US).apply {
          timeZone = TimeZone.getTimeZone("UTC")
        }
        TlsCertificateSummary(
          subject = leaf.subjectX500Principal.name,
          issuer = leaf.issuerX500Principal.name,
          validFrom = df.format(leaf.notBefore),
          validUntil = df.format(leaf.notAfter),
          sha256Fingerprint = fingerprint,
          isSelfSigned = isSelfSigned,
          isValidNow = isValidNow,
          hostnameMatches = hostnameMatches
        )
      }
    }
  }

  fun buildOkHttpClient(
    pinnedSha256: String = "",
    allowSelfSigned: Boolean = false,
    connectTimeoutSec: Long = 8,
    readTimeoutSec: Long = 15
  ): OkHttpClient {
    val builder = OkHttpClient.Builder()
      .connectTimeout(connectTimeoutSec, TimeUnit.SECONDS)
      .readTimeout(readTimeoutSec, TimeUnit.SECONDS)

    if (pinnedSha256.isNotBlank() || allowSelfSigned) {
      val systemTm = defaultSystemTrustManager()
      val customTm = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
          systemTm.checkClientTrusted(chain, authType)
        }

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
          val leaf = chain?.firstOrNull()
            ?: throw CertificateException("Brak certyfikatu serwera.")
          if (pinnedSha256.isNotBlank()) {
            val actual = sha256Fingerprint(leaf)
            if (actual.equals(pinnedSha256.trim(), ignoreCase = true)) {
              return
            }
            throw CertificateException("Odcisk certyfikatu TLS nie zgadza się z przypiętym SHA-256.")
          }
          try {
            systemTm.checkServerTrusted(chain, authType)
          } catch (e: CertificateException) {
            if (!allowSelfSigned) throw e
            leaf.checkValidity()
          }
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = systemTm.acceptedIssuers
      }
      val sslContext = SSLContext.getInstance("TLS").apply {
        init(null, arrayOf(customTm), SecureRandom())
      }
      builder.sslSocketFactory(sslContext.socketFactory, customTm)
      if (allowSelfSigned || pinnedSha256.isNotBlank()) {
        builder.hostnameVerifier(HostnameVerifier { hostname, session ->
          val defaultOk = javax.net.ssl.HttpsURLConnection.getDefaultHostnameVerifier().verify(hostname, session)
          if (defaultOk) return@HostnameVerifier true
          val leaf = runCatching { session.peerCertificates.firstOrNull() as? X509Certificate }.getOrNull()
          pinnedSha256.isNotBlank() && leaf != null &&
            sha256Fingerprint(leaf).equals(pinnedSha256.trim(), ignoreCase = true)
        })
      }
    }
    return builder.build()
  }

  fun sha256Fingerprint(cert: X509Certificate): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
    return digest.joinToString(":") { "%02X".format(it) }
  }

  private fun defaultSystemTrustManager(): X509TrustManager {
    val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
    factory.init(null as java.security.KeyStore?)
    return factory.trustManagers.filterIsInstance<X509TrustManager>().first()
  }
}
