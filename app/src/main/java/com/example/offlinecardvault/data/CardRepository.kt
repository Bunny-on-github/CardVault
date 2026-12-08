package com.example.offlinecardvault.data

import androidx.room.withTransaction
import com.example.offlinecardvault.domain.model.DebitCard
import com.example.offlinecardvault.domain.model.SyntheticDemoCards
import com.example.offlinecardvault.security.CardPayloadSerializer
import com.example.offlinecardvault.security.EncryptedValue
import com.example.offlinecardvault.security.PayloadCipher
import com.example.offlinecardvault.security.wipe
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

interface VaultCardRepository {
    val cards: StateFlow<List<DebitCard>>
    val isLoading: StateFlow<Boolean>
    suspend fun addCard(card: DebitCard): Long
    suspend fun updateCard(card: DebitCard)
    suspend fun deleteCard(id: Long)
    suspend fun getCard(id: Long): DebitCard?
    suspend fun seedSyntheticDemoCards(): Int
    fun closeAndClearState()
}

/**
 * Encrypts full card payloads with AES-256-GCM + unique random IV + authenticated metadata (AAD)
 * before storing in the SQLCipher-encrypted Room database, and clears decrypted in-memory state
 * immediately when locked.
 */
class EncryptedCardRepository(
    private val databaseProvider: (ByteArray) -> VaultDatabase,
    private val databaseDeleter: () -> Unit,
    private val payloadCipher: PayloadCipher,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : VaultCardRepository {

    private data class CachedDecryptedCard(
        val createdAtEpochMillis: Long,
        val iv: ByteArray,
        val ciphertext: ByteArray,
        val card: DebitCard
    )

    private val repoScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private var activeDatabase: VaultDatabase? = null
    private var observeJob: Job? = null
    private val decryptedCache = ConcurrentHashMap<Long, CachedDecryptedCard>()
    @Volatile
    private var sessionOpen: Boolean = false

    private val _cards = MutableStateFlow<List<DebitCard>>(emptyList())
    override val cards: StateFlow<List<DebitCard>> = _cards.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    override val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /**
     * Opens the encrypted database, verifies the passphrase eagerly by reading the initial
     * encrypted rows, and attaches the reactive Room observer.
     */
    suspend fun openForSessionAndWarm(dbKey: ByteArray) = withContext(ioDispatcher) {
        val keyCopy = dbKey.copyOf()
        try {
            openInternal(keyCopy, eagerWarm = true)
        } finally {
            keyCopy.wipe()
        }
    }

    @Synchronized
    fun openForSession(dbKey: ByteArray) {
        val keyCopy = dbKey.copyOf()
        try {
            openInternalSync(keyCopy)
        } finally {
            keyCopy.wipe()
        }
    }

    private suspend fun openInternal(keyCopy: ByteArray, eagerWarm: Boolean) {
        closeAndClearState()
        val db = databaseProvider(keyCopy)
        try {
            // Force SQLCipher PRAGMA key verification and initial query on IO dispatcher
            _isLoading.value = true
            val initialEntities = if (eagerWarm) db.cardDao().getAllOnce() else emptyList()
            val initialCards = initialEntities.mapNotNull { decryptEntityOrNull(it) }

            synchronized(this@EncryptedCardRepository) {
                activeDatabase = db
                sessionOpen = true
                if (eagerWarm) {
                    _cards.value = initialCards
                    _isLoading.value = false
                }
                observeJob = repoScope.launch {
                    db.cardDao().observeAll().collect { entities ->
                        if (!sessionOpen) return@collect
                        val decrypted = entities.mapNotNull { entity ->
                            decryptEntityOrNull(entity)
                        }
                        synchronized(this@EncryptedCardRepository) {
                            if (sessionOpen) {
                                _cards.value = decrypted
                                _isLoading.value = false
                            }
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            _isLoading.value = false
            db.close()
            throw t
        }
    }

    private fun openInternalSync(keyCopy: ByteArray) {
        closeAndClearState()
        val db = databaseProvider(keyCopy)
        activeDatabase = db
        sessionOpen = true
        _isLoading.value = true
        observeJob = repoScope.launch {
            db.cardDao().observeAll().collect { entities ->
                if (!sessionOpen) return@collect
                val decrypted = entities.mapNotNull { entity ->
                    decryptEntityOrNull(entity)
                }
                synchronized(this@EncryptedCardRepository) {
                    if (sessionOpen) {
                        _cards.value = decrypted
                        _isLoading.value = false
                    }
                }
            }
        }
    }

    @Synchronized
    override fun closeAndClearState() {
        sessionOpen = false
        observeJob?.cancel()
        observeJob = null
        decryptedCache.clear()
        _cards.value = emptyList()
        _isLoading.value = false
        activeDatabase?.close()
        activeDatabase = null
    }

    @Synchronized
    fun wipeAllData() {
        closeAndClearState()
        databaseDeleter()
    }

    override suspend fun addCard(card: DebitCard): Long = withContext(ioDispatcher) {
        val dao = requireDao()
        val now = clockMillis()
        val normalized = card.copy(
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now
        )
        val encrypted = encryptCard(normalized, createdAt = now)
        dao.insert(
            CardEntity(
                encryptedPayload = encrypted.ciphertext,
                iv = encrypted.iv,
                createdAtEpochMillis = now
            )
        )
    }

    override suspend fun updateCard(card: DebitCard) = withContext(ioDispatcher) {
        val dao = requireDao()
        val existing = dao.getById(card.id)
            ?: throw IllegalStateException("Card record not found")
        val now = clockMillis()
        val updated = card.copy(
            createdAtEpochMillis = existing.createdAtEpochMillis,
            updatedAtEpochMillis = now
        )
        val encrypted = encryptCard(updated, createdAt = existing.createdAtEpochMillis)
        dao.update(
            CardEntity(
                id = existing.id,
                encryptedPayload = encrypted.ciphertext,
                iv = encrypted.iv,
                createdAtEpochMillis = existing.createdAtEpochMillis
            )
        )
    }

    override suspend fun deleteCard(id: Long) = withContext(ioDispatcher) {
        requireDao().deleteById(id)
    }

    override suspend fun getCard(id: Long): DebitCard? = withContext(ioDispatcher) {
        val entity = requireDao().getById(id) ?: return@withContext null
        decryptEntityOrNull(entity)
    }

    override suspend fun seedSyntheticDemoCards(): Int = withContext(ioDispatcher) {
        val db = activeDatabase ?: throw IllegalStateException("Vault is locked")
        val dao = db.cardDao()
        val samples = SyntheticDemoCards.sampleCards()
        var inserted = 0
        db.withTransaction {
            samples.forEachIndexed { index, sample ->
                val ts = clockMillis() - (samples.size - index) * 1_000L
                val normalized = sample.copy(
                    id = 0L,
                    createdAtEpochMillis = ts,
                    updatedAtEpochMillis = ts
                )
                val encrypted = encryptCard(normalized, createdAt = ts)
                dao.insert(
                    CardEntity(
                        encryptedPayload = encrypted.ciphertext,
                        iv = encrypted.iv,
                        createdAtEpochMillis = ts
                    )
                )
                inserted++
            }
        }
        inserted
    }

    private fun encryptCard(card: DebitCard, createdAt: Long): EncryptedValue {
        val plaintext = CardPayloadSerializer.serialize(card)
        val aad = CardPayloadSerializer.buildAssociatedData(createdAt)
        return try {
            payloadCipher.encrypt(plaintext, aad)
        } finally {
            plaintext.wipe()
        }
    }

    private fun decryptEntityOrNull(entity: CardEntity): DebitCard? {
        val cached = decryptedCache[entity.id]
        if (cached != null &&
            cached.createdAtEpochMillis == entity.createdAtEpochMillis &&
            cached.iv.contentEquals(entity.iv) &&
            cached.ciphertext.contentEquals(entity.encryptedPayload)
        ) {
            return cached.card
        }
        return try {
            val aad = CardPayloadSerializer.buildAssociatedData(entity.createdAtEpochMillis)
            val plaintext = payloadCipher.decrypt(
                EncryptedValue(entity.iv, entity.encryptedPayload),
                aad
            )
            try {
                CardPayloadSerializer.deserialize(
                    id = entity.id,
                    createdAtEpochMillis = entity.createdAtEpochMillis,
                    plaintext = plaintext
                ).also { decoded ->
                    decryptedCache[entity.id] = CachedDecryptedCard(
                        createdAtEpochMillis = entity.createdAtEpochMillis,
                        iv = entity.iv.copyOf(),
                        ciphertext = entity.encryptedPayload.copyOf(),
                        card = decoded
                    )
                }
            } finally {
                plaintext.wipe()
            }
        } catch (_: Exception) {
            decryptedCache.remove(entity.id)
            null
        }
    }

    @Synchronized
    private fun requireDao(): CardDao =
        activeDatabase?.cardDao() ?: throw IllegalStateException("Vault is locked")
}
