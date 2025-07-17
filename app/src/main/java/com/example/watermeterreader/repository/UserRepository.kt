package com.example.watermeterreader.repository

import android.util.Log
import com.example.watermeterreader.model.UserData
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.toObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

object FirestoreUserCollection{
    const val USERS = "meterReader"
}
@Singleton
class UserRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore
) {
    private val _userData = MutableStateFlow<UserData?>(null)
    private val _isLoading = MutableStateFlow<Boolean>(false)
    private val _errorState = MutableStateFlow<Throwable?>(null)

    suspend fun fetchUserDataByEmail(email: String): Result<UserData?> {
        return try {
            if (email.isBlank()) {
                Log.e("UserRepository", "Email is blank")
                Result.failure(IllegalArgumentException("Email cannot be blank"))
            } else {
                Log.d("UserRepository", "Fetching user data for email: $email")
                val querySnapshot = db.collection(FirestoreUserCollection.USERS)
                    .whereEqualTo("email", email)
                    .limit(1)
                    .get()
                    .await()
                if (!querySnapshot.isEmpty) {
                    val documentSnapshot = querySnapshot.documents[0]
                    val userData = documentSnapshot.toObject<UserData>()
                    Log.d("UserRepository", "Fetched user data: $userData")
                    Result.success(userData)
                } else {
                    Log.d("UserRepository", "No user data found for email: $email")
                    Result.success(null)
                }
            }
        } catch (e: Exception) {
            Log.e("UserRepository", "Error fetching user data for $email", e)
            Result.failure(e)
        }
    }
    fun getCurrentUserEmail(): String? {
        return auth.currentUser?.email
    }

    fun getCurrentUserId(): String? {
        return auth.currentUser?.uid
    }

    fun clearUserData() {
        _userData.value = null
        _isLoading.value = false
        _errorState.value = null
    }
}