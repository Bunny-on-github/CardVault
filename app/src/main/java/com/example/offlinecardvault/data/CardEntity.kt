package com.example.offlinecardvault.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Every sensitive field is stored as ciphertext + its GCM IV.
 * Card number, holder name, expiry, issuer, category, features and rewards
 * must be encrypted by the repository before persistence.
 */
@Entity(tableName = "cards")
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val encryptedPayload: ByteArray,
    val iv: ByteArray,
    val createdAtEpochMillis: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CardEntity) return false
        return id == other.id &&
            encryptedPayload.contentEquals(other.encryptedPayload) &&
            iv.contentEquals(other.iv) &&
            createdAtEpochMillis == other.createdAtEpochMillis
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + encryptedPayload.contentHashCode()
        result = 31 * result + iv.contentHashCode()
        result = 31 * result + createdAtEpochMillis.hashCode()
        return result
    }
}
