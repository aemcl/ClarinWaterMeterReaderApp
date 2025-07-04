package com.example.watermeterreader.viewmodel

import androidx.lifecycle.ViewModel
import com.example.watermeterreader.model.WaterMeterDetailsData
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.toObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class WaterMeterDetailsViewModel: ViewModel() {
    private var _waterMeterDetails = MutableStateFlow<WaterMeterDetailsData?>(null)
    var waterMeterDetails = _waterMeterDetails.asStateFlow()

    private val db = Firebase.firestore

    init {
        getWaterMeterDetailsByID()
    }

    private fun getWaterMeterDetailsByID() {

        db.collection("waterMeterDetails")//e base sa collection name sa Firestore db mismo
            .document("VGidpT3dQEvPJmOw3U5n")
            .get()
            .addOnSuccessListener { documentSnapshot ->
                _waterMeterDetails.value = documentSnapshot.toObject()
            }
    }
}