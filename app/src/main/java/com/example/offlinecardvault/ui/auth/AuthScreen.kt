package com.example.offlinecardvault.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.offlinecardvault.security.VaultAuthManager
import com.example.offlinecardvault.ui.common.BiometricHelper
import com.example.offlinecardvault.ui.common.VaultIcons
import com.example.offlinecardvault.ui.common.findFragmentActivity
import kotlinx.coroutines.delay
import com.example.offlinecardvault.ui.theme.AmberWarn
import com.example.offlinecardvault.ui.theme.BlueAccent
import com.example.offlinecardvault.ui.theme.BlueAccentSoft
import com.example.offlinecardvault.ui.theme.BlueSubtleContainer
import com.example.offlinecardvault.ui.theme.CharcoalBorder
import com.example.offlinecardvault.ui.theme.CharcoalCard
import com.example.offlinecardvault.ui.theme.CharcoalElevated
import com.example.offlinecardvault.ui.theme.NavyDeep
import com.example.offlinecardvault.ui.theme.NavySurface
import com.example.offlinecardvault.ui.theme.RoseError
import com.example.offlinecardvault.ui.theme.TextMuted
import com.example.offlinecardvault.ui.theme.TextPrimary
import com.example.offlinecardvault.ui.theme.TextSecondary

