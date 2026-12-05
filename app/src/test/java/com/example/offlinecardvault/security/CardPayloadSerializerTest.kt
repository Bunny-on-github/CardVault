package com.example.offlinecardvault.security

import com.example.offlinecardvault.domain.model.CardCategory
import com.example.offlinecardvault.domain.model.CardNetwork
import com.example.offlinecardvault.domain.model.DebitCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CardPayloadSerializerTest {

    @Test
    fun `serialize and deserialize round trips all card fields`() {
        val original = DebitCard(
            id = 7L,
            cardholderName = "Avery Vance",
            bankName = "Northstar Community Bank",
            cardNetwork = CardNetwork.VISA,
            cardNumber = "4000000000000002",
            expiryMonth = 9,
            expiryYear = 2029,
            category = CardCategory.TRAVEL,
            keyFeatures = listOf("Zero FX fee", "NFC contactless"),
            rewards = "2x points on rail bookings",
            createdAtEpochMillis = 1_700_000_000_000L,
            updatedAtEpochMillis = 1_700_000_500_000L
        )

        val encoded = CardPayloadSerializer.serialize(original)
        val jsonText = encoded.toString(Charsets.UTF_8)
        assertFalse(jsonText.contains("cvv", ignoreCase = true))
        assertFalse(jsonText.contains("cvc", ignoreCase = true))

        val decoded = CardPayloadSerializer.deserialize(
            id = original.id,
            createdAtEpochMillis = original.createdAtEpochMillis,
            plaintext = encoded
        )

        assertEquals(original, decoded)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `deserialize rejects unsupported schema version`() {
        val badVersion = """
            {"schemaVersion":99,"cardholderName":"A","bankName":"B","cardNetwork":"VISA",
            "cardNumber":"4000000000000002","expiryMonth":1,"expiryYear":2030,
            "category":"EVERYDAY","keyFeatures":[],"rewards":"","updatedAtEpochMillis":1}
        """.trimIndent().toByteArray()

        CardPayloadSerializer.deserialize(1L, 1L, badVersion)
    }

    @Test(expected = Exception::class)
    fun `deserialize rejects unknown fields such as cvv`() {
        val injectedCvv = """
            {"schemaVersion":1,"cardholderName":"A","bankName":"B","cardNetwork":"VISA",
            "cardNumber":"4000000000000002","expiryMonth":1,"expiryYear":2030,
            "category":"EVERYDAY","keyFeatures":[],"rewards":"","updatedAtEpochMillis":1,"cvv":"999"}
        """.trimIndent().toByteArray()

        CardPayloadSerializer.deserialize(1L, 1L, injectedCvv)
    }
}
