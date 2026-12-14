package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.ui.navigation.KrisCamAppRoot
import com.example.ui.theme.KrisCamTheme
import com.example.ui.viewmodel.KrisCamViewModel

class MainActivity : FragmentActivity() {

  private val viewModel: KrisCamViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    lifecycle.addObserver(
      LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
          Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
          else -> Unit
        }
      }
    )

    setContent {
      KrisCamTheme {
        KrisCamAppRoot(
          viewModel = viewModel,
          onRequestBiometricPrompt = { showBiometricDialog() }
        )
      }
    }
  }

  private fun showBiometricDialog() {
    val canAuth = BiometricManager.from(this).canAuthenticate(
      BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
    )
    if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) return

    val executor = ContextCompat.getMainExecutor(this)
    val prompt = BiometricPrompt(
      this,
      executor,
      object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
          super.onAuthenticationSucceeded(result)
          viewModel.unlockSession()
        }
      }
    )

    val info = BiometricPrompt.PromptInfo.Builder()
      .setTitle(getString(R.string.biometric_title))
      .setSubtitle(getString(R.string.biometric_subtitle))
      .setNegativeButtonText(getString(R.string.biometric_negative))
      .setConfirmationRequired(false)
      .build()

    prompt.authenticate(info)
  }
}
