package com.example.offlinecardvault.security

import com.example.offlinecardvault.domain.model.CardCategory
import com.example.offlinecardvault.domain.model.CardNetwork
import com.example.offlinecardvault.domain.model.DebitCard
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Versioned payload serialization with authenticated metadata (AAD) for AES-256-GCM.
 */
object CardPayloadSerializer {
    const val CURRENT_SCHEMA_VERSION = 1

    private val json = Json {
        ignoreUnknownKeys = false
        encodeDefaults = true
    }

    @Serializable
    private data class CardPayloadV1(
        val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
        val cardholderName: String,
        val bankName: String,
        val cardNetwork: String,
        val cardNumber: String,
        val expiryMonth: Int,
        val expiryYear: Int,
        val category: String,
        val keyFeatures: List<String>,
        val rewards: String,
        val updatedAtEpochMillis: Long
    )

    fun buildAssociatedData(createdAtEpochMillis: Long, schemaVersion: Int = CURRENT_SCHEMA_VERSION): ByteArray =
        "OCV|v$schemaVersion|$createdAtEpochMillis".toByteArray(Charsets.UTF_8)

    fun serialize(card: DebitCard): ByteArray {
        val payload = CardPayloadV1(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            cardholderName = card.cardholderName.trim(),
            bankName = card.bankName.trim(),
            cardNetwork = card.cardNetwork.name,
            cardNumber = card.cardNumber.filter { it.isDigit() },
            expiryMonth = card.expiryMonth,
            expiryYear = card.expiryYear,
            category = card.category.name,
            keyFeatures = card.keyFeatures.map { it.trim() }.filter { it.isNotEmpty() },
            rewards = card.rewards.trim(),
            updatedAtEpochMillis = card.updatedAtEpochMillis
        )
        return json.encodeToString(payload).toByteArray(Charsets.UTF_8)
    }

    fun deserialize(
        id: Long,
        createdAtEpochMillis: Long,
        plaintext: ByteArray
    ): DebitCard {
        val decoded = json.decodeFromString<CardPayloadV1>(plaintext.toString(Charsets.UTF_8))
        require(decoded.schemaVersion == CURRENT_SCHEMA_VERSION) {
            "Unsupported card payload version: ${decoded.schemaVersion}"
        }
        return DebitCard(
            id = id,
            cardholderName = decoded.cardholderName,
            bankName = decoded.bankName,
            cardNetwork = CardNetwork.fromString(decoded.cardNetwork),
            cardNumber = decoded.cardNumber,
            expiryMonth = decoded.expiryMonth,
            expiryYear = decoded.expiryYear,
            category = CardCategory.fromString(decoded.category),
            keyFeatures = decoded.keyFeatures,
            rewards = decoded.rewards,
            createdAtEpochMillis = createdAtEpochMillis,
            updatedAtEpochMillis = decoded.updatedAtEpochMillis
        )
    }
}
