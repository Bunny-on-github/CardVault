package com.example.offlinecardvault.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardValidatorTest {

    @Test
    fun `maskCardNumber masks all digits except last four`() {
        assertEquals("•••• •••• •••• 0002", CardValidator.maskCardNumber("4000000000000002"))
        assertEquals("•••• •••••• •0001", CardValidator.maskCardNumber("370000000000001"))
    }

    @Test
    fun `formatCardNumber formats 16 and 15 digit numbers cleanly`() {
        assertEquals("4000 0000 0000 0002", CardValidator.formatCardNumber("4000000000000002"))
        assertEquals("3700 000000 00001", CardValidator.formatCardNumber("370000000000001"))
    }

    @Test
    fun `parseExpiry validates MMYY bounds`() {
        assertEquals(9 to 2029, CardValidator.parseExpiry("09/29"))
        assertEquals(12 to 2030, CardValidator.parseExpiry("1230"))
        assertNull(CardValidator.parseExpiry("00/29"))
        assertNull(CardValidator.parseExpiry("13/29"))
        assertNull(CardValidator.parseExpiry("9/29"))
    }

    @Test
    fun `validate catches missing or invalid fields`() {
        val bad = CardDraft(
            cardholderName = "A",
            bankName = "",
            cardNumber = "1234",
            expiryInput = "15/99"
        )
        val errors = CardValidator.validate(bad)
        assertTrue(errors.hasErrors)
        assertNotNull(errors.cardholderName)
        assertNotNull(errors.bankName)
        assertNotNull(errors.cardNumber)
        assertNotNull(errors.expiry)

        val good = CardDraft(
            cardholderName = "Avery Vance",
            bankName = "Northstar Community Bank",
            cardNumber = "4000000000000002",
            expiryInput = "09/29"
        )
        assertFalse(CardValidator.validate(good).hasErrors)
    }

    @Test
    fun `network suggestion matches synthetic prefixes`() {
        assertEquals(CardNetwork.VISA, CardNetwork.suggestFromCardNumber("4000"))
        assertEquals(CardNetwork.MASTERCARD, CardNetwork.suggestFromCardNumber("5100"))
        assertEquals(CardNetwork.RUPAY, CardNetwork.suggestFromCardNumber("6070"))
        assertEquals(CardNetwork.AMEX, CardNetwork.suggestFromCardNumber("3700"))
    }
}
