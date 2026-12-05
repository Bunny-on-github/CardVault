package com.example.offlinecardvault.domain.model

/**
 * Strictly synthetic placeholder cards for UI development, Compose previews,
 * and evaluation/testing. Never contains real payment-card numbers.
 */
object SyntheticDemoCards {
    fun sampleCards(): List<DebitCard> = listOf(
        DebitCard(
            id = 1L,
            cardholderName = "Avery Vance",
            bankName = "Northstar Community Bank",
            cardNetwork = CardNetwork.VISA,
            cardNumber = "4000000000000002",
            expiryMonth = 9,
            expiryYear = 2029,
            category = CardCategory.EVERYDAY,
            keyFeatures = listOf(
                "Zero foreign transaction fee",
                "Instant card freeze in banking app",
                "Contactless NFC enabled"
            ),
            rewards = "1.5% cashback on groceries and transit passes up to \$50/month."
        ),
        DebitCard(
            id = 2L,
            cardholderName = "Avery Vance",
            bankName = "Meridian Trust Financial",
            cardNetwork = CardNetwork.MASTERCARD,
            cardNumber = "5100000000000008",
            expiryMonth = 4,
            expiryYear = 2030,
            category = CardCategory.TRAVEL,
            keyFeatures = listOf(
                "Global ATM fee reimbursement",
                "Complimentary lounge pass (2/quarter)",
                "Chip & PIN priority"
            ),
            rewards = "2x points on international dining and rail bookings."
        ),
        DebitCard(
            id = 3L,
            cardholderName = "Jordan Mercer",
            bankName = "Harborview Credit Union",
            cardNetwork = CardNetwork.RUPAY,
            cardNumber = "6070000000000014",
            expiryMonth = 11,
            expiryYear = 2028,
            category = CardCategory.CASHBACK,
            keyFeatures = listOf(
                "Domestic utility bill autopay",
                "Daily ATM cap: \$1,000",
                "Zero annual maintenance fee"
            ),
            rewards = "5% cashback on weekend fuel and metro recharges."
        ),
        DebitCard(
            id = 4L,
            cardholderName = "Sloane Lin",
            bankName = "Cobalt Digital Bank",
            cardNetwork = CardNetwork.AMEX,
            cardNumber = "370000000000001",
            expiryMonth = 7,
            expiryYear = 2031,
            category = CardCategory.BUSINESS,
            keyFeatures = listOf(
                "Receipt tagging & export",
                "Virtual single-use card support",
                "Purchase protection 90 days"
            ),
            rewards = "1.25% flat rebate on software subscriptions and cloud tools."
        )
    )
}
