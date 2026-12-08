package com.example.offlinecardvault.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.offlinecardvault.audio.NoOpSoundEffectsPlayer
import com.example.offlinecardvault.audio.SoundEffectsPlayer
import com.example.offlinecardvault.data.EncryptedCardRepository
import com.example.offlinecardvault.security.ChangePinResult
import com.example.offlinecardvault.security.HardwareKeyWrapper
import com.example.offlinecardvault.security.VaultAuthManager
import com.example.offlinecardvault.security.VaultSessionManager
import com.example.offlinecardvault.security.wipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.crypto.Cipher

data class SettingsUiState(
    val biometricAvailable: Boolean = false,
    val biometricEnabled: Boolean = false,
    val autoLockTimeoutMillis: Long = 0L,
    val lockOnScreenOff: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    val isHardwareBacked: Boolean = false,
    val statusMessage: String? = null,
    val showChangePinDialog: Boolean = false,
    val changePinError: String? = null,
    val isChangingPin: Boolean = false,
    val showWipeConfirmDialog: Boolean = false
)

class SettingsViewModel(
    private val authManager: VaultAuthManager,
    private val sessionManager: VaultSessionManager,
    private val repository: EncryptedCardRepository,
    private val hardwareKeyWrapper: HardwareKeyWrapper,
    private val isBiometricHardwareReady: () -> Boolean,
    private val soundEffects: SoundEffectsPlayer = NoOpSoundEffectsPlayer
) : ViewModel() {

    private val _uiState = MutableStateFlow(loadState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private fun loadState(): SettingsUiState {
        val meta = authManager.getMetadata()
        return SettingsUiState(
            biometricAvailable = isBiometricHardwareReady(),
            biometricEnabled = authManager.isBiometricEnabled(),
            autoLockTimeoutMillis = meta.autoLockTimeoutMillis,
            lockOnScreenOff = meta.lockOnScreenOff,
            soundEffectsEnabled = meta.soundEffectsEnabled,
            isHardwareBacked = hardwareKeyWrapper.isCardKeyHardwareBacked()
        )
    }

    fun refresh() {
        _uiState.value = loadState()
    }

    fun prepareBiometricEnrolCipher(): Cipher? {
        return try {
            authManager.prepareBiometricEnrolmentCipher()
        } catch (_: Exception) {
            _uiState.update { it.copy(statusMessage = "Could not prepare biometric Keystore key.") }
            null
        }
    }

    fun completeBiometricEnrol(cipher: Cipher) {
        val dbKey = sessionManager.getActiveDbKeyCopy()
        if (dbKey == null) {
            _uiState.update { it.copy(statusMessage = "Session locked; unlock with PIN first.") }
            return
        }
        try {
            authManager.completeBiometricEnrolment(cipher, dbKey)
            _uiState.update {
                it.copy(
                    biometricEnabled = true,
                    statusMessage = "Biometric Keystore key enabled."
                )
            }
        } catch (_: Exception) {
            _uiState.update { it.copy(statusMessage = "Failed to save biometric envelope.") }
        } finally {
            dbKey.wipe()
        }
    }

    fun disableBiometric() {
        authManager.disableBiometricUnlock()
        _uiState.update {
            it.copy(
                biometricEnabled = false,
                statusMessage = "Biometric unlock disabled."
            )
        }
    }

    fun setAutoLockTimeout(timeoutMillis: Long) {
        val current = _uiState.value
        authManager.updateSecurityPreferences(timeoutMillis, current.lockOnScreenOff)
        _uiState.update { it.copy(autoLockTimeoutMillis = timeoutMillis) }
    }

    fun setLockOnScreenOff(enabled: Boolean) {
        val current = _uiState.value
        authManager.updateSecurityPreferences(current.autoLockTimeoutMillis, enabled)
        _uiState.update { it.copy(lockOnScreenOff = enabled) }
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        authManager.updateSoundPreference(enabled)
        soundEffects.setEnabled(enabled)
        if (enabled) {
            soundEffects.playCardTap()
        }
        _uiState.update { it.copy(soundEffectsEnabled = enabled) }
    }

    fun openChangePinDialog() {
        _uiState.update { it.copy(showChangePinDialog = true, changePinError = null) }
    }

    fun closeChangePinDialog() {
        _uiState.update { it.copy(showChangePinDialog = false, changePinError = null, isChangingPin = false) }
    }

    fun submitPinChange(currentPin: String, newPin: String, confirmPin: String) {
        if (newPin != confirmPin) {
            _uiState.update { it.copy(changePinError = "New PINs do not match.") }
            return
        }
        val dbKey = sessionManager.getActiveDbKeyCopy()
        if (dbKey == null) {
            _uiState.update { it.copy(changePinError = "Vault is locked.") }
            return
        }
        _uiState.update { it.copy(isChangingPin = true, changePinError = null) }

        viewModelScope.launch {
            val currentChars = currentPin.toCharArray()
            val newChars = newPin.toCharArray()
            val result = withContext(Dispatchers.Default) {
                try {
                    authManager.changePin(currentChars, newChars, dbKey)
                } finally {
                    currentChars.wipe()
                    newChars.wipe()
                    dbKey.wipe()
                }
            }
            when (result) {
                ChangePinResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isChangingPin = false,
                            showChangePinDialog = false,
                            changePinError = null,
                            statusMessage = "Vault PIN updated."
                        )
                    }
                }
                ChangePinResult.InvalidCurrentPin -> {
                    _uiState.update {
                        it.copy(
                            isChangingPin = false,
                            changePinError = "Current PIN is incorrect."
                        )
                    }
                }
                is ChangePinResult.InvalidNewPin -> {
                    _uiState.update {
                        it.copy(
                            isChangingPin = false,
                            changePinError = result.reason
                        )
                    }
                }
            }
        }
    }

    fun loadSyntheticDemoCards() {
        viewModelScope.launch {
            val count = repository.seedSyntheticDemoCards()
            _uiState.update { it.copy(statusMessage = "Added $count synthetic demo cards.") }
        }
    }

    fun lockVaultNow() {
        sessionManager.lock()
    }

    fun setShowWipeConfirmDialog(show: Boolean) {
        _uiState.update { it.copy(showWipeConfirmDialog = show) }
    }

    fun confirmWipeVault() {
        _uiState.update { it.copy(showWipeConfirmDialog = false) }
        repository.wipeAllData()
        authManager.wipeAllAuthAndKeys()
        sessionManager.lock()
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
