package com.example.offlinecardvault.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec

interface PayloadCipher {
    fun encrypt(plaintext: ByteArray, associatedData: ByteArray = ByteArray(0)): EncryptedValue
    fun decrypt(value: EncryptedValue, associatedData: ByteArray = ByteArray(0)): ByteArray
}

interface HardwareKeyWrapper {
    fun wrapPinEnvelope(envelopeBytes: ByteArray): EncryptedValue
    fun unwrapPinEnvelope(value: EncryptedValue): ByteArray
    fun createBiometricEncryptCipher(): Cipher
    fun createBiometricDecryptCipher(iv: ByteArray): Cipher
    fun deleteBiometricKey()
    fun deleteAllVaultKeys()
    fun isCardKeyHardwareBacked(): Boolean
}

data class EncryptedValue(
    val iv: ByteArray,
    val ciphertext: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EncryptedValue) return false
        return iv.contentEquals(other.iv) && ciphertext.contentEquals(other.ciphertext)
    }

    override fun hashCode(): Int = 31 * iv.contentHashCode() + ciphertext.contentHashCode()
}

/**
 * AES-256-GCM cryptography backed by non-exportable keys in Android Keystore.
 *
 * Manages three distinct Keystore keys:
 * 1. [CARD_PAYLOAD_ALIAS]: Non-exportable AES-256-GCM key for card payload encryption.
 * 2. [PIN_WRAP_ALIAS]: Non-exportable AES-256-GCM key binding the Argon2id-protected DB key envelope to device hardware.
 * 3. [BIOMETRIC_GATE_ALIAS]: Non-exportable AES-256-GCM key with `userAuthenticationRequired = true`
 *    cryptographically gated by BiometricPrompt [androidx.biometric.BiometricPrompt.CryptoObject].
 */
class CryptoManager : PayloadCipher, HardwareKeyWrapper {

    @Volatile
    private var cachedCardKey: SecretKey? = null

    @Volatile
    private var cachedPinWrapKey: SecretKey? = null

