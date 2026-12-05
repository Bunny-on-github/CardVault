package com.example.offlinecardvault.ui.stack

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.offlinecardvault.data.VaultCardRepository
import com.example.offlinecardvault.domain.model.DebitCard
import com.example.offlinecardvault.security.VaultSessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CardStackUiState(
    val cards: List<DebitCard> = emptyList(),
    val activeIndex: Int = 0,
    val isExpanded: Boolean = false,
    val isLoading: Boolean = true
) {
    val activeCard: DebitCard?
        get() = cards.getOrNull(activeIndex)

    /**
     * Returns the card at [queueOffset] steps ahead in the circular queue starting from [activeIndex].
     */
    fun cardAtQueueOffset(queueOffset: Int): DebitCard? {
        if (cards.isEmpty()) return null
        val index = realIndexAtQueueOffset(queueOffset)
        return cards[index]
    }

    fun realIndexAtQueueOffset(queueOffset: Int): Int {
        if (cards.isEmpty()) return 0
        val size = cards.size
        return ((activeIndex + queueOffset) % size + size) % size
    }
}

class CardStackViewModel(
    private val repository: VaultCardRepository,
    private val sessionManager: VaultSessionManager
) : ViewModel() {

    private val _activeIndex = MutableStateFlow(0)
    private val _isExpanded = MutableStateFlow(false)

    val uiState: StateFlow<CardStackUiState> = combine(
        repository.cards,
        repository.isLoading,
        _activeIndex,
        _isExpanded
    ) { cards, loading, index, expanded ->
        val safeIndex = if (cards.isEmpty()) 0 else index.coerceIn(0, cards.lastIndex)
        if (safeIndex != index) {
            _activeIndex.value = safeIndex
        }
        val safeExpanded = expanded && cards.isNotEmpty()
        if (safeExpanded != expanded) {
            _isExpanded.value = safeExpanded
        }
        CardStackUiState(
            cards = cards,
            activeIndex = safeIndex,
            isExpanded = safeExpanded,
            isLoading = loading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CardStackUiState(
            cards = repository.cards.value,
            activeIndex = 0,
            isExpanded = false,
            isLoading = repository.isLoading.value
        )
    )

    fun setActiveIndex(index: Int) {
        val size = repository.cards.value.size
        _activeIndex.value = if (size == 0) 0 else ((index % size) + size) % size
    }

    /**
     * Circular queue advance: moves the active card to the back of the queue and brings the
     * next card into focus (wraps from the last card back to the first).
     */
    fun advanceCircular() {
        val size = repository.cards.value.size
        if (size > 1) {
            _activeIndex.value = (_activeIndex.value + 1) % size
        }
    }

    fun expandSelector() {
        if (repository.cards.value.isNotEmpty()) {
            _isExpanded.value = true
        }
    }

    fun collapseSelector() {
        _isExpanded.value = false
    }

    /**
     * Selects a card from the expanded selector, reorganizing the circular queue so it becomes
     * the active card (preserving circular order for remaining cards), and collapses back to
     * normal card-stack view.
     */
    fun selectCardAndCollapse(realIndex: Int) {
        setActiveIndex(realIndex)
        _isExpanded.value = false
    }

    fun loadSyntheticDemoCards() {
        viewModelScope.launch {
            repository.seedSyntheticDemoCards()
            _activeIndex.value = 0
            _isExpanded.value = false
        }
    }

    fun lockVault() {
        _isExpanded.value = false
        sessionManager.lock()
    }
}
