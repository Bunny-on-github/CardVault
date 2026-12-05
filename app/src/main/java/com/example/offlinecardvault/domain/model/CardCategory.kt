package com.example.offlinecardvault.domain.model

enum class CardCategory(val displayName: String) {
    EVERYDAY("Everyday"),
    REWARDS("Rewards"),
    TRAVEL("Travel"),
    CASHBACK("Cashback"),
    SAVINGS("Savings"),
    BUSINESS("Business"),
    OTHER("Other");

    companion object {
        fun fromString(value: String): CardCategory =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) || it.displayName.equals(value, ignoreCase = true) }
                ?: OTHER
    }
}
