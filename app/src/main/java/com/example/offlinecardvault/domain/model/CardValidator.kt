package com.example.offlinecardvault.domain.model

data class CardDraft(
    val id: Long = 0L,
    val cardholderName: String = "",
    val bankName: String = "",
    val cardNetwork: CardNetwork = CardNetwork.VISA,
    val cardNumber: String = "",
    val expiryInput: String = "",
    val category: CardCategory = CardCategory.EVERYDAY,
    val keyFeaturesInput: String = "",
    val rewards: String = ""
)

data class CardValidationErrors(
    val cardholderName: String? = null,
    val bankName: String? = null,
    val cardNumber: String? = null,
    val expiry: String? = null
) {
    val hasErrors: Boolean
        get() = cardholderName != null || bankName != null || cardNumber != null || expiry != null
}

object CardValidator {
    fun normalizeDigits(input: String): String = input.filter { it.isDigit() }

    /**
     * Masks all digits except the last 4, grouped cleanly (4-6-5 for 15-digit cards, 4-4-4-4 otherwise).
     */
    fun maskCardNumber(cardNumber: String): String {
        val digits = normalizeDigits(cardNumber)
        if (digits.isEmpty()) return "••••"
        val lastFour = digits.takeLast(4)
        val maskedPrefixCount = (digits.length - lastFour.length).coerceAtLeast(0)
        val raw = "•".repeat(maskedPrefixCount) + lastFour
        return if (raw.length == 15) {
            "${raw.substring(0, 4)} ${raw.substring(4, 10)} ${raw.substring(10, 15)}"
        } else {
            raw.chunked(4).joinToString(" ")
        }
    }

    /**
     * Formats an unmasked card number into 4-digit groups (or 4-6-5 for 15-digit Amex).
     */
    fun formatCardNumber(cardNumber: String): String {
        val digits = normalizeDigits(cardNumber)
        if (digits.length == 15) {
            return buildString {
                append(digits.substring(0, 4))
                append(' ')
                append(digits.substring(4, 10))
                append(' ')
                append(digits.substring(10, 15))
            }
        }
        return digits.chunked(4).joinToString(" ")
    }

    fun parseExpiry(expiryInput: String): Pair<Int, Int>? {
        val clean = expiryInput.trim().replace("/", "")
        if (clean.length != 4 || !clean.all { it.isDigit() }) return null
        val month = clean.substring(0, 2).toIntOrNull() ?: return null
        val yearTwoDigits = clean.substring(2, 4).toIntOrNull() ?: return null
        if (month !in 1..12) return null
        return month to (2000 + yearTwoDigits)
    }

    fun parseKeyFeatures(raw: String): List<String> =
        raw.split('\n', ',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun validate(draft: CardDraft): CardValidationErrors {
        val nameError = if (draft.cardholderName.trim().length < 2) {
            "Enter the cardholder name"
        } else null

        val bankError = if (draft.bankName.trim().length < 2) {
            "Enter the issuing bank name"
        } else null

        val digits = normalizeDigits(draft.cardNumber)
        val numberError = when {
            digits.length < 12 || digits.length > 19 -> "Card number must be 12 to 19 digits"
            else -> null
        }

        val parsedExpiry = parseExpiry(draft.expiryInput)
        val expiryError = if (parsedExpiry == null) {
            "Enter expiry as MM/YY (01–12)"
        } else null

        return CardValidationErrors(
            cardholderName = nameError,
            bankName = bankError,
            cardNumber = numberError,
            expiry = expiryError
        )
    }
}
