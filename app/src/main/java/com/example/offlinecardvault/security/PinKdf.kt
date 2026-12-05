package com.example.offlinecardvault.security

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Salted, memory-hard Argon2id key derivation and standard AES-256-GCM envelope wrapping.
 */
object PinKdf {
    private const val SALT_BYTES = 16
    private const val KEK_BYTES = 32
    private const val VERIFIER_BYTES = 32
    private const val TOTAL_OUTPUT_BYTES = KEK_BYTES + VERIFIER_BYTES
    private const val MEMORY_KIB = 8192 // 8 MiB memory-hard cost tuned for responsive mobile unlock
    private const val ITERATIONS = 2
    private const val PARALLELISM = 1
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val PIN_ENVELOPE_AAD = "OCV|pin-envelope|v1".toByteArray(Charsets.UTF_8)
    private val secureRandom = SecureRandom()

    class DerivedPinMaterial(
        val kek: ByteArray,
        val verifier: ByteArray
    ) {
        fun wipe() {
            kek.wipe()
            verifier.wipe()
        }
    }

    fun generateSalt(): ByteArray = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }

    fun generateVaultDbKey(): ByteArray = ByteArray(32).also { secureRandom.nextBytes(it) }

    fun derive(pinChars: CharArray, salt: ByteArray): DerivedPinMaterial {
        val pinBytes = Charsets.UTF_8.encode(java.nio.CharBuffer.wrap(pinChars)).let { buf ->
            ByteArray(buf.remaining()).also { buf.get(it) }
        }
        val output = ByteArray(TOTAL_OUTPUT_BYTES)
        return try {
            val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withSalt(salt)
                .withMemoryAsKB(MEMORY_KIB)
                .withIterations(ITERATIONS)
                .withParallelism(PARALLELISM)
                .build()
            val generator = Argon2BytesGenerator()
            generator.init(params)
            generator.generateBytes(pinBytes, output, 0, output.size)

            DerivedPinMaterial(
                kek = output.copyOfRange(0, KEK_BYTES),
                verifier = output.copyOfRange(KEK_BYTES, TOTAL_OUTPUT_BYTES)
            )
        } finally {
            pinBytes.wipe()
            output.wipe()
        }
    }

    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean = MessageDigest.isEqual(a, b)

    fun encryptWithKek(kek: ByteArray, plaintext: ByteArray): EncryptedValue {
        val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
        val keySpec = SecretKeySpec(kek, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(PIN_ENVELOPE_AAD)
        return EncryptedValue(iv, cipher.doFinal(plaintext))
    }

    fun decryptWithKek(kek: ByteArray, encrypted: EncryptedValue): ByteArray {
        val keySpec = SecretKeySpec(kek, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, encrypted.iv))
        cipher.updateAAD(PIN_ENVELOPE_AAD)
        return cipher.doFinal(encrypted.ciphertext)
    }
}

fun ByteArray.wipe() {
    fill(0)
}

fun CharArray.wipe() {
    fill('\u0000')
}
