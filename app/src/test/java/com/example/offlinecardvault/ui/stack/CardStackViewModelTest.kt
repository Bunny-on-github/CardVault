package com.example.offlinecardvault.ui.stack

import com.example.offlinecardvault.data.VaultCardRepository
import com.example.offlinecardvault.domain.model.DebitCard
import com.example.offlinecardvault.domain.model.SyntheticDemoCards
import com.example.offlinecardvault.security.AuthMetadata
import com.example.offlinecardvault.security.AuthMetadataStore
import com.example.offlinecardvault.security.EncryptedValue
import com.example.offlinecardvault.security.HardwareKeyWrapper
import com.example.offlinecardvault.security.VaultAuthManager
import com.example.offlinecardvault.security.VaultSessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import javax.crypto.Cipher

@OptIn(ExperimentalCoroutinesApi::class)
class CardStackViewModelTest {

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
        override fun load() = AuthMetadata(isEnrolled = true)
        override fun save(metadata: AuthMetadata) {}
        override fun clear() {}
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

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `advanceCircular wraps around from last card to first without losing cards`() = runTest {
        val sample = SyntheticDemoCards.sampleCards()
        val repo = FakeRepository(sample)
        val session = VaultSessionManager(VaultAuthManager(DummyStore(), DummyWrapper()))
        val vm = CardStackViewModel(repo, session)

        assertEquals(0, vm.uiState.first().activeIndex)
        assertEquals(sample[0].id, vm.uiState.value.cardAtQueueOffset(0)?.id)
        assertEquals(sample[1].id, vm.uiState.value.cardAtQueueOffset(1)?.id)

        vm.advanceCircular()
        assertEquals(1, vm.uiState.first().activeIndex)
        // Old active card (0) is now at the back of the circular queue (offset 3)
        assertEquals(sample[1].id, vm.uiState.value.cardAtQueueOffset(0)?.id)
        assertEquals(sample[0].id, vm.uiState.value.cardAtQueueOffset(3)?.id)

        vm.advanceCircular() // 2
        vm.advanceCircular() // 3 (last)
        assertEquals(3, vm.uiState.first().activeIndex)

        vm.advanceCircular() // wraps back to 0
        assertEquals(0, vm.uiState.first().activeIndex)
        assertEquals(4, vm.uiState.value.cards.size)
    }

    @Test
    fun `expand collapse and selectCardAndCollapse reorganize circular queue`() = runTest {
        val sample = SyntheticDemoCards.sampleCards()
        val repo = FakeRepository(sample)
        val session = VaultSessionManager(VaultAuthManager(DummyStore(), DummyWrapper()))
        val vm = CardStackViewModel(repo, session)

        vm.expandSelector()
        assertTrue(vm.uiState.first().isExpanded)

        vm.collapseSelector()
        assertFalse(vm.uiState.first().isExpanded)

        vm.expandSelector()
        vm.selectCardAndCollapse(2)
        val state = vm.uiState.first()
        assertFalse(state.isExpanded)
        assertEquals(2, state.activeIndex)
        // Queue order from selected card (2) preserves circular order: 2, 3, 0, 1
        assertEquals(sample[2].id, state.cardAtQueueOffset(0)?.id)
        assertEquals(sample[3].id, state.cardAtQueueOffset(1)?.id)
        assertEquals(sample[0].id, state.cardAtQueueOffset(2)?.id)
        assertEquals(sample[1].id, state.cardAtQueueOffset(3)?.id)
        assertEquals(4, repo.cards.value.size)
    }

    @Test
    fun `firstNameOnly extracts only cardholder first name`() {
        assertEquals("Avery", firstNameOnly("Avery Vance"))
        assertEquals("Sloane", firstNameOnly("  Sloane   Lin "))
        assertEquals("", firstNameOnly("  "))
    }
}
