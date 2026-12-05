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
    val isLoading: Boolean = true
) {
    val activeCard: DebitCard?
        get() = cards.getOrNull(activeIndex)
}

class CardStackViewModel(
    private val repository: VaultCardRepository,
    private val sessionManager: VaultSessionManager
) : ViewModel() {

    private val _activeIndex = MutableStateFlow(0)

    val uiState: StateFlow<CardStackUiState> = combine(
        repository.cards,
        repository.isLoading,
        _activeIndex
    ) { cards, loading, index ->
        val safeIndex = if (cards.isEmpty()) 0 else index.coerceIn(0, cards.lastIndex)
        if (safeIndex != index) {
            _activeIndex.value = safeIndex
        }
        CardStackUiState(
            cards = cards,
            activeIndex = safeIndex,
            isLoading = loading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CardStackUiState(
            cards = repository.cards.value,
            activeIndex = 0,
            isLoading = repository.isLoading.value
        )
    )

    fun setActiveIndex(index: Int) {
        val size = repository.cards.value.size
        _activeIndex.value = if (size == 0) 0 else index.coerceIn(0, size - 1)
    }

    fun nextCard() {
        val size = repository.cards.value.size
        if (_activeIndex.value < size - 1) {
            _activeIndex.value += 1
        }
    }

    fun previousCard() {
        if (_activeIndex.value > 0) {
            _activeIndex.value -= 1
        }
    }

    fun loadSyntheticDemoCards() {
        viewModelScope.launch {
            repository.seedSyntheticDemoCards()
            _activeIndex.value = 0
        }
    }

    fun lockVault() {
        sessionManager.lock()
    }
}
