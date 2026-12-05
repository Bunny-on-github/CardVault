package com.example.offlinecardvault.domain.model

/**
 * Decrypted in-memory representation of a personal debit card reference.
 *
 * Security invariant: CVV/CVC, ATM PINs, and magnetic-stripe equivalents are
 * intentionally absent and must never be stored persistently.
 */
data class DebitCard(
    val id: Long = 0L,
    val cardholderName: String,
    val bankName: String,
    val cardNetwork: CardNetwork,
    val cardNumber: String,
    val expiryMonth: Int,
    val expiryYear: Int,
    val category: CardCategory,
    val keyFeatures: List<String>,
    val rewards: String,
    val createdAtEpochMillis: Long = 0L,
    val updatedAtEpochMillis: Long = 0L
) {
    val formattedExpiry: String
        get() = "%02d/%02d".format(expiryMonth, expiryYear % 100)
}
