package com.example.watermeterreader.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.Consumer
import com.example.watermeterreader.repository.ConsumerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ConsumerViewModel @Inject constructor(
    private val consumerRepository: ConsumerRepository
) : ViewModel() {
    private val _consumer = MutableStateFlow<Consumer?>(null)
    var consumer = _consumer.asStateFlow()

    private val _consumerSuggestions = MutableStateFlow<List<Consumer>>(emptyList())
    val consumerSuggestions = _consumerSuggestions.asStateFlow()

    fun searchConsumer(query: String, userAreaOffice: String, onResult: (Boolean) -> Unit) {
        if (query.isBlank()) {
            _consumer.value = null
            onResult(false)
            return
        }
        if (userAreaOffice.isBlank()) {
            Log.w("ConsumerViewModel", "User area office is blank. Cannot perform search.")
            _consumer.value = null
            onResult(false)
            return
        }
        viewModelScope.launch {
            val result = consumerRepository.searchConsumer(query, userAreaOffice)
            result.fold(
                onSuccess = { consumer ->
                    _consumer.value = consumer
                    onResult(true)
                },
                onFailure = { e ->
                    Log.e("ConsumerViewModel", "Error searching consumer", e)
                    _consumer.value = null
                    onResult(false)
                }
            )
        }
    }

    fun searchConsumerByAccountNumber(accountNumber: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = consumerRepository.getConsumerByAccountNumber(accountNumber)
            result.fold(
                onSuccess = { consumer ->
                    _consumer.value = consumer
                    onResult(true)
                },
                onFailure = { e ->
                    Log.e("ConsumerViewModel", "Error fetching consumer by account number", e)
                    _consumer.value = null
                    onResult(false)
                }
            )
        }
    }

    fun searchConsumerSuggestions(query: String, userAreaOffice: String) {
        if (userAreaOffice.isBlank()) {
            Log.w("ConsumerViewModel", "User area office is blank for suggestions.")
            _consumerSuggestions.value = emptyList()
            return
        }
        viewModelScope.launch {
            if (query.isBlank()) {
                _consumerSuggestions.value = emptyList()
                return@launch
            }
            val result = consumerRepository.searchConsumersByQuery(query, userAreaOffice)
            result.fold(
                onSuccess = { consumers ->
                    _consumerSuggestions.value = consumers
                    Log.d("ConsumerViewModel", "Fetched ${consumers.size} suggestions for query: $query")
                },
                onFailure = { e ->
                    Log.e("ConsumerViewModel", "Error fetching suggestions", e)
                    _consumerSuggestions.value = emptyList()
                }
            )
        }
    }

    fun selectConsumer(consumer: Consumer) {
        _consumer.value = consumer
        _consumerSuggestions.value = emptyList()
    }

    fun resetConsumer() {
        _consumer.value = null
        _consumerSuggestions.value = emptyList()
    }

    // New method to refresh consumer data
    fun refreshConsumer(accountNumber: String) {
        viewModelScope.launch {
            consumerRepository.refreshConsumerAfterSync(accountNumber).fold(
                onSuccess = { consumer ->
                    if (consumer != null) {
                        _consumer.value = consumer
                        Log.d("ConsumerViewModel", "Refreshed consumer $accountNumber with lastRecordedReading: ${consumer.lastRecordedReading}")
                    } else {
                        Log.w("ConsumerViewModel", "No consumer found for $accountNumber during refresh")
                    }
                },
                onFailure = { e ->
                    Log.e("ConsumerViewModel", "Error refreshing consumer $accountNumber", e)
                }
            )
        }
    }
}