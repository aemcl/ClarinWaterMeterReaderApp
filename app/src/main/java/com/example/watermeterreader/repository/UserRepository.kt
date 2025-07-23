package com.example.watermeterreader.repository

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.compose.ui.geometry.isEmpty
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
    const val ADMIN = "admin"
}

data class Admin(
    val adminEmail: String = "" // Firestore needs a default value
)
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
                    // Ensure userID matches Firebase Auth UID
                    val authUid = auth.currentUser?.uid
                    if (userData != null && userData.userID != authUid && authUid != null) {
                        db.collection(FirestoreUserCollection.USERS)
                            .document(documentSnapshot.id)
                            .update("userID", authUid)
                            .await()
                        Log.d("UserRepository", "Updated userID to $authUid for email: $email")
                        userData.userID = authUid
                    }
                    Log.d("UserRepository", "Fetched user data: $userData")
                    _userData.value = userData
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

    suspend fun getAdminEmail(): Result<String?> {
        return try {
            // Assuming there's only one admin document, or you have a specific document ID
            // For simplicity, let's assume you have a document with a known ID, e.g., "admin_settings"
            // Or, if you have multiple admin docs and want the first one:
            val querySnapshot = db.collection(FirestoreUserCollection.ADMIN)
                .limit(1)
                .get()
                .await()

            if (!querySnapshot.isEmpty) {
                val adminData = querySnapshot.documents[0].toObject<Admin>()
                Log.d("UserRepository", "Fetched admin email: ${adminData?.adminEmail}")
                Result.success(adminData?.adminEmail)
            } else {
                Log.d("UserRepository", "No admin data found.")
                Result.success(null) // Or Result.failure if admin email is critical
            }
        } catch (e: Exception) {
            Log.e("UserRepository", "Error fetching admin email", e)
            Result.failure(e)
        }
    }

    suspend fun sendPasswordResetRequest(userEmail: String, context: Context): Result<Unit> {
        if (userEmail.isBlank()) {
            return Result.failure(IllegalArgumentException("User email cannot be blank"))
        }

        val adminEmailResult = getAdminEmail()
        if (adminEmailResult.isFailure) {
            return Result.failure(adminEmailResult.exceptionOrNull() ?: Exception("Failed to get admin email"))
        }

        val adminEmail = adminEmailResult.getOrNull()
        if (adminEmail.isNullOrBlank()) {
            return Result.failure(Exception("Admin email not found or is blank"))
        }

        return try {
            val subject = "Password Reset Request for $userEmail"
            val message = """
                Hello Admin,

                The user with email address $userEmail has requested a password reset for their Water Meter Reader account.

                Please assist them with the password recovery process.

                Thank you,
                Water Meter Reader System
            """.trimIndent()

            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:")
                putExtra(Intent.EXTRA_EMAIL, arrayOf(adminEmail))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, message)
            }

            // Add more detailed logging here
            val packageManager = context.packageManager
            val resolveInfo = packageManager.resolveActivity(intent, 0) // Use 0 or PackageManager.MATCH_DEFAULT_ONLY

            if (resolveInfo != null) {
                Log.d("UserRepository", "Resolved activity: ${resolveInfo.activityInfo.packageName}/${resolveInfo.activityInfo.name}")
                context.startActivity(intent)
                Log.d("UserRepository", "Password reset email intent sent to admin: $adminEmail for user: $userEmail")
                Result.success(Unit)
            } else {
                Log.e("UserRepository", "No email app found to handle password reset request. Querying all SENDTO handlers:")
                // Log all apps that can handle SENDTO in general, for debugging
                val sendToIntent = Intent(Intent.ACTION_SENDTO)
                sendToIntent.data = Uri.parse("mailto:")
                val list = packageManager.queryIntentActivities(sendToIntent, PackageManager.MATCH_DEFAULT_ONLY)
                if (list.isEmpty()) {
                    Log.e("UserRepository", "No activities found for ACTION_SENDTO with mailto:")
                } else {
                    for (info in list) {
                        Log.d("UserRepository", "Available SENDTO handler: ${info.activityInfo.packageName}")
                    }
                }
                Result.failure(Exception("No email app found to send the request."))
            }
        } catch (e: Exception) {
            Log.e("UserRepository", "Error sending password reset request for $userEmail", e)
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

    suspend fun updateUserIdInFirestore() {
        val email = "claroangelaevian@gmail.com"
        val authUid = auth.currentUser?.uid ?: return
        val querySnapshot = db.collection(FirestoreUserCollection.USERS)
            .whereEqualTo("email", email)
            .get()
            .await()
        if (!querySnapshot.isEmpty) {
            val document = querySnapshot.documents[0]
            db.collection(FirestoreUserCollection.USERS)
                .document(document.id)
                .update("userID", authUid)
                .await()
            Log.d("UserRepository", "Updated userID to $authUid for email: $email")
        }
    }
}