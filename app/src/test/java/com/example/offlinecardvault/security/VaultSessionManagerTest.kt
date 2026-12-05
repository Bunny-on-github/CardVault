package com.example.offlinecardvault.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.Cipher

class VaultSessionManagerTest {

    private class StubStore : AuthMetadataStore {
        var meta = AuthMetadata(isEnrolled = true, autoLockTimeoutMillis = 0L, lockOnScreenOff = true)
        override fun load(): AuthMetadata = meta
        override fun save(metadata: AuthMetadata) { meta = metadata }
        override fun clear() { meta = AuthMetadata() }
    }

    private class StubWrapper : HardwareKeyWrapper {
        override fun wrapPinEnvelope(envelopeBytes: ByteArray) = EncryptedValue(ByteArray(12), envelopeBytes)
        override fun unwrapPinEnvelope(value: EncryptedValue) = value.ciphertext
        override fun createBiometricEncryptCipher(): Cipher = throw UnsupportedOperationException()
        override fun createBiometricDecryptCipher(iv: ByteArray): Cipher = throw UnsupportedOperationException()
        override fun deleteBiometricKey() {}
        override fun deleteAllVaultKeys() {}
        override fun isCardKeyHardwareBacked() = false
    }

    @Test
    fun `unlock stores key copy and lock zeroes key and triggers callback`() {
        val store = StubStore()
        val auth = VaultAuthManager(store, StubWrapper())
        var lockedCallbackCount = 0
        val session = VaultSessionManager(auth, onSessionLocked = { lockedCallbackCount++ })

        assertEquals(VaultLockStatus.LOCKED, session.lockStatus.value)

        val key = ByteArray(32) { (it + 1).toByte() }
        val expected = key.copyOf()
        session.unlockWithKey(key)

        // Provided key array is zeroized on handoff
        assertTrue(key.all { it == 0.toByte() })
        assertEquals(VaultLockStatus.UNLOCKED, session.lockStatus.value)
        assertArrayEquals(expected, session.getActiveDbKeyCopy())

        session.lock()
        assertEquals(VaultLockStatus.LOCKED, session.lockStatus.value)
        assertNull(session.getActiveDbKeyCopy())
        assertEquals(1, lockedCallbackCount)
    }

    @Test
    fun `background timeout locks immediately or after configured delay`() {
        var now = 10_000L
        val store = StubStore()
        val auth = VaultAuthManager(store, StubWrapper())
        val session = VaultSessionManager(auth, clockMillis = { now })

        // Immediate lock (timeout = 0)
        session.unlockWithKey(ByteArray(32) { 7 })
        session.onAppBackgrounded()
        assertEquals(VaultLockStatus.LOCKED, session.lockStatus.value)

        // 30s timeout: stays unlocked at 15s, locks at 35s
        store.meta = store.meta.copy(autoLockTimeoutMillis = 30_000L)
        session.unlockWithKey(ByteArray(32) { 7 })
        session.onAppBackgrounded()
        now += 15_000L
        session.onAppForegrounded()
        assertEquals(VaultLockStatus.UNLOCKED, session.lockStatus.value)

        session.onAppBackgrounded()
        now += 35_000L
        session.onAppForegrounded()
        assertEquals(VaultLockStatus.LOCKED, session.lockStatus.value)
    }

    @Test
    fun `screen off locks only when lockOnScreenOff is enabled`() {
        val store = StubStore()
        val auth = VaultAuthManager(store, StubWrapper())
        val session = VaultSessionManager(auth)

        store.meta = store.meta.copy(lockOnScreenOff = false)
        session.unlockWithKey(ByteArray(32) { 3 })
        session.onScreenLocked()
        assertEquals(VaultLockStatus.UNLOCKED, session.lockStatus.value)

        store.meta = store.meta.copy(lockOnScreenOff = true)
        session.onScreenLocked()
        assertEquals(VaultLockStatus.LOCKED, session.lockStatus.value)
    }
}
