package com.example.watermeterreader.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.UserData
import com.example.watermeterreader.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UserViewModel @Inject constructor(
    private val userRepository: UserRepository
): ViewModel() {

    private var _userData = MutableStateFlow<UserData?>(null)
    var userData: StateFlow<UserData?> = _userData.asStateFlow()

    private val _isLoading = MutableStateFlow(false) // Initialize with a default value
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var _errorState = MutableStateFlow<String?>(null)

    init {
        userRepository.getCurrentUserEmail()?.let { email->
            fetchUserDataByEmail(email)
        }
    }

    init {
        userRepository.getCurrentUserEmail()?.let { email ->
            fetchUserDataByEmail(email)
            viewModelScope.launch {
                userRepository.updateUserIdInFirestore() // Remove after running once
            }
        }
    }
    fun fetchCurrentUserData(){
        val currentUserEmail = userRepository.getCurrentUserEmail()
        if (currentUserEmail != null) {
            fetchUserDataByEmail(currentUserEmail)
        } else{
            Log.w("UserViewModel", "No authenticated user found")
            _errorState.value = "User not authenticated"
            _userData.value = null
        }
    }

    fun refreshUserData() {
        fetchCurrentUserData()
    }

    fun fetchUserDataByEmail(email: String) {
        _isLoading.value = true
        _errorState.value = null

        viewModelScope.launch {
            val result = userRepository.fetchUserDataByEmail(email)
            result.fold(
                onSuccess = { data ->
                    _userData.value = data
                    if (data == null) {
                        _errorState.value = "No user data found for email: $email"
                    }
                },
                onFailure = { exception ->
                    _userData.value = null
                    _errorState.value = "Error fetching user data: $exception.message}"
                }
            )
            _isLoading.value = false
        }
    }
}