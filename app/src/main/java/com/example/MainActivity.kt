package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.fragment.app.FragmentActivity
import com.example.ui.KrisCamOwnerNotice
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
        var showOwnerNotice by remember { mutableStateOf(false) }
        Box(modifier = Modifier.fillMaxSize()) {
          KrisCamAppRoot(
            viewModel = viewModel,
            onRequestBiometricPrompt = { showBiometricDialog() }
          )
          TextButton(
            onClick = { showOwnerNotice = true },
            modifier = Modifier.align(Alignment.TopEnd)
          ) {
            Text("Autorstwo i regulamin")
          }
          if (showOwnerNotice) {
            KrisCamOwnerNotice(onDismiss = { showOwnerNotice = false })
          }
        }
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
