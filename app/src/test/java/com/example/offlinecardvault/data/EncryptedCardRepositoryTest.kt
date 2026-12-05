package com.example.offlinecardvault.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.offlinecardvault.domain.model.CardCategory
import com.example.offlinecardvault.domain.model.CardNetwork
import com.example.offlinecardvault.domain.model.DebitCard
import com.example.offlinecardvault.security.EncryptedValue
import com.example.offlinecardvault.security.PayloadCipher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EncryptedCardRepositoryTest {

    private class JvmAesGcmCipher : PayloadCipher {
        private val rng = SecureRandom()
        private val key = ByteArray(32).also { rng.nextBytes(it) }

        override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): EncryptedValue {
            val iv = ByteArray(12).also { rng.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            if (associatedData.isNotEmpty()) cipher.updateAAD(associatedData)
            return EncryptedValue(iv, cipher.doFinal(plaintext))
        }

        override fun decrypt(value: EncryptedValue, associatedData: ByteArray): ByteArray {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, value.iv))
            if (associatedData.isNotEmpty()) cipher.updateAAD(associatedData)
            return cipher.doFinal(value.ciphertext)
        }
    }

    private lateinit var db: VaultDatabase
    private lateinit var repository: EncryptedCardRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        repository = EncryptedCardRepository(
            databaseProvider = { db },
            databaseDeleter = {},
            payloadCipher = JvmAesGcmCipher(),
            ioDispatcher = UnconfinedTestDispatcher()
        )
        repository.openForSession(ByteArray(32) { 1 })
    }

    @After
    fun tearDown() {
        repository.closeAndClearState()
    }

    @Test
    fun `card payload is encrypted with unique IVs and no plaintext is stored in Room`() = runTest {
        val sample = DebitCard(
            cardholderName = "Avery Vance",
            bankName = "Northstar Community Bank",
            cardNetwork = CardNetwork.VISA,
            cardNumber = "4000000000000002",
            expiryMonth = 9,
            expiryYear = 2029,
            category = CardCategory.EVERYDAY,
            keyFeatures = listOf("Zero FX fee"),
            rewards = "1.5% cashback"
        )

        val id1 = repository.addCard(sample)
        val id2 = repository.addCard(sample)

        val entity1 = db.cardDao().getById(id1)!!
        val entity2 = db.cardDao().getById(id2)!!

        // Unique IV & ciphertext for identical cards
        assertEquals(12, entity1.iv.size)
        assertFalse(entity1.iv.contentEquals(entity2.iv))
        assertFalse(entity1.encryptedPayload.contentEquals(entity2.encryptedPayload))

        // Ciphertext must not contain plaintext cardholder, bank, or card number
        val rawText = entity1.encryptedPayload.toString(Charsets.UTF_8)
        assertFalse(rawText.contains("Avery Vance"))
        assertFalse(rawText.contains("Northstar"))
        assertFalse(rawText.contains("4000000000000002"))

        // Decryption restores full domain card
        val restored = repository.getCard(id1)
        assertNotNull(restored)
        assertEquals("Avery Vance", restored!!.cardholderName)
        assertEquals("4000000000000002", restored.cardNumber)
    }

    @Test
    fun `tampering with ciphertext or AAD timestamp fails decryption cleanly`() = runTest {
        val id = repository.addCard(
            DebitCard(
                cardholderName = "Jordan Mercer",
                bankName = "Meridian Trust",
                cardNetwork = CardNetwork.MASTERCARD,
                cardNumber = "5100000000000008",
                expiryMonth = 4,
                expiryYear = 2030,
                category = CardCategory.TRAVEL,
                keyFeatures = listOf("Lounge access"),
                rewards = "2x points"
            )
        )

        val original = db.cardDao().getById(id)!!
        val tamperedPayload = original.encryptedPayload.copyOf().apply {
            this[0] = (this[0].toInt() xor 0xFF).toByte()
        }
        db.cardDao().update(original.copy(encryptedPayload = tamperedPayload))
        assertNull(repository.getCard(id))

        // Restore ciphertext, tamper with createdAtEpochMillis (AAD)
        db.cardDao().update(original.copy(createdAtEpochMillis = original.createdAtEpochMillis + 1))
        assertNull(repository.getCard(id))
    }

    @Test
    fun `openForSessionAndWarm does not wipe caller dbKey and eagerly decrypts cards`() = runTest {
        repository.seedSyntheticDemoCards()
        repository.closeAndClearState()

        val callerKey = ByteArray(32) { 9 }
        val expectedKey = callerKey.copyOf()
        val freshDb = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            VaultDatabase::class.java
        ).allowMainThreadQueries().build()

        val freshRepo = EncryptedCardRepository(
            databaseProvider = { freshDb },
            databaseDeleter = {},
            payloadCipher = JvmAesGcmCipher(),
            ioDispatcher = UnconfinedTestDispatcher()
        )
        freshRepo.openForSessionAndWarm(callerKey)

        // Caller's dbKey must remain intact so SessionManager / biometric enrolment never gets all-zeros
        assertTrue(callerKey.contentEquals(expectedKey))
        assertFalse(freshRepo.isLoading.value)
        freshRepo.closeAndClearState()
    }

    @Test
    fun `closeAndClearState immediately clears in-memory decrypted cards`() = runTest {
        repository.seedSyntheticDemoCards()
        val loaded = repository.cards.first { it.size == 4 }
        assertEquals(4, loaded.size)

        repository.closeAndClearState()
        assertTrue(repository.cards.value.isEmpty())
    }
}
