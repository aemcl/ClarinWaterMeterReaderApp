package com.example.watermeterreader.viewmodel

import android.content.Context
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

sealed class AuthState{
    data class Authenticated(val email: String?) : AuthState()
    object Unauthenticated : AuthState()
    object Loading : AuthState()
    data class Error(val message: String) : AuthState()
}

sealed class PasswordResetState {
    object Idle : PasswordResetState()
    object Loading : PasswordResetState()
    object EmailIntentSent : PasswordResetState() // Indicates the email app should have opened
    data class Error(val message: String, val isNoEmailAppError: Boolean = false) : PasswordResetState()
}


@HiltViewModel
class AuthViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val userRepository: UserRepository
): ViewModel() {

    private val _authState = MutableLiveData<AuthState>()
    val authState : LiveData<AuthState> = _authState

    private val _passwordResetState = MutableLiveData<PasswordResetState>()
    val passwordResetState: LiveData<PasswordResetState> = _passwordResetState

    init {
        val currentUser = firebaseAuth.currentUser
        if (currentUser != null){
            // User is already signed in (session persisted)
            _authState.value = AuthState.Authenticated(currentUser.email)
            Log.d("AuthViewModel", "User already authenticated. Email: ${currentUser.email}")
            // Optionally fetch user data if needed immediately
            viewModelScope.launch {
                currentUser.email?.let { userRepository.fetchUserDataByEmail(it) }
            }
        } else {
            // No user is signed in
            _authState.value = AuthState.Unauthenticated
            Log.d("AuthViewModel", "User is unauthenticated on init.")
        }

        // Auth state listener to react to subsequent changes (login, logout)
        firebaseAuth.addAuthStateListener { auth ->
            val firebaseUser = auth.currentUser
            if (firebaseUser != null) {
                val currentAuthState = _authState.value
                // Only update if the state actually changed to avoid redundant processing
                if (currentAuthState !is AuthState.Authenticated || currentAuthState.email != firebaseUser.email) {
                    _authState.value = AuthState.Authenticated(firebaseUser.email)
                    Log.d("AuthViewModel", "Auth state listener: User authenticated. Email: ${firebaseUser.email}")
                    viewModelScope.launch {
                        firebaseUser.email?.let { userRepository.fetchUserDataByEmail(it) }
                    }
                }
            } else {
                if (_authState.value !is AuthState.Unauthenticated) {
                    _authState.value = AuthState.Unauthenticated
                    userRepository.clearUserData() // Clear any cached user data on logout
                    Log.d("AuthViewModel", "Auth state listener: User unauthenticated.")
                }
            }
        }
    }

    fun login(email: String, password: String){
        if (email.isEmpty() || password.isEmpty()){
            _authState.value = AuthState.Error("Email and Password cannot be empty")
            return
        }
        _authState.value= AuthState.Loading
        firebaseAuth.signInWithEmailAndPassword(email,password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful){
                    val loggedInUser = task.result?.user
                    _authState.value = AuthState.Authenticated(loggedInUser?.email)
                    viewModelScope.launch {
                        val currentEmail = userRepository.getCurrentUserEmail()
                        if (currentEmail != null) {
                            val result: Result<UserData?> = userRepository.fetchUserDataByEmail(currentEmail)
                            if (result.isFailure) {
                                val exception = result.exceptionOrNull()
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

    fun requestPasswordReset(userEmail: String, context: Context) {
        if (userEmail.isBlank()) {
            _passwordResetState.value = PasswordResetState.Error("Please enter your email address.")
            return
        }
        _passwordResetState.value = PasswordResetState.Loading
        viewModelScope.launch {
            val result = userRepository.sendPasswordResetRequest(userEmail, context)
            if (result.isSuccess) {
                _passwordResetState.value = PasswordResetState.EmailIntentSent
                Log.d("AuthViewModel", "Password reset email intent initiated for $userEmail.")
            } else {
                val exception = result.exceptionOrNull()
                val errorMessage = exception?.message ?: "Failed to send password reset request."
                // Check for the specific "No email app found" message from your UserRepository
                if (errorMessage.contains("No email app found")) {
                    _passwordResetState.value = PasswordResetState.Error(errorMessage, isNoEmailAppError = true)
                } else {
                    _passwordResetState.value = PasswordResetState.Error(errorMessage)
                }
                Log.e("AuthViewModel", "Error sending password reset request: $errorMessage", exception)
            }
        }
    }

    fun clearPasswordResetState() {
        _passwordResetState.value = PasswordResetState.Idle
    }

    fun signOut(){
        firebaseAuth.signOut()
    }
}
