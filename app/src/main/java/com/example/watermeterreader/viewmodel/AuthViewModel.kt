package com.example.watermeterreader.viewmodel

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.watermeterreader.model.UserData
import com.example.watermeterreader.repository.UserRepository
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val userRepository: UserRepository
): ViewModel() {

    private val _authState = MutableLiveData<AuthState>()
    val authState : LiveData<AuthState> = _authState

    init {
        val currentUser = firebaseAuth.currentUser
        if (currentUser != null){
            _authState.value = AuthState.Authenticated
            Log.d("AuthViewModel", "User already authenticated. Fetching profile for ${currentUser.email}")
            viewModelScope.launch {
                userRepository.getCurrentUserEmail()?.let { email ->
                    userRepository.fetchUserDataByEmail(email)
                }
            }
        }else{
            _authState.value = AuthState.Unauthenticated
        }

        firebaseAuth.addAuthStateListener { auth ->
            val firebaseUser = auth.currentUser
            if (firebaseUser != null){
                if (_authState.value !is AuthState.Authenticated){
                    _authState.value = AuthState.Authenticated
                    Log.d("AuthViewModel", "User authenticated. Fetching profile for ${firebaseUser.email}")
                    viewModelScope.launch {
                        userRepository.getCurrentUserEmail()?.let { email ->
                            userRepository.fetchUserDataByEmail(email)
                        }
                    }
                }
            }else{
                _authState.value = AuthState.Unauthenticated
                userRepository.clearUserData()
                Log.d("AuthViewModel", "User become unauthenticated")
            }
        }
    }

    fun login(email: String, password: String){

        if (email.isEmpty() || password.isEmpty()){
            _authState.value = AuthState.Error("Email and Password cannot be empty")
            return
        }
        _authState.value= AuthState.Loading     //loading first before login
        firebaseAuth.signInWithEmailAndPassword(email,password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful){
                    _authState.value = AuthState.Authenticated //Successful Log in
                    viewModelScope.launch {
                        val currentEmail = userRepository.getCurrentUserEmail()
                        if (currentEmail != null) {
                            val result: Result<UserData?> = userRepository.fetchUserDataByEmail(currentEmail) // Explicit type for clarity
                            if (result.isFailure) {
                                val exception = result.exceptionOrNull() // Get the exception safely
                                _authState.value = AuthState.Error("Failed to fetch user data: ${exception?.message ?: "Unknown error"}")
                                Log.e("AuthViewModel", "Failed to fetch user data after login", exception)
                            }
                        }
                    }
                }else {
                    _authState.value = AuthState.Error(task.exception?.message ?: "Login Failed")
                }

            }
    }

    fun signOut(){
        firebaseAuth.signOut()
        _authState.value = AuthState.Unauthenticated
        userRepository.clearUserData()
    }
}

sealed class AuthState{ //will be use in UI
    object Authenticated : AuthState()
    object Unauthenticated : AuthState()
    object Loading : AuthState()
    data class Error(val message: String) : AuthState()
}