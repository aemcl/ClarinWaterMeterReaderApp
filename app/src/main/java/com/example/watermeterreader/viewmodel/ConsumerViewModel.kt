package com.example.watermeterreader.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.Consumer
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.toObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ConsumerViewModel: ViewModel() {
    private var _consumer = MutableStateFlow<Consumer?>(null)
    var consumer = _consumer.asStateFlow()

    private val db = Firebase.firestore

    init {
        getConsumerByID()
    }

    fun getConsumerByID() {

        db.collection("consumers")//e base sa collection name sa Firestore db mismo
            .document("krmEjkNNYLtbfXzU7VRy")
            .get()
            .addOnSuccessListener { documentSnapshot ->
                _consumer.value = documentSnapshot.toObject()
            }
    }

    // Search for consumer by name or meter serial number
    fun searchConsumer(query: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            db.collection("consumers")
                .whereEqualTo("consumerName", query)
                .get()
                .addOnSuccessListener { nameSnapshot ->
                    if (!nameSnapshot.isEmpty) {
                        _consumer.value = nameSnapshot.documents.first().toObject(Consumer::class.java)
                        onResult(true)
                    } else {
                        // If name not found, try meter serial number
                        db.collection("consumers")
                            .whereEqualTo("meterSerialNumber", query.toIntOrNull() ?: -1)
                            .get()
                            .addOnSuccessListener { serialSnapshot ->
                                if (!serialSnapshot.isEmpty) {
                                    _consumer.value = serialSnapshot.documents.first().toObject(Consumer::class.java)
                                    onResult(true)
                                } else {
                                    onResult(false)
                                }
                            }
                    }
                }
                .addOnFailureListener { e ->
                    Log.e("ConsumerViewModel", "Error searching consumer", e)
                    onResult(false)
                }
        }
    }

    // Reset consumer data
    fun resetConsumer() {
        _consumer.value = null
    }
}