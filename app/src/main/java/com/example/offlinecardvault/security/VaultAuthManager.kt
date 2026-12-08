package com.example.offlinecardvault.security

import javax.crypto.Cipher

sealed interface PinUnlockResult {
    data class Success(val vaultDbKey: ByteArray) : PinUnlockResult
    data class InvalidPin(val failedAttempts: Int, val lockoutMillis: Long) : PinUnlockResult
    data class LockedOut(val remainingMillis: Long) : PinUnlockResult
    data object NotEnrolled : PinUnlockResult
}

sealed interface BiometricPrepResult {
    data class Ready(val cipher: Cipher) : BiometricPrepResult
    data object NotEnabled : BiometricPrepResult
    data object Invalidated : BiometricPrepResult
}

sealed interface ChangePinResult {
    data object Success : ChangePinResult
    data object InvalidCurrentPin : ChangePinResult
    data class InvalidNewPin(val reason: String) : ChangePinResult
}

/**
 * Manages PIN enrolment (Argon2id + Android Keystore wrapping), PIN unlock with exponential
 * lockout, biometric CryptoObject gating, key invalidation recovery, and vault reset.
 */
class VaultAuthManager(
    private val store: AuthMetadataStore,
    private val hardwareWrapper: HardwareKeyWrapper,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {
    fun isEnrolled(): Boolean = store.load().isEnrolled

    fun isBiometricEnabled(): Boolean {
        val meta = store.load()
        return meta.isEnrolled && meta.biometricEnabled &&
            meta.bioWrappedDbKeyIv != null && meta.bioWrappedDbKeyCiphertext != null
    }

    fun getMetadata(): AuthMetadata = store.load()

    fun remainingLockoutMillis(): Long {
        val meta = store.load()
        return (meta.lockoutUntilEpochMillis - clockMillis()).coerceAtLeast(0L)
    }

    fun validatePinFormat(pinChars: CharArray): String? {
        if (pinChars.size < MIN_PIN_LENGTH || pinChars.size > MAX_PIN_LENGTH) {
            return "PIN must be $MIN_PIN_LENGTH to $MAX_PIN_LENGTH digits"
        }
        if (pinChars.any { !it.isDigit() }) {
            return "PIN must contain digits only"
        }
        return null
    }

    /**
     * Enrols the initial vault PIN, creates a 256-bit random SQLCipher DB key, wraps it with the
     * Argon2id KEK + Android Keystore hardware key, and returns the unlocked DB key for immediate use.
     */
    fun enrollPin(pinChars: CharArray): ByteArray {
        require(validatePinFormat(pinChars) == null) { "Invalid PIN format" }
        val dbKey = PinKdf.generateVaultDbKey()
        val salt = PinKdf.generateSalt()
        val derived = PinKdf.derive(pinChars, salt)
        return try {
            val innerWrapped = PinKdf.encryptWithKek(derived.kek, dbKey)
            val packet = EnvelopePacketCodec.encode(innerWrapped)
            val hwWrapped = try {
                hardwareWrapper.wrapPinEnvelope(packet)
            } finally {
                packet.wipe()
            }
            val current = store.load()
            store.save(
                current.copy(
                    isEnrolled = true,
                    pinSalt = salt,
                    pinVerifier = derived.verifier.copyOf(),
                    pinWrappedDbKeyIv = hwWrapped.iv,
                    pinWrappedDbKeyCiphertext = hwWrapped.ciphertext,
                    biometricEnabled = false,
                    bioWrappedDbKeyIv = null,
                    bioWrappedDbKeyCiphertext = null,
                    failedAttempts = 0,
                    lockoutUntilEpochMillis = 0L,
                    sqlcipherRawKeyMode = true
                )
            )
            dbKey
        } finally {
            derived.wipe()
        }
    }

    /**
     * Verifies the user's PIN using constant-time comparison and unwraps the 256-bit DB key.
     */
    fun unlockWithPin(pinChars: CharArray): PinUnlockResult {
        val meta = store.load()
        if (!meta.isEnrolled || meta.pinSalt == null || meta.pinVerifier == null ||
            meta.pinWrappedDbKeyIv == null || meta.pinWrappedDbKeyCiphertext == null
        ) {
            return PinUnlockResult.NotEnrolled
        }

        val now = clockMillis()
        if (now < meta.lockoutUntilEpochMillis) {
            return PinUnlockResult.LockedOut(meta.lockoutUntilEpochMillis - now)
        }

        val derived = PinKdf.derive(pinChars, meta.pinSalt)
        return try {
            if (!PinKdf.constantTimeEquals(derived.verifier, meta.pinVerifier)) {
                val nextFailures = meta.failedAttempts + 1
                val lockoutMs = computeBackoffMillis(nextFailures)
                store.save(
                    meta.copy(
                        failedAttempts = nextFailures,
                        lockoutUntilEpochMillis = if (lockoutMs > 0L) now + lockoutMs else 0L
                    )
                )
                return PinUnlockResult.InvalidPin(nextFailures, lockoutMs)
            }

            val packet = hardwareWrapper.unwrapPinEnvelope(
                EncryptedValue(meta.pinWrappedDbKeyIv, meta.pinWrappedDbKeyCiphertext)
            )
            val dbKey = try {
                val inner = EnvelopePacketCodec.decode(packet)
                PinKdf.decryptWithKek(derived.kek, inner)
            } finally {
                packet.wipe()
            }

            if (meta.failedAttempts != 0 || meta.lockoutUntilEpochMillis != 0L) {
                store.save(meta.copy(failedAttempts = 0, lockoutUntilEpochMillis = 0L))
            }
            PinUnlockResult.Success(dbKey)
        } finally {
            derived.wipe()
        }
    }

    /**
     * Prepares an initialized ENCRYPT cipher bound to the biometric-gated Keystore key for
     * `BiometricPrompt.CryptoObject` enrolment.
     */
    fun prepareBiometricEnrolmentCipher(): Cipher = hardwareWrapper.createBiometricEncryptCipher()

    /**
     * Completes biometric enrolment once `BiometricPrompt` succeeds with an authenticated [cipher].
     */
    fun completeBiometricEnrolment(cipher: Cipher, activeDbKey: ByteArray) {
        val ciphertext = cipher.doFinal(activeDbKey)
        val iv = cipher.iv
        val meta = store.load()
        store.save(
            meta.copy(
                biometricEnabled = true,
                bioWrappedDbKeyIv = iv,
                bioWrappedDbKeyCiphertext = ciphertext
            )
        )
    }

    /**
     * Prepares a DECRYPT cipher for `BiometricPrompt.CryptoObject`. If the biometric key was
     * invalidated by device biometric changes, clears the stale biometric envelope cleanly.
     */
    fun prepareBiometricUnlockCipher(): BiometricPrepResult {
        val meta = store.load()
        val iv = meta.bioWrappedDbKeyIv
        if (!meta.biometricEnabled || iv == null || meta.bioWrappedDbKeyCiphertext == null) {
            return BiometricPrepResult.NotEnabled
        }
        return try {
            BiometricPrepResult.Ready(hardwareWrapper.createBiometricDecryptCipher(iv))
        } catch (_: BiometricKeyInvalidatedException) {
            disableBiometricUnlock()
            BiometricPrepResult.Invalidated
        }
    }

    /**
     * Completes biometric unlock using the hardware-authenticated [cipher] returned in
     * `BiometricPrompt.AuthenticationResult.cryptoObject`.
     */
    fun completeBiometricUnlock(cipher: Cipher): ByteArray? {
        val meta = store.load()
        val ciphertext = meta.bioWrappedDbKeyCiphertext ?: return null
        return try {
            val dbKey = cipher.doFinal(ciphertext)
            if (meta.failedAttempts != 0 || meta.lockoutUntilEpochMillis != 0L) {
                store.save(meta.copy(failedAttempts = 0, lockoutUntilEpochMillis = 0L))
            }
            dbKey
        } catch (_: Exception) {
            null
        }
    }

    fun disableBiometricUnlock() {
        hardwareWrapper.deleteBiometricKey()
        val meta = store.load()
        store.save(
            meta.copy(
                biometricEnabled = false,
                bioWrappedDbKeyIv = null,
                bioWrappedDbKeyCiphertext = null
            )
        )
    }

    fun changePin(
        currentPinChars: CharArray,
        newPinChars: CharArray,
        activeDbKey: ByteArray
    ): ChangePinResult {
        val formatError = validatePinFormat(newPinChars)
        if (formatError != null) {
            return ChangePinResult.InvalidNewPin(formatError)
        }
        val meta = store.load()
        val currentSalt = meta.pinSalt ?: return ChangePinResult.InvalidCurrentPin
        val currentVerifier = meta.pinVerifier ?: return ChangePinResult.InvalidCurrentPin

        val verifyDerived = PinKdf.derive(currentPinChars, currentSalt)
        val validCurrent = try {
            PinKdf.constantTimeEquals(verifyDerived.verifier, currentVerifier)
        } finally {
            verifyDerived.wipe()
        }
        if (!validCurrent) {
            return ChangePinResult.InvalidCurrentPin
        }

        val newSalt = PinKdf.generateSalt()
        val newDerived = PinKdf.derive(newPinChars, newSalt)
        return try {
            val innerWrapped = PinKdf.encryptWithKek(newDerived.kek, activeDbKey)
            val packet = EnvelopePacketCodec.encode(innerWrapped)
            val hwWrapped = try {
                hardwareWrapper.wrapPinEnvelope(packet)
            } finally {
                packet.wipe()
            }
            store.save(
                meta.copy(
                    pinSalt = newSalt,
                    pinVerifier = newDerived.verifier.copyOf(),
                    pinWrappedDbKeyIv = hwWrapped.iv,
                    pinWrappedDbKeyCiphertext = hwWrapped.ciphertext,
                    failedAttempts = 0,
                    lockoutUntilEpochMillis = 0L
                )
            )
            ChangePinResult.Success
        } finally {
            newDerived.wipe()
        }
    }

    fun updateSecurityPreferences(autoLockTimeoutMillis: Long, lockOnScreenOff: Boolean) {
        val meta = store.load()
        store.save(
            meta.copy(
                autoLockTimeoutMillis = autoLockTimeoutMillis.coerceAtLeast(0L),
                lockOnScreenOff = lockOnScreenOff
            )
        )
    }

    fun updateSoundPreference(enabled: Boolean) {
        val meta = store.load()
        store.save(meta.copy(soundEffectsEnabled = enabled))
    }

    fun wipeAllAuthAndKeys() {
        hardwareWrapper.deleteAllVaultKeys()
        store.clear()
    }

    private fun computeBackoffMillis(failedAttempts: Int): Long = when {
        failedAttempts < MAX_ATTEMPTS_BEFORE_LOCKOUT -> 0L
        failedAttempts == 5 -> 30_000L
        failedAttempts == 6 -> 60_000L
        failedAttempts == 7 -> 120_000L
        else -> 300_000L
    }

    companion object {
        const val MIN_PIN_LENGTH = 4
        const val MAX_PIN_LENGTH = 12
        const val MAX_ATTEMPTS_BEFORE_LOCKOUT = 5
    }
}
