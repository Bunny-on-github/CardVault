package com.example.offlinecardvault.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import com.example.offlinecardvault.ui.common.VaultIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.offlinecardvault.ui.common.BiometricHelper
import com.example.offlinecardvault.ui.common.findFragmentActivity
import com.example.offlinecardvault.ui.theme.BlueAccent
import com.example.offlinecardvault.ui.theme.BlueAccentSoft
import com.example.offlinecardvault.ui.theme.CharcoalBorder
import com.example.offlinecardvault.ui.theme.CharcoalCard
import com.example.offlinecardvault.ui.theme.CharcoalElevated
import com.example.offlinecardvault.ui.theme.EmeraldOk
import com.example.offlinecardvault.ui.theme.NavyDeep
import com.example.offlinecardvault.ui.theme.NavySurface
import com.example.offlinecardvault.ui.theme.RoseError
import com.example.offlinecardvault.ui.theme.TextMuted
import com.example.offlinecardvault.ui.theme.TextPrimary
import com.example.offlinecardvault.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    val timeoutOptions = remember {
        listOf(
            0L to "Immediate on background",
            30_000L to "30 seconds",
            60_000L to "1 minute",
            300_000L to "5 minutes"
        )
    }

    Scaffold(
        containerColor = NavyDeep,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = TextPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                },
                title = { Text("Vault Settings", style = MaterialTheme.typography.titleLarge) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(NavyDeep, NavySurface, NavyDeep)))
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (uiState.statusMessage != null) {
                Surface(
                    color = CharcoalElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BlueAccent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.clearStatusMessage() }
                ) {
                    Text(
                        text = uiState.statusMessage!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BlueAccentSoft,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Security Posture Summary
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CharcoalCard,
                border = BorderStroke(1.dp, CharcoalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "SECURITY STATUS",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                    SecurityCheckRow("Offline-only manifest (no INTERNET permission)")
                    SecurityCheckRow("Full DB encryption: SQLCipher AES-256")
                    SecurityCheckRow(
                        if (uiState.isHardwareBacked) {
                            "Payload encryption: AES-256-GCM (Hardware TEE/StrongBox)"
                        } else {
                            "Payload encryption: AES-256-GCM (Android Keystore)"
                        }
                    )
                    SecurityCheckRow("Screen capture & preview blocked (FLAG_SECURE)")
                    SecurityCheckRow("Backups & sensitive clipboard export disabled")
                }
            }

            // Authentication
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CharcoalCard,
                border = BorderStroke(1.dp, CharcoalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "AUTHENTICATION",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Biometric Unlock",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (uiState.biometricAvailable) {
                                    "Cryptographically gates Keystore access"
                                } else {
                                    "Strong biometrics unavailable on this device"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = uiState.biometricEnabled,
                            enabled = uiState.biometricAvailable,
                            onCheckedChange = { wantEnabled ->
                                if (wantEnabled) {
                                    val host = activity
                                    val cipher = viewModel.prepareBiometricEnrolCipher()
                                    if (host != null && cipher != null) {
                                        BiometricHelper.launchCryptoPrompt(
                                            activity = host,
                                            title = "Enable Biometric Unlock",
                                            subtitle = "Verify biometrics to bind Keystore key",
                                            negativeButtonText = "Cancel",
                                            cipher = cipher,
                                            onSucceeded = { authedCipher ->
                                                viewModel.completeBiometricEnrol(authedCipher)
                                            },
                                            onErrorOrCancelled = { }
                                        )
                                    }
                                } else {
                                    viewModel.disableBiometric()
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = TextPrimary,
                                checkedTrackColor = BlueAccent
                            )
                        )
                    }

                    OutlinedButton(
                        onClick = { viewModel.openChangePinDialog() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CharcoalBorder)
                    ) {
                        Icon(
                            imageVector = VaultIcons.KeyPin,
                            contentDescription = null,
                            tint = BlueAccentSoft,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Change Vault PIN", color = TextPrimary)
                    }
                }
            }

            // Auto-Lock Policy
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CharcoalCard,
                border = BorderStroke(1.dp, CharcoalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "SESSION & AUTO-LOCK",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lock on Screen Off",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Immediately lock when the device screen locks",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = uiState.lockOnScreenOff,
                            onCheckedChange = viewModel::setLockOnScreenOff,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = TextPrimary,
                                checkedTrackColor = BlueAccent
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tactile Sound Effects",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Subtle card slide, lift, and tap audio cues",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = uiState.soundEffectsEnabled,
                            onCheckedChange = viewModel::setSoundEffectsEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = TextPrimary,
                                checkedTrackColor = BlueAccent
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Background Timeout",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    timeoutOptions.forEach { (ms, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setAutoLockTimeout(ms) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = uiState.autoLockTimeoutMillis == ms,
                                onClick = { viewModel.setAutoLockTimeout(ms) },
                                colors = RadioButtonDefaults.colors(selectedColor = BlueAccentSoft)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }

                    Button(
                        onClick = { viewModel.lockVaultNow() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BlueAccent)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Lock Vault Now", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Testing & Danger Zone
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CharcoalCard,
                border = BorderStroke(1.dp, CharcoalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "VAULT DATA",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                    OutlinedButton(
                        onClick = { viewModel.loadSyntheticDemoCards() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CharcoalBorder)
                    ) {
                        Text("Add Synthetic Demo Cards", color = TextSecondary)
                    }
                    OutlinedButton(
                        onClick = { viewModel.setShowWipeConfirmDialog(true) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, RoseError.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = VaultIcons.DeleteOutline,
                            contentDescription = null,
                            tint = RoseError,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Wipe & Reset Vault", color = RoseError)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (uiState.showChangePinDialog) {
        ChangePinDialog(
            isBusy = uiState.isChangingPin,
            errorMessage = uiState.changePinError,
            onDismiss = { viewModel.closeChangePinDialog() },
            onSubmit = { curr, next, confirm ->
                viewModel.submitPinChange(curr, next, confirm)
            }
        )
    }

    if (uiState.showWipeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.setShowWipeConfirmDialog(false) },
            containerColor = CharcoalCard,
            title = { Text("Wipe All Vault Data?", color = TextPrimary) },
            text = {
                Text(
                    "This permanently deletes the encrypted database, all saved cards, PIN metadata, and Android Keystore keys.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmWipeVault() },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseError, contentColor = NavyDeep)
                ) {
                    Text("Wipe Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setShowWipeConfirmDialog(false) }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SecurityCheckRow(label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = EmeraldOk,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary
        )
    }
}

@Composable
private fun ChangePinDialog(
    isBusy: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String) -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }

    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = BlueAccent,
        unfocusedBorderColor = CharcoalBorder,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = BlueAccentSoft,
        unfocusedLabelColor = TextSecondary
    )

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = CharcoalCard,
        title = { Text("Change Vault PIN", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { currentPin = it.filter(Char::isDigit).take(12) },
                    label = { Text("Current PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    colors = colors
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter(Char::isDigit).take(12) },
                    label = { Text("New PIN (4–12 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    colors = colors
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { confirmPin = it.filter(Char::isDigit).take(12) },
                    label = { Text("Confirm New PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    colors = colors
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelLarge,
                        color = RoseError
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = { onSubmit(currentPin, newPin, confirmPin) },
                colors = ButtonDefaults.buttonColors(containerColor = BlueAccent)
            ) {
                Text(if (isBusy) "Updating…" else "Update PIN")
            }
        },
        dismissButton = {
            TextButton(enabled = !isBusy, onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
