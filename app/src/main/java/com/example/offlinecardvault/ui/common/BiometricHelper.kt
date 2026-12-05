package com.example.offlinecardvault.ui.common

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import javax.crypto.Cipher

object BiometricHelper {

    fun isStrongBiometricAvailable(context: Context): Boolean {
        return try {
            val manager = BiometricManager.from(context)
            manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
        } catch (_: Exception) {
            false
        }
    }

    fun launchCryptoPrompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        cipher: Cipher,
        onSucceeded: (Cipher) -> Unit,
        onErrorOrCancelled: (String) -> Unit
    ) {
        if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) || activity.isFinishing) {
            return
        }
        try {
            val executor = ContextCompat.getMainExecutor(activity)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val authenticatedCipher = result.cryptoObject?.cipher
                    if (authenticatedCipher != null) {
                        onSucceeded(authenticatedCipher)
                    } else {
                        onErrorOrCancelled("Biometric hardware did not return a cryptographic session")
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onErrorOrCancelled(errString.toString())
                }

                override fun onAuthenticationFailed() {
                    // System prompt keeps listening until success, cancellation, or lockout.
                }
            }

            val prompt = BiometricPrompt(activity, executor, callback)
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText(negativeButtonText)
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .setConfirmationRequired(false)
                .build()

            prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
        } catch (t: Throwable) {
            onErrorOrCancelled(t.message ?: "Biometric prompt unavailable")
        }
    }
}

tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
