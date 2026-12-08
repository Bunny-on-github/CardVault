package com.example.offlinecardvault.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.offlinecardvault.audio.NoOpSoundEffectsPlayer
import com.example.offlinecardvault.audio.SoundEffectsPlayer
import com.example.offlinecardvault.data.EncryptedCardRepository
import com.example.offlinecardvault.security.BiometricPrepResult
import com.example.offlinecardvault.security.PinUnlockResult
import com.example.offlinecardvault.security.VaultAuthManager
import com.example.offlinecardvault.security.VaultLockStatus
import com.example.offlinecardvault.security.VaultSessionManager
import com.example.offlinecardvault.security.wipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.crypto.Cipher

enum class AuthMode {
    ENROL_PIN,
    CONFIRM_PIN,
    ENROL_BIOMETRIC_OFFER,
    UNLOCK
}

data class AuthUiState(
    val mode: AuthMode = AuthMode.UNLOCK,
    val enteredPin: String = "",
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val lockoutSecondsRemaining: Long = 0L,
    val biometricHardwareAvailable: Boolean = false,
    val biometricEnabled: Boolean = false,
    val biometricInvalidatedNotice: Boolean = false,
    val showResetVaultDialog: Boolean = false
)

class AuthViewModel(
    private val authManager: VaultAuthManager,
    private val sessionManager: VaultSessionManager,
    private val repository: EncryptedCardRepository,
    private val isBiometricHardwareReady: () -> Boolean,
    private val soundEffects: SoundEffectsPlayer = NoOpSoundEffectsPlayer
) : ViewModel() {

    private var firstPinChars: CharArray? = null
    private var lockoutTimerJob: Job? = null

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionManager.lockStatus.collect { status ->
                if (status != VaultLockStatus.UNLOCKED) {
                    refreshFromStore()
                }
            }
        }
        viewModelScope.launch {
            sessionManager.biometricInvalidatedNotice.collect { invalidated ->
                _uiState.update { it.copy(biometricInvalidatedNotice = invalidated) }
            }
        }
    }

    private fun buildInitialState(): AuthUiState {
        val enrolled = authManager.isEnrolled()
        val hwReady = isBiometricHardwareReady()
        val bioEnabled = enrolled && authManager.isBiometricEnabled() && hwReady
        val lockoutRem = (authManager.remainingLockoutMillis() + 999L) / 1000L
        return AuthUiState(
            mode = if (enrolled) AuthMode.UNLOCK else AuthMode.ENROL_PIN,
            biometricHardwareAvailable = hwReady,
            biometricEnabled = bioEnabled,
            lockoutSecondsRemaining = lockoutRem,
            biometricInvalidatedNotice = sessionManager.biometricInvalidatedNotice.value
        )
    }

    fun refreshFromStore() {
        clearTempPin()
        val hwReady = isBiometricHardwareReady()
        val enrolled = authManager.isEnrolled()
        val lockoutMs = authManager.remainingLockoutMillis()
        _uiState.update {
            it.copy(
                mode = if (enrolled) AuthMode.UNLOCK else AuthMode.ENROL_PIN,
                enteredPin = "",
                isBusy = false,
                errorMessage = null,
                biometricHardwareAvailable = hwReady,
                biometricEnabled = enrolled && authManager.isBiometricEnabled() && hwReady,
                lockoutSecondsRemaining = (lockoutMs + 999L) / 1000L
            )
        }
        if (lockoutMs > 0L) {
            startLockoutCountdown(lockoutMs)
        }
    }

    fun appendDigit(digit: Char) {
        if (_uiState.value.isBusy || _uiState.value.lockoutSecondsRemaining > 0L) return
        if (!digit.isDigit()) return
        val current = _uiState.value.enteredPin
        if (current.length >= VaultAuthManager.MAX_PIN_LENGTH) return
        _uiState.update {
            it.copy(
                enteredPin = current + digit,
                errorMessage = null
            )
        }
    }

    fun backspace() {
        if (_uiState.value.isBusy) return
        val current = _uiState.value.enteredPin
        if (current.isNotEmpty()) {
            _uiState.update {
                it.copy(enteredPin = current.dropLast(1), errorMessage = null)
            }
        }
    }

    fun submitPin() {
        val state = _uiState.value
        if (state.isBusy || state.lockoutSecondsRemaining > 0L) return
        val pinChars = state.enteredPin.toCharArray()
        val formatError = authManager.validatePinFormat(pinChars)
        if (formatError != null) {
            pinChars.wipe()
            _uiState.update { it.copy(errorMessage = formatError) }
            return
        }

        when (state.mode) {
            AuthMode.ENROL_PIN -> {
                firstPinChars?.wipe()
                firstPinChars = pinChars
                _uiState.update {
                    it.copy(
                        mode = AuthMode.CONFIRM_PIN,
                        enteredPin = "",
                        errorMessage = null
                    )
                }
            }

            AuthMode.CONFIRM_PIN -> {
                val expected = firstPinChars
                if (expected == null || !expected.contentEquals(pinChars)) {
                    pinChars.wipe()
                    _uiState.update {
                        it.copy(
                            enteredPin = "",
                            errorMessage = "PINs did not match. Try again."
                        )
                    }
                    return
                }
                expected.wipe()
                firstPinChars = null
                performEnrolment(pinChars)
            }

            AuthMode.UNLOCK -> {
                performPinUnlock(pinChars)
            }

            AuthMode.ENROL_BIOMETRIC_OFFER -> {
                pinChars.wipe()
            }
        }
    }

    fun restartEnrolment() {
        clearTempPin()
        _uiState.update {
            it.copy(
                mode = AuthMode.ENROL_PIN,
                enteredPin = "",
                errorMessage = null
            )
        }
    }

    private fun performEnrolment(pinChars: CharArray) {
        _uiState.update { it.copy(isBusy = true, enteredPin = "", errorMessage = null) }
        viewModelScope.launch {
            try {
                val dbKey = withContext(Dispatchers.Default) {
                    try {
                        authManager.enrollPin(pinChars)
                    } finally {
                        pinChars.wipe()
                    }
                }
                repository.openForSessionAndWarm(dbKey)
                val hwReady = isBiometricHardwareReady()
                if (hwReady) {
                    // Temporarily keep vault key while offering biometric enrolment
                    _uiState.update {
                        it.copy(
                            mode = AuthMode.ENROL_BIOMETRIC_OFFER,
                            isBusy = false,
                            biometricHardwareAvailable = true
                        )
                    }
                    pendingEnrolledDbKey?.wipe()
                    pendingEnrolledDbKey = dbKey
                } else {
                    sessionManager.unlockWithKey(dbKey)
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = "Could not initialize vault keys."
                    )
                }
            }
        }
    }

    private var pendingEnrolledDbKey: ByteArray? = null

    fun prepareBiometricEnrolCipher(): Cipher? {
        return try {
            authManager.prepareBiometricEnrolmentCipher()
        } catch (_: Exception) {
            _uiState.update { it.copy(errorMessage = "Biometric keystore setup failed.") }
            null
        }
    }

    fun onBiometricEnrolSucceeded(cipher: Cipher) {
        val key = pendingEnrolledDbKey ?: return
        try {
            authManager.completeBiometricEnrolment(cipher, key)
            pendingEnrolledDbKey = null
            sessionManager.unlockWithKey(key)
        } catch (_: Exception) {
            _uiState.update { it.copy(errorMessage = "Failed to bind biometric key. You can enable it later in Settings.") }
        }
    }

    fun skipBiometricEnrolment() {
        val key = pendingEnrolledDbKey ?: return
        pendingEnrolledDbKey = null
        sessionManager.unlockWithKey(key)
    }

    private fun performPinUnlock(pinChars: CharArray) {
        _uiState.update { it.copy(isBusy = true, enteredPin = "", errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                try {
                    authManager.unlockWithPin(pinChars)
                } finally {
                    pinChars.wipe()
                }
            }
            when (result) {
                is PinUnlockResult.Success -> {
                    try {
                        repository.openForSessionAndWarm(result.vaultDbKey)
                        sessionManager.unlockWithKey(result.vaultDbKey)
                        soundEffects.playVaultUnlock()
                        _uiState.update { it.copy(isBusy = false, errorMessage = null) }
                    } catch (_: Exception) {
                        result.vaultDbKey.wipe()
                        repository.closeAndClearState()
                        _uiState.update {
                            it.copy(
                                isBusy = false,
                                errorMessage = "Unable to open encrypted vault."
                            )
                        }
                    }
                }

                is PinUnlockResult.InvalidPin -> {
                    val remainingBeforeLock =
                        (VaultAuthManager.MAX_ATTEMPTS_BEFORE_LOCKOUT - result.failedAttempts).coerceAtLeast(0)
                    val msg = if (result.lockoutMillis > 0L) {
                        startLockoutCountdown(result.lockoutMillis)
                        "Too many incorrect attempts. Vault paused."
                    } else {
                        "Incorrect PIN ($remainingBeforeLock attempts before cooldown)"
                    }
                    _uiState.update { it.copy(isBusy = false, errorMessage = msg) }
                }

                is PinUnlockResult.LockedOut -> {
                    startLockoutCountdown(result.remainingMillis)
                    _uiState.update {
                        it.copy(isBusy = false, errorMessage = "Vault temporarily locked.")
                    }
                }

                PinUnlockResult.NotEnrolled -> {
                    _uiState.update {
                        it.copy(
                            mode = AuthMode.ENROL_PIN,
                            isBusy = false,
                            errorMessage = null
                        )
                    }
                }
            }
        }
    }

    fun prepareBiometricUnlockCipher(): Cipher? {
        return when (val prep = authManager.prepareBiometricUnlockCipher()) {
            is BiometricPrepResult.Ready -> prep.cipher
            BiometricPrepResult.Invalidated -> {
                sessionManager.markBiometricInvalidated()
                _uiState.update {
                    it.copy(
                        biometricEnabled = false,
                        biometricInvalidatedNotice = true,
                        errorMessage = null
                    )
                }
                null
            }
            BiometricPrepResult.NotEnabled -> {
                _uiState.update { it.copy(biometricEnabled = false) }
                null
            }
        }
    }

    fun onBiometricUnlockSucceeded(cipher: Cipher) {
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        viewModelScope.launch {
            var dbKey: ByteArray? = null
            try {
                dbKey = withContext(Dispatchers.Default) {
                    authManager.completeBiometricUnlock(cipher)
                }
                if (dbKey != null) {
                    repository.openForSessionAndWarm(dbKey)
                    sessionManager.unlockWithKey(dbKey)
                    soundEffects.playVaultUnlock()
                    _uiState.update { it.copy(isBusy = false, errorMessage = null) }
                } else {
                    authManager.disableBiometricUnlock()
                    sessionManager.markBiometricInvalidated()
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            biometricEnabled = false,
                            biometricInvalidatedNotice = true,
                            errorMessage = "Biometric key could not decrypt. Please unlock with PIN."
                        )
                    }
                }
            } catch (_: Throwable) {
                dbKey?.wipe()
                repository.closeAndClearState()
                authManager.disableBiometricUnlock()
                sessionManager.markBiometricInvalidated()
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        biometricEnabled = false,
                        biometricInvalidatedNotice = true,
                        errorMessage = "Biometric key reset. Please unlock once with your PIN."
                    )
                }
            }
        }
    }

    fun onBiometricPromptError(message: String) {
        if (message.isNotBlank() && !message.contains("Cancel", ignoreCase = true) &&
            !message.contains("Use PIN", ignoreCase = true)
        ) {
            _uiState.update { it.copy(errorMessage = message) }
        }
    }

    fun setShowResetVaultDialog(show: Boolean) {
        _uiState.update { it.copy(showResetVaultDialog = show) }
    }

    fun confirmResetVault() {
        clearTempPin()
        pendingEnrolledDbKey?.wipe()
        pendingEnrolledDbKey = null
        repository.wipeAllData()
        authManager.wipeAllAuthAndKeys()
        sessionManager.lock()
        refreshFromStore()
    }

    private fun startLockoutCountdown(durationMillis: Long) {
        lockoutTimerJob?.cancel()
        lockoutTimerJob = viewModelScope.launch {
            var remaining = (durationMillis + 999L) / 1000L
            while (remaining > 0L) {
                _uiState.update { it.copy(lockoutSecondsRemaining = remaining) }
                delay(1000L)
                remaining = (authManager.remainingLockoutMillis() + 999L) / 1000L
            }
            _uiState.update { it.copy(lockoutSecondsRemaining = 0L, errorMessage = null) }
        }
    }

    private fun clearTempPin() {
        firstPinChars?.wipe()
        firstPinChars = null
    }

    override fun onCleared() {
        clearTempPin()
        pendingEnrolledDbKey?.wipe()
        pendingEnrolledDbKey = null
        super.onCleared()
    }
}
