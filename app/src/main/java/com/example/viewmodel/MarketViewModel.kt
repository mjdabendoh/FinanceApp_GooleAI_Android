package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MarketRange
import com.example.data.MarketRepository
import com.example.data.StockQuote
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface MarketUiState {
    data object Loading : MarketUiState
    data class Success(
        val quotes: List<StockQuote>,
        val lastUpdatedMillis: Long,
        val refreshing: Boolean = false,
    ) : MarketUiState
    data class Error(val message: String) : MarketUiState
}

class MarketViewModel(
    private val repository: MarketRepository = MarketRepository(),
) : ViewModel() {

    private val _selectedRange = MutableStateFlow(MarketRange.ONE_MONTH)
    val selectedRange: StateFlow<MarketRange> = _selectedRange.asStateFlow()

    private val _marketState = MutableStateFlow<MarketUiState>(MarketUiState.Loading)
    val marketState: StateFlow<MarketUiState> = _marketState.asStateFlow()

    init {
        loadQuotes(MarketRange.ONE_MONTH)
    }

    fun selectRange(range: MarketRange) {
        if (_selectedRange.value == range && _marketState.value is MarketUiState.Success) return
        _selectedRange.value = range
        loadQuotes(range)
    }

    fun refresh() {
        loadQuotes(_selectedRange.value)
    }

    private fun loadQuotes(range: MarketRange) {
        viewModelScope.launch {
            val existing = _marketState.value
            if (existing is MarketUiState.Success) {
                _marketState.value = existing.copy(refreshing = true)
            } else {
                _marketState.value = MarketUiState.Loading
            }

            val result = repository.fetchTrackedShares(range)
            result.onSuccess { quotes ->
                _marketState.value = MarketUiState.Success(
                    quotes = quotes,
                    lastUpdatedMillis = System.currentTimeMillis(),
                    refreshing = false,
                )
            }.onFailure { error ->
                _marketState.value = MarketUiState.Error(
                    message = error.localizedMessage ?: "Unable to fetch live quotes from Yahoo Finance."
                )
            }
        }
    }
}