    private fun keyStore(): KeyStore =
        KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }

    private fun getOrCreateStandardAesKey(alias: String): SecretKey {
        when (alias) {
            CARD_PAYLOAD_ALIAS -> cachedCardKey?.let { return it }
            PIN_WRAP_ALIAS -> cachedPinWrapKey?.let { return it }
        }

        val ks = keyStore()
        (ks.getKey(alias, null) as? SecretKey)?.let { existing ->
            cacheStandardKey(alias, existing)
            return existing
        }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey().also { generated ->
            cacheStandardKey(alias, generated)
        }
    }

    private fun cacheStandardKey(alias: String, key: SecretKey) {
        when (alias) {
            CARD_PAYLOAD_ALIAS -> cachedCardKey = key
            PIN_WRAP_ALIAS -> cachedPinWrapKey = key
        }
    }

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): EncryptedValue {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateStandardAesKey(CARD_PAYLOAD_ALIAS))
        if (associatedData.isNotEmpty()) {
            cipher.updateAAD(associatedData)
        }
        return EncryptedValue(cipher.iv, cipher.doFinal(plaintext))
    }

    override fun decrypt(value: EncryptedValue, associatedData: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateStandardAesKey(CARD_PAYLOAD_ALIAS),
            GCMParameterSpec(GCM_TAG_BITS, value.iv)
        )
        if (associatedData.isNotEmpty()) {
            cipher.updateAAD(associatedData)
        }
        return cipher.doFinal(value.ciphertext)
    }

    override fun wrapPinEnvelope(envelopeBytes: ByteArray): EncryptedValue {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateStandardAesKey(PIN_WRAP_ALIAS))
        cipher.updateAAD(PIN_HW_AAD)
        return EncryptedValue(cipher.iv, cipher.doFinal(envelopeBytes))
    }

    override fun unwrapPinEnvelope(value: EncryptedValue): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateStandardAesKey(PIN_WRAP_ALIAS),
            GCMParameterSpec(GCM_TAG_BITS, value.iv)
        )
        cipher.updateAAD(PIN_HW_AAD)
        return cipher.doFinal(value.ciphertext)
    }

    /**
     * Generates a fresh biometric-gated AES-256-GCM key and returns an initialized ENCRYPT cipher
     * to pass into `BiometricPrompt.CryptoObject`.
     */
    override fun createBiometricEncryptCipher(): Cipher {
        deleteBiometricKey()
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        val builder = KeyGenParameterSpec.Builder(
            BIOMETRIC_GATE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }

        generator.init(builder.build())
        val key = generator.generateKey()
        return Cipher.getInstance(AES_GCM_TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, key)
        }
    }

    /**
     * Returns an initialized DECRYPT cipher for `BiometricPrompt.CryptoObject`, or throws
     * [BiometricKeyInvalidatedException] if the key was invalidated by biometric enrollment changes
     * or removed from Keystore.
     */
    override fun createBiometricDecryptCipher(iv: ByteArray): Cipher {
        val ks = keyStore()
        val key = try {
            ks.getKey(BIOMETRIC_GATE_ALIAS, null) as? SecretKey
        } catch (e: UnrecoverableKeyException) {
            throw BiometricKeyInvalidatedException("Biometric Keystore key is unrecoverable", e)
        } catch (e: Exception) {
            throw BiometricKeyInvalidatedException("Biometric Keystore key unavailable", e)
        } ?: throw BiometricKeyInvalidatedException("Biometric Keystore key is missing")

        return try {
            Cipher.getInstance(AES_GCM_TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            }
        } catch (e: KeyPermanentlyInvalidatedException) {
            throw BiometricKeyInvalidatedException("Biometric enrollment changed", e)
        } catch (e: UnrecoverableKeyException) {
            throw BiometricKeyInvalidatedException("Biometric Keystore key invalidated", e)
        } catch (e: Exception) {
            throw BiometricKeyInvalidatedException("Biometric cipher init failed", e)
        }
    }

    override fun deleteBiometricKey() {
        val ks = keyStore()
        if (ks.containsAlias(BIOMETRIC_GATE_ALIAS)) {
            ks.deleteEntry(BIOMETRIC_GATE_ALIAS)
        }
    }

    override fun deleteAllVaultKeys() {
        cachedCardKey = null
        cachedPinWrapKey = null
        val ks = keyStore()
        listOf(CARD_PAYLOAD_ALIAS, PIN_WRAP_ALIAS, BIOMETRIC_GATE_ALIAS).forEach { alias ->
            if (ks.containsAlias(alias)) {
                ks.deleteEntry(alias)
            }
        }
    }

    override fun isCardKeyHardwareBacked(): Boolean {
        return try {
            val ks = keyStore()
            val key = ks.getKey(CARD_PAYLOAD_ALIAS, null) as? SecretKey ?: return false
            val factory = SecretKeyFactory.getInstance(key.algorithm, ANDROID_KEY_STORE)
            val info = factory.getKeySpec(key, KeyInfo::class.java) as KeyInfo
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                info.securityLevel == KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT ||
                    info.securityLevel == KeyProperties.SECURITY_LEVEL_STRONGBOX
            } else {
                @Suppress("DEPRECATION")
                info.isInsideSecureHardware
            }
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128

        const val CARD_PAYLOAD_ALIAS = "offline_card_vault_aes_key"
        const val PIN_WRAP_ALIAS = "offline_card_vault_pin_wrap_key"
        const val BIOMETRIC_GATE_ALIAS = "offline_card_vault_biometric_gate_key"

        val BIOMETRIC_AAD: ByteArray = "OCV|bio-envelope|v1".toByteArray(Charsets.UTF_8)
        private val PIN_HW_AAD: ByteArray = "OCV|pin-hw|v1".toByteArray(Charsets.UTF_8)
    }
}

class BiometricKeyInvalidatedException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)