@Composable
fun AuthScreen(
    viewModel: AuthViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = remember(context) { context.findFragmentActivity() }
    var autoPromptedThisSession by remember { mutableStateOf(false) }

    val launchBiometricUnlock = {
        val host = activity
        val cipher = viewModel.prepareBiometricUnlockCipher()
        if (host != null && cipher != null) {
            BiometricHelper.launchCryptoPrompt(
                activity = host,
                title = "Unlock Card Vault",
                subtitle = "Verify biometrics to decrypt vault key",
                negativeButtonText = "Use PIN",
                cipher = cipher,
                onSucceeded = { authedCipher ->
                    viewModel.onBiometricUnlockSucceeded(authedCipher)
                },
                onErrorOrCancelled = { msg ->
                    viewModel.onBiometricPromptError(msg)
                }
            )
        }
    }

    LaunchedEffect(uiState.mode, uiState.biometricEnabled, lifecycleOwner) {
        if (uiState.mode == AuthMode.UNLOCK && uiState.biometricEnabled && !autoPromptedThisSession) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                if (!autoPromptedThisSession) {
                    autoPromptedThisSession = true
                    delay(120L)
                    launchBiometricUnlock()
                }
            }
        }
        if (uiState.mode != AuthMode.UNLOCK) {
            autoPromptedThisSession = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(NavyDeep, NavySurface, NavyDeep)
                )
            )
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        if (uiState.mode == AuthMode.ENROL_BIOMETRIC_OFFER) {
            BiometricOfferContent(
                errorMessage = uiState.errorMessage,
                onEnableBiometrics = {
                    val host = activity
                    val cipher = viewModel.prepareBiometricEnrolCipher()
                    if (host != null && cipher != null) {
                        BiometricHelper.launchCryptoPrompt(
                            activity = host,
                            title = "Bind Biometric Key",
                            subtitle = "Authenticate to cryptographically protect your vault key",
                            negativeButtonText = "Skip",
                            cipher = cipher,
                            onSucceeded = { authedCipher ->
                                viewModel.onBiometricEnrolSucceeded(authedCipher)
                            },
                            onErrorOrCancelled = { msg ->
                                viewModel.onBiometricPromptError(msg)
                            }
                        )
                    }
                },
                onSkip = { viewModel.skipBiometricEnrolment() }
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(BlueSubtleContainer)
                            .border(1.dp, BlueAccent.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (uiState.mode == AuthMode.UNLOCK) Icons.Default.Lock else VaultIcons.Shield,
                            contentDescription = null,
                            tint = BlueAccentSoft,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = when (uiState.mode) {
                            AuthMode.ENROL_PIN -> "Create Vault PIN"
                            AuthMode.CONFIRM_PIN -> "Confirm Vault PIN"
                            AuthMode.UNLOCK -> "Offline Card Vault"
                            AuthMode.ENROL_BIOMETRIC_OFFER -> ""
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = when (uiState.mode) {
                            AuthMode.ENROL_PIN -> "Enter 4–8 digits. Never stored in plaintext."
                            AuthMode.CONFIRM_PIN -> "Re-enter your PIN to confirm."
                            AuthMode.UNLOCK -> "Enter your PIN or use biometrics to unlock."
                            AuthMode.ENROL_BIOMETRIC_OFFER -> ""
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    AnimatedVisibility(visible = uiState.biometricInvalidatedNotice) {
                        Surface(
                            color = CharcoalCard,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AmberWarn.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .padding(top = 14.dp)
                                .fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = VaultIcons.WarningAmber,
                                    contentDescription = null,
                                    tint = AmberWarn,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Device biometrics changed. Biometric key was invalidated—unlock with PIN to re-enable.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }

                // PIN Dots + Status
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PinDotsIndicator(
                        pinLength = uiState.enteredPin.length,
                        minDots = 6
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier.height(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            uiState.isBusy -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = BlueAccentSoft
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Deriving Argon2id key…",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextSecondary
                                    )
                                }
                            }

                            uiState.lockoutSecondsRemaining > 0L -> {
                                Text(
                                    text = "Locked out for ${uiState.lockoutSecondsRemaining}s",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = RoseError
                                )
                            }

                            uiState.errorMessage != null -> {
                                Text(
                                    text = uiState.errorMessage!!,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = RoseError,
                                    textAlign = TextAlign.Center
                                )
                            }

                            else -> {
                                Text(
                                    text = "Offline · AES-256-GCM · Keystore",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }

                // Numeric Keypad
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PinKeypad(
                        canSubmit = uiState.enteredPin.length >= VaultAuthManager.MIN_PIN_LENGTH &&
                            !uiState.isBusy && uiState.lockoutSecondsRemaining == 0L,
                        showBiometricButton = uiState.mode == AuthMode.UNLOCK && uiState.biometricEnabled,
                        onDigit = viewModel::appendDigit,
                        onBackspace = viewModel::backspace,
                        onSubmit = viewModel::submitPin,
                        onBiometricClick = launchBiometricUnlock
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (uiState.mode == AuthMode.CONFIRM_PIN) {
                            TextButton(onClick = viewModel::restartEnrolment) {
                                Text("Change first PIN", color = BlueAccentSoft)
                            }
                        } else if (uiState.mode == AuthMode.UNLOCK) {
                            TextButton(onClick = { viewModel.setShowResetVaultDialog(true) }) {
                                Text("Forgot PIN? Reset Vault", color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showResetVaultDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.setShowResetVaultDialog(false) },
            containerColor = CharcoalCard,
            title = {
                Text("Reset & Wipe Vault?", color = TextPrimary)
            },
            text = {
                Text(
                    "Because this vault is strictly offline with no cloud recovery, resetting your PIN permanently deletes all encrypted cards and Keystore keys.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmResetVault() },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseError, contentColor = NavyDeep)
                ) {
                    Text("Wipe Vault")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setShowResetVaultDialog(false) }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun BiometricOfferContent(
    errorMessage: String?,
    onEnableBiometrics: () -> Unit,
    onSkip: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(BlueSubtleContainer)
                .border(1.dp, BlueAccent.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = VaultIcons.Fingerprint,
                contentDescription = null,
                tint = BlueAccentSoft,
                modifier = Modifier.size(38.dp)
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "Enable Biometric Unlock?",
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Your fingerprint or face will cryptographically gate a dedicated Android Keystore key. Your PIN always remains available as a fallback.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.labelLarge,
                color = RoseError,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = onEnableBiometrics,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BlueAccent)
        ) {
            Text("Enable Biometric Unlock", fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onSkip,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, CharcoalBorder)
        ) {
            Text("Continue with PIN Only", color = TextSecondary)
        }
    }
}

@Composable
private fun PinDotsIndicator(
    pinLength: Int,
    minDots: Int
) {
    val totalDots = maxOf(minDots, pinLength)
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until totalDots) {
            val filled = i < pinLength
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (filled) BlueAccentSoft else CharcoalCard)
                    .border(
                        width = 1.5.dp,
                        color = if (filled) BlueAccentSoft else CharcoalBorder,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun PinKeypad(
    canSubmit: Boolean,
    showBiometricButton: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    onBiometricClick: () -> Unit
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9')
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { digit ->
                    KeypadNumberButton(digit = digit, onClick = { onDigit(digit) })
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBiometricButton) {
                KeypadIconButton(
                    icon = VaultIcons.Fingerprint,
                    contentDesc = "Unlock with Biometrics",
                    tint = BlueAccentSoft,
                    onClick = onBiometricClick
                )
            } else {
                KeypadIconButton(
                    icon = VaultIcons.Backspace,
                    contentDesc = "Delete digit",
                    tint = TextSecondary,
                    onClick = onBackspace
                )
            }

            KeypadNumberButton(digit = '0', onClick = { onDigit('0') })

            if (showBiometricButton) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KeypadIconButton(
                        icon = VaultIcons.Backspace,
                        contentDesc = "Delete digit",
                        tint = TextSecondary,
                        sizeDp = 52,
                        onClick = onBackspace
                    )
                    KeypadConfirmButton(enabled = canSubmit, sizeDp = 52, onClick = onSubmit)
                }
            } else {
                KeypadConfirmButton(enabled = canSubmit, sizeDp = 68, onClick = onSubmit)
            }
        }
    }
}

@Composable
private fun KeypadNumberButton(
    digit: Char,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(CharcoalCard)
            .border(1.dp, CharcoalBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = digit.toString(),
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary
        )
    }
}

@Composable
private fun KeypadIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    tint: androidx.compose.ui.graphics.Color,
    sizeDp: Int = 68,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(CharcoalElevated.copy(alpha = 0.7f))
            .border(1.dp, CharcoalBorder, CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = contentDesc },
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = contentDesc, tint = tint)
    }
}

@Composable
private fun KeypadConfirmButton(
    enabled: Boolean,
    sizeDp: Int = 68,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (enabled) BlueAccent else CharcoalCard.copy(alpha = 0.5f))
            .border(1.dp, if (enabled) BlueAccentSoft else CharcoalBorder, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = "Submit PIN" },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = "Submit PIN",
            tint = if (enabled) TextPrimary else TextMuted
        )
    }
}
