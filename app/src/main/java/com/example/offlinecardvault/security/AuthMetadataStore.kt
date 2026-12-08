package com.example.offlinecardvault.security

import android.content.Context
import android.util.Base64
import java.nio.ByteBuffer

data class AuthMetadata(
    val isEnrolled: Boolean = false,
    val pinSalt: ByteArray? = null,
    val pinVerifier: ByteArray? = null,
    val pinWrappedDbKeyIv: ByteArray? = null,
    val pinWrappedDbKeyCiphertext: ByteArray? = null,
    val biometricEnabled: Boolean = false,
    val bioWrappedDbKeyIv: ByteArray? = null,
    val bioWrappedDbKeyCiphertext: ByteArray? = null,
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMillis: Long = 0L,
    val autoLockTimeoutMillis: Long = 0L,
    val lockOnScreenOff: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    val sqlcipherRawKeyMode: Boolean = false
)

interface AuthMetadataStore {
    fun load(): AuthMetadata
    fun save(metadata: AuthMetadata)
    fun clear()
}

/**
 * Persists non-secret authentication metadata (salt, Argon2id verifier, and encrypted
 * key-wrapping envelopes) in private SharedPreferences.
 */
class SharedPreferencesAuthStore(context: Context) : AuthMetadataStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): AuthMetadata = AuthMetadata(
        isEnrolled = prefs.getBoolean(KEY_ENROLLED, false),
        pinSalt = decode(prefs.getString(KEY_PIN_SALT, null)),
        pinVerifier = decode(prefs.getString(KEY_PIN_VERIFIER, null)),
        pinWrappedDbKeyIv = decode(prefs.getString(KEY_PIN_WRAP_IV, null)),
        pinWrappedDbKeyCiphertext = decode(prefs.getString(KEY_PIN_WRAP_CT, null)),
        biometricEnabled = prefs.getBoolean(KEY_BIO_ENABLED, false),
        bioWrappedDbKeyIv = decode(prefs.getString(KEY_BIO_WRAP_IV, null)),
        bioWrappedDbKeyCiphertext = decode(prefs.getString(KEY_BIO_WRAP_CT, null)),
        failedAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0),
        lockoutUntilEpochMillis = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L),
        autoLockTimeoutMillis = prefs.getLong(KEY_AUTO_LOCK_TIMEOUT, 0L),
        lockOnScreenOff = prefs.getBoolean(KEY_LOCK_ON_SCREEN_OFF, true),
        soundEffectsEnabled = prefs.getBoolean(KEY_SOUND_EFFECTS_ENABLED, true),
        sqlcipherRawKeyMode = prefs.getBoolean(KEY_SQLCIPHER_RAW_KEY, false)
    )

    override fun save(metadata: AuthMetadata) {
        prefs.edit()
            .putBoolean(KEY_ENROLLED, metadata.isEnrolled)
            .putString(KEY_PIN_SALT, encode(metadata.pinSalt))
            .putString(KEY_PIN_VERIFIER, encode(metadata.pinVerifier))
            .putString(KEY_PIN_WRAP_IV, encode(metadata.pinWrappedDbKeyIv))
            .putString(KEY_PIN_WRAP_CT, encode(metadata.pinWrappedDbKeyCiphertext))
            .putBoolean(KEY_BIO_ENABLED, metadata.biometricEnabled)
            .putString(KEY_BIO_WRAP_IV, encode(metadata.bioWrappedDbKeyIv))
            .putString(KEY_BIO_WRAP_CT, encode(metadata.bioWrappedDbKeyCiphertext))
            .putInt(KEY_FAILED_ATTEMPTS, metadata.failedAttempts)
            .putLong(KEY_LOCKOUT_UNTIL, metadata.lockoutUntilEpochMillis)
            .putLong(KEY_AUTO_LOCK_TIMEOUT, metadata.autoLockTimeoutMillis)
            .putBoolean(KEY_LOCK_ON_SCREEN_OFF, metadata.lockOnScreenOff)
            .putBoolean(KEY_SOUND_EFFECTS_ENABLED, metadata.soundEffectsEnabled)
            .putBoolean(KEY_SQLCIPHER_RAW_KEY, metadata.sqlcipherRawKeyMode)
            .commit()
    }

    override fun clear() {
        prefs.edit().clear().commit()
    }

    private fun encode(bytes: ByteArray?): String? =
        bytes?.let { Base64.encodeToString(it, Base64.NO_WRAP) }

    private fun decode(raw: String?): ByteArray? =
        raw?.let { Base64.decode(it, Base64.NO_WRAP) }

    companion object {
        private const val PREFS_NAME = "offline_card_vault_auth_meta"
        private const val KEY_ENROLLED = "enrolled"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_VERIFIER = "pin_verifier"
        private const val KEY_PIN_WRAP_IV = "pin_wrap_iv"
        private const val KEY_PIN_WRAP_CT = "pin_wrap_ct"
        private const val KEY_BIO_ENABLED = "bio_enabled"
        private const val KEY_BIO_WRAP_IV = "bio_wrap_iv"
        private const val KEY_BIO_WRAP_CT = "bio_wrap_ct"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until"
        private const val KEY_AUTO_LOCK_TIMEOUT = "auto_lock_timeout_ms"
        private const val KEY_LOCK_ON_SCREEN_OFF = "lock_on_screen_off"
        private const val KEY_SOUND_EFFECTS_ENABLED = "sound_effects_enabled"
        private const val KEY_SQLCIPHER_RAW_KEY = "sqlcipher_raw_key"
    }
}

/**
 * Encodes/decodes an inner [EncryptedValue] (12-byte GCM IV + ciphertext) before hardware wrapping.
 */
internal object EnvelopePacketCodec {
    fun encode(value: EncryptedValue): ByteArray {
        val buf = ByteBuffer.allocate(4 + value.iv.size + value.ciphertext.size)
        buf.putInt(value.iv.size)
        buf.put(value.iv)
        buf.put(value.ciphertext)
        return buf.array()
    }

    fun decode(bytes: ByteArray): EncryptedValue {
        val buf = ByteBuffer.wrap(bytes)
        val ivLen = buf.int
        require(ivLen in 12..32 && ivLen <= buf.remaining()) { "Malformed envelope packet" }
        val iv = ByteArray(ivLen).also { buf.get(it) }
        val ciphertext = ByteArray(buf.remaining()).also { buf.get(it) }
        return EncryptedValue(iv, ciphertext)
    }
}
