package com.example.offlinecardvault.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VaultLockStatus {
    NEEDS_ENROLMENT,
    LOCKED,
    UNLOCKED
}

/**
 * Coordinates the unlocked vault session in memory.
 *
 * Holds the unwrapped 256-bit SQLCipher database key strictly in RAM while unlocked and
 * zeroizes it immediately when the vault locks (manual lock, screen off, or background timeout).
 */
class VaultSessionManager(
    private val authManager: VaultAuthManager,
    private val onSessionLocked: () -> Unit = {},
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {
    private var activeDbKey: ByteArray? = null
    private var backgroundedAtMillis: Long? = null

    private val _lockStatus = MutableStateFlow(
        if (authManager.isEnrolled()) VaultLockStatus.LOCKED else VaultLockStatus.NEEDS_ENROLMENT
    )
    val lockStatus: StateFlow<VaultLockStatus> = _lockStatus.asStateFlow()

    private val _biometricInvalidatedNotice = MutableStateFlow(false)
    val biometricInvalidatedNotice: StateFlow<Boolean> = _biometricInvalidatedNotice.asStateFlow()

    @Synchronized
    fun refreshEnrolmentState() {
        if (activeDbKey != null) {
            _lockStatus.value = VaultLockStatus.UNLOCKED
        } else {
            _lockStatus.value =
                if (authManager.isEnrolled()) VaultLockStatus.LOCKED else VaultLockStatus.NEEDS_ENROLMENT
        }
    }

    @Synchronized
    fun unlockWithKey(dbKey: ByteArray) {
        activeDbKey?.wipe()
        activeDbKey = dbKey.copyOf()
        dbKey.wipe()
        backgroundedAtMillis = null
        _biometricInvalidatedNotice.value = false
        _lockStatus.value = VaultLockStatus.UNLOCKED
    }

    @Synchronized
    fun getActiveDbKeyCopy(): ByteArray? = activeDbKey?.copyOf()

    @Synchronized
    fun lock() {
        activeDbKey?.wipe()
        activeDbKey = null
        backgroundedAtMillis = null
        _lockStatus.value =
            if (authManager.isEnrolled()) VaultLockStatus.LOCKED else VaultLockStatus.NEEDS_ENROLMENT
        onSessionLocked()
    }

    fun markBiometricInvalidated() {
        _biometricInvalidatedNotice.value = true
    }

    fun clearBiometricInvalidatedNotice() {
        _biometricInvalidatedNotice.value = false
    }

    @Synchronized
    fun onAppBackgrounded() {
        if (_lockStatus.value != VaultLockStatus.UNLOCKED) return
        val timeout = authManager.getMetadata().autoLockTimeoutMillis
        if (timeout == 0L) {
            lock()
        } else {
            backgroundedAtMillis = clockMillis()
        }
    }

    @Synchronized
    fun onAppForegrounded() {
        if (_lockStatus.value != VaultLockStatus.UNLOCKED) return
        val bgAt = backgroundedAtMillis ?: return
        backgroundedAtMillis = null
        val timeout = authManager.getMetadata().autoLockTimeoutMillis
        if (clockMillis() - bgAt >= timeout) {
            lock()
        }
    }

    @Synchronized
    fun onScreenLocked() {
        if (_lockStatus.value != VaultLockStatus.UNLOCKED) return
        if (authManager.getMetadata().lockOnScreenOff) {
            lock()
        }
    }
}
