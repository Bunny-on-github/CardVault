package com.example.offlinecardvault

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.offlinecardvault.data.VaultCardRepository
import com.example.offlinecardvault.domain.model.CardValidator
import com.example.offlinecardvault.domain.model.DebitCard
import com.example.offlinecardvault.domain.model.SyntheticDemoCards
import com.example.offlinecardvault.security.AuthMetadata
import com.example.offlinecardvault.security.AuthMetadataStore
import com.example.offlinecardvault.security.EncryptedValue
import com.example.offlinecardvault.security.HardwareKeyWrapper
import com.example.offlinecardvault.security.VaultAuthManager
import com.example.offlinecardvault.security.VaultSessionManager
import com.example.offlinecardvault.ui.details.CardDetailsScreen
import com.example.offlinecardvault.ui.stack.CardStackScreen
import com.example.offlinecardvault.ui.stack.CardStackViewModel
import com.example.offlinecardvault.ui.theme.OfflineCardVaultTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import javax.crypto.Cipher

class VaultUiInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeRepository(initial: List<DebitCard>) : VaultCardRepository {
        private val _cards = MutableStateFlow(initial)
        override val cards: StateFlow<List<DebitCard>> = _cards
        override val isLoading: StateFlow<Boolean> = MutableStateFlow(false)
        override suspend fun addCard(card: DebitCard): Long = 0L
        override suspend fun updateCard(card: DebitCard) {}
        override suspend fun deleteCard(id: Long) {}
        override suspend fun getCard(id: Long): DebitCard? = _cards.value.firstOrNull { it.id == id }
        override suspend fun seedSyntheticDemoCards(): Int = _cards.value.size
        override fun closeAndClearState() {
            _cards.value = emptyList()
        }
    }

    private class DummyStore : AuthMetadataStore {
        var meta = AuthMetadata(isEnrolled = true)
        override fun load() = meta
        override fun save(metadata: AuthMetadata) { meta = metadata }
        override fun clear() { meta = AuthMetadata() }
    }

    private class DummyWrapper : HardwareKeyWrapper {
        override fun wrapPinEnvelope(envelopeBytes: ByteArray) = EncryptedValue(ByteArray(12), envelopeBytes)
        override fun unwrapPinEnvelope(value: EncryptedValue) = value.ciphertext
        override fun createBiometricEncryptCipher(): Cipher = throw UnsupportedOperationException()
        override fun createBiometricDecryptCipher(iv: ByteArray): Cipher = throw UnsupportedOperationException()
        override fun deleteBiometricKey() {}
        override fun deleteAllVaultKeys() {}
        override fun isCardKeyHardwareBacked() = false
    }

    @Test
    fun activeFrontCardShowsSummaryAndStackedCardsRemainMinimal() {
        val sampleCards = SyntheticDemoCards.sampleCards()
        val first = sampleCards.first()
        val second = sampleCards[1]
        val repo = FakeRepository(sampleCards)
        val session = VaultSessionManager(VaultAuthManager(DummyStore(), DummyWrapper()))
        val vm = CardStackViewModel(repo, session)
        var tappedCardId: Long? = null

        composeRule.setContent {
            OfflineCardVaultTheme {
                CardStackScreen(
                    viewModel = vm,
                    onCardSelected = { tappedCardId = it },
                    onAddCardClick = {},
                    onSettingsClick = {}
                )
            }
        }

        // Settled active front card displays brand, bank name, cardholder name, last 4 digits, expiry
        composeRule.onNodeWithText(first.cardholderName.uppercase()).assertIsDisplayed()
        composeRule.onNodeWithText(first.cardNetwork.displayName.uppercase()).assertIsDisplayed()
        composeRule.onNodeWithText(first.bankName).assertIsDisplayed()
        composeRule.onNodeWithText("•••• 0002").assertIsDisplayed()
        composeRule.onNodeWithText(first.formattedExpiry).assertIsDisplayed()

        // Stacked behind card does NOT display its bank name or masked number
        composeRule.onNodeWithText(second.bankName).assertDoesNotExist()
        composeRule.onNodeWithText("•••• 0008").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("${first.cardNetwork.displayName} card for ${first.cardholderName}")
            .performClick()
        assertEquals(first.id, tappedCardId)
    }

    @Test
    fun cardDetailsMasksCardNumberByDefaultAndTogglesReveal() {
        val sample = SyntheticDemoCards.sampleCards().first()
        val repo = FakeRepository(listOf(sample))

        composeRule.setContent {
            OfflineCardVaultTheme {
                CardDetailsScreen(
                    cardId = sample.id,
                    repository = repo,
                    onBack = {},
                    onEdit = {}
                )
            }
        }

        val masked = CardValidator.maskCardNumber(sample.cardNumber)
        val formatted = CardValidator.formatCardNumber(sample.cardNumber)

        composeRule.onNodeWithText(masked).assertIsDisplayed()
        composeRule.onNodeWithText(formatted).assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Reveal card number").performClick()
        composeRule.onNodeWithText(formatted).assertIsDisplayed()
    }
}
