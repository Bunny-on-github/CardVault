package com.example.offlinecardvault.domain.model

enum class CardNetwork(
    val displayName: String,
    val badgeCode: String
) {
    VISA("Visa", "VISA"),
    MASTERCARD("Mastercard", "MC"),
    RUPAY("RuPay", "RUPAY"),
    AMEX("American Express", "AMEX"),
    DISCOVER("Discover", "DISC"),
    MAESTRO("Maestro", "MAESTRO"),
    OTHER("Other", "CARD");

    companion object {
        fun fromString(value: String): CardNetwork =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) || it.displayName.equals(value, ignoreCase = true) }
                ?: OTHER

        /**
         * Best-effort network suggestion from card prefix digits (offline IIN heuristic).
         */
        fun suggestFromCardNumber(digitsOnly: String): CardNetwork? {
            if (digitsOnly.isEmpty()) return null
            return when {
                digitsOnly.startsWith("4") -> VISA
                digitsOnly.startsWith("34") || digitsOnly.startsWith("37") -> AMEX
                digitsOnly.startsWith("60") || digitsOnly.startsWith("6521") || digitsOnly.startsWith("6522") -> RUPAY
                digitsOnly.startsWith("6011") || digitsOnly.startsWith("65") -> DISCOVER
                digitsOnly.startsWith("50") || digitsOnly.startsWith("56") || digitsOnly.startsWith("57") ||
                    digitsOnly.startsWith("58") || digitsOnly.startsWith("6304") || digitsOnly.startsWith("67") -> MAESTRO
                digitsOnly.length >= 2 -> {
                    val prefix2 = digitsOnly.take(2).toIntOrNull() ?: return null
                    val prefix4 = digitsOnly.take(4).toIntOrNull()
                    when {
                        prefix2 in 51..55 -> MASTERCARD
                        prefix4 != null && prefix4 in 2221..2720 -> MASTERCARD
                        else -> null
                    }
                }
                else -> null
            }
        }
    }
}
