package com.example.offlinecardvault.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class VaultAuthManagerTest {

    private class InMemoryAuthStore : AuthMetadataStore {
        private var current = AuthMetadata()
        override fun load(): AuthMetadata = current
        override fun save(metadata: AuthMetadata) {
            current = metadata
        }
        override fun clear() {
            current = AuthMetadata()
        }
    }

    private class FakeHardwareKeyWrapper : HardwareKeyWrapper {
        private val rng = SecureRandom()
        private var pinWrapKey = ByteArray(32).also { rng.nextBytes(it) }
        private var bioKey = ByteArray(32).also { rng.nextBytes(it) }
        var biometricInvalidated = false
        var keysDeleted = false

        override fun wrapPinEnvelope(envelopeBytes: ByteArray): EncryptedValue {
            val iv = ByteArray(12).also { rng.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(pinWrapKey, "AES"), GCMParameterSpec(128, iv))
            return EncryptedValue(iv, cipher.doFinal(envelopeBytes))
        }

        override fun unwrapPinEnvelope(value: EncryptedValue): ByteArray {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(pinWrapKey, "AES"), GCMParameterSpec(128, value.iv))
            return cipher.doFinal(value.ciphertext)
        }

        override fun createBiometricEncryptCipher(): Cipher {
            biometricInvalidated = false
            bioKey = ByteArray(32).also { rng.nextBytes(it) }
            val iv = ByteArray(12).also { rng.nextBytes(it) }
            return Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(bioKey, "AES"), GCMParameterSpec(128, iv))
            }
        }

        override fun createBiometricDecryptCipher(iv: ByteArray): Cipher {
            if (biometricInvalidated) {
                throw BiometricKeyInvalidatedException("Simulated enrollment change")
            }
            return Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(bioKey, "AES"), GCMParameterSpec(128, iv))
            }
        }

        override fun deleteBiometricKey() {
            bioKey.wipe()
        }

        override fun deleteAllVaultKeys() {
            keysDeleted = true
            pinWrapKey.wipe()
            bioKey.wipe()
        }

        override fun isCardKeyHardwareBacked(): Boolean = true
    }

    @Test
    fun `PIN enrolment never stores plaintext PIN and unlocks same DB key`() {
        val store = InMemoryAuthStore()
        val hw = FakeHardwareKeyWrapper()
        val manager = VaultAuthManager(store, hw)

        val enrolledKey = manager.enrollPin("258963".toCharArray())
        assertEquals(32, enrolledKey.size)
        assertTrue(manager.isEnrolled())

        val meta = store.load()
        assertFalse(String(meta.pinVerifier!!).contains("258963"))

        val unlockResult = manager.unlockWithPin("258963".toCharArray())
        assertTrue(unlockResult is PinUnlockResult.Success)
        assertArrayEquals(enrolledKey, (unlockResult as PinUnlockResult.Success).vaultDbKey)
    }

    @Test
    fun `exponential lockout blocks unlock after five failed attempts`() {
        var now = 1_000_000L
        val store = InMemoryAuthStore()
        val hw = FakeHardwareKeyWrapper()
        val manager = VaultAuthManager(store, hw, clockMillis = { now })

        manager.enrollPin("123456".toCharArray())

        repeat(4) { i ->
            val r = manager.unlockWithPin("000000".toCharArray())
            assertTrue(r is PinUnlockResult.InvalidPin)
            assertEquals(0L, (r as PinUnlockResult.InvalidPin).lockoutMillis)
            assertEquals(i + 1, r.failedAttempts)
        }

        val fifth = manager.unlockWithPin("000000".toCharArray()) as PinUnlockResult.InvalidPin
        assertEquals(30_000L, fifth.lockoutMillis)

        // Even correct PIN is rejected while locked out
        val blocked = manager.unlockWithPin("123456".toCharArray())
        assertTrue(blocked is PinUnlockResult.LockedOut)

        // After 31 seconds cooldown expires and correct PIN succeeds
        now += 31_000L
        val recovered = manager.unlockWithPin("123456".toCharArray())
        assertTrue(recovered is PinUnlockResult.Success)
    }

    @Test
    fun `changePin re-wraps existing DB key and invalidates old PIN`() {
        val store = InMemoryAuthStore()
        val hw = FakeHardwareKeyWrapper()
        val manager = VaultAuthManager(store, hw)

        val originalDbKey = manager.enrollPin("112233".toCharArray())
        val wrongCurrent = manager.changePin("999999".toCharArray(), "445566".toCharArray(), originalDbKey)
        assertTrue(wrongCurrent is ChangePinResult.InvalidCurrentPin)

        val ok = manager.changePin("112233".toCharArray(), "445566".toCharArray(), originalDbKey)
        assertTrue(ok is ChangePinResult.Success)

        assertTrue(manager.unlockWithPin("112233".toCharArray()) is PinUnlockResult.InvalidPin)
        val unlocked = manager.unlockWithPin("445566".toCharArray()) as PinUnlockResult.Success
        assertArrayEquals(originalDbKey, unlocked.vaultDbKey)
    }

    @Test
    fun `biometric enrolment, unlock, and invalidation fallback to PIN`() {
        val store = InMemoryAuthStore()
        val hw = FakeHardwareKeyWrapper()
        val manager = VaultAuthManager(store, hw)

        val dbKey = manager.enrollPin("654321".toCharArray())
        val encCipher = manager.prepareBiometricEnrolmentCipher()
        manager.completeBiometricEnrolment(encCipher, dbKey)
        assertTrue(manager.isBiometricEnabled())

        val prepOk = manager.prepareBiometricUnlockCipher() as BiometricPrepResult.Ready
        val bioUnlocked = manager.completeBiometricUnlock(prepOk.cipher)
        assertArrayEquals(dbKey, bioUnlocked)

        // Simulate device fingerprint change invalidating Keystore key
        hw.biometricInvalidated = true
        val prepInvalidated = manager.prepareBiometricUnlockCipher()
        assertTrue(prepInvalidated is BiometricPrepResult.Invalidated)
        assertFalse(manager.isBiometricEnabled())

        // PIN fallback still recovers the exact DB key
        val pinUnlocked = manager.unlockWithPin("654321".toCharArray()) as PinUnlockResult.Success
        assertArrayEquals(dbKey, pinUnlocked.vaultDbKey)
    }

    @Test
    fun `wipeAllAuthAndKeys deletes metadata and hardware keys`() {
        val store = InMemoryAuthStore()
        val hw = FakeHardwareKeyWrapper()
        val manager = VaultAuthManager(store, hw)

        manager.enrollPin("135790".toCharArray())
        manager.wipeAllAuthAndKeys()

        assertFalse(manager.isEnrolled())
        assertTrue(hw.keysDeleted)
    }
}
