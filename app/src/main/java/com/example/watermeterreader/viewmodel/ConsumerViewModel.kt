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

    // Search for consumer by name or meter serial number
    fun searchConsumer(query: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = consumerRepository.searchConsumer(query)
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

    // Search for consumer by account number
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

    fun searchConsumerSuggestions(query: String) {
        viewModelScope.launch {
            if (query.isBlank()) {
                _consumerSuggestions.value = emptyList()
                return@launch
            }
            val result = consumerRepository.searchConsumersByQuery(query)
            result.fold(
                onSuccess = { consumers ->
                    _consumerSuggestions.value = consumers
                    Log.d("ConsumerViewModel", "Fetched ${consumers.size} suggestions for query: $query")
                },
                onFailure = { e ->
                    Log.e("ConsumerViewModel viewmodel", "Error fetching suggestions", e)
                    _consumerSuggestions.value = emptyList()
                }
            )
        }
    }

    // Select a consumer from suggestions
    fun selectConsumer(consumer: Consumer) {
        _consumer.value = consumer
        _consumerSuggestions.value = emptyList() // Clear suggestions after selection
    }

    // Reset consumer data
    fun resetConsumer() {
        _consumer.value = null
        _consumerSuggestions.value = emptyList()
    }
}