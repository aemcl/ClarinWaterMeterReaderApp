package com.example.watermeterreader.viewmodel

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.UserData
import com.example.watermeterreader.model.UserRepository
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.launch

class UserViewModel : ViewModel() {

    var userRepository: UserRepository = UserRepository()

    private val _userData = MutableLiveData<UserData>()
    val userData: LiveData<UserData> = _userData

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading
    private val db = Firebase.firestore

    fun getUserData(){
        _isLoading.postValue(true)
        viewModelScope.launch {
            val userResult = userRepository.fetchUserData()
            _userData.postValue(userResult)
            _isLoading.postValue(false)
        }
    }

    fun updateUserData(){
        val meterReading = hashMapOf(
            "name" to "Evian",
            "username" to "John Doe",
            "areaOffice" to "Bonbon",
            "mobileNumber" to 0,
            "userID" to 10
        )

        db.collection("meterReader")
            .document("WJYf3zQeso3vjtPMz0w0")
            .set(meterReading)
            .addOnSuccessListener {
                Log.d("document", "updateMeterReading: $it")
            }
    }

}