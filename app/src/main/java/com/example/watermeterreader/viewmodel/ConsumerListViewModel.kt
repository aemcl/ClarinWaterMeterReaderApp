package com.example.watermeterreader.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.Consumer
import com.google.firebase.Firebase
import com.google.firebase.firestore.toObjects
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ConsumerListViewModel : ViewModel() {

    private var _consumerList = MutableStateFlow<List<Consumer>>(emptyList())
    var consumerList = _consumerList.asStateFlow()

    private val db = Firebase.firestore

    init {
        getConsumerList()
    }

    private fun getConsumerList() {

        db.collection("consumers")//e base sa collection name sa Firestore db mismo
            .addSnapshotListener { value, error ->
                if (error != null) {
                    return@addSnapshotListener
                }

                if (value != null) {
                    _consumerList.value = value.toObjects()
                }
            }
    }
}