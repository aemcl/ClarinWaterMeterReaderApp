package com.example.watermeterreader.repository

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.net.toUri
import com.example.watermeterreader.model.Admin
import com.example.watermeterreader.model.PasswordResetNotification
import com.example.watermeterreader.model.UserData
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.toObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

object FirestoreUserCollection {
    const val READERS = "readers"
    const val USERS = "users"
    const val NOTIFICATIONS = "notifications"
    const val GLOBAL_DOCUMENT = "global"
    const val PASSWORD_REQUEST = "passwordRequest"
}

@Singleton
class UserRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore
) {
    private val _userData = MutableStateFlow<UserData?>(null)
    val userData: StateFlow<UserData?> = _userData.asStateFlow()
    private val _isLoading = MutableStateFlow<Boolean>(false)
    private val _errorState = MutableStateFlow<Throwable?>(null)

    suspend fun getAdminEmail(): Result<String?> {
        return try {
            val querySnapshot = db.collection(FirestoreUserCollection.USERS)
                .whereEqualTo("role", "Admin")
                .limit(1)
                .get()
                .await()

            if (!querySnapshot.isEmpty) {
                val adminData = querySnapshot.documents[0].toObject<Admin>()
                Log.d("UserRepository", "Fetched admin email: ${adminData?.email}")
                Result.success(adminData?.email)
            } else {
                Log.d("UserRepository", "No admin data found.")
                Result.success(null)
            }
        } catch (e: Exception) {
            Log.e("UserRepository", "Error fetching admin email", e)
            Result.failure(e)
        }
    }

    suspend fun fetchUserDataByEmail(email: String): Result<UserData?> {
        if (email.isBlank()) {
            Log.e("UserRepository", "Email is blank")
            return Result.failure(IllegalArgumentException("Email cannot be blank"))
        }

        _userData.value?.let { cachedUser ->
            if (cachedUser.email == email) {
                Log.d("UserRepository", "Returning cached user data for email: $email")
                return Result.success(cachedUser)
            }
        }

        return try {
            Log.d("UserRepository", "Fetching user data for email: $email from Firestore")
            val querySnapshot = db.collection(FirestoreUserCollection.READERS)
                .whereEqualTo("email", email)
                .limit(1)
                .get(Source.DEFAULT)
                .await()
            if (!querySnapshot.isEmpty) {
                val documentSnapshot = querySnapshot.documents[0]
                val userData = UserData(
                    pname = documentSnapshot.getString("pname") ?: "",
                    _barangay = documentSnapshot.getString("barangay") ?: "",
                    userID = documentSnapshot.id,
                    email = documentSnapshot.getString("email") ?: ""
                )
                val authUid = auth.currentUser?.uid

                if (userData.userID != authUid && authUid != null) {
                    db.collection(FirestoreUserCollection.READERS)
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

    fun getCurrentUserName(): String? {
        // Try cached user data first
        _userData.value?.pname?.takeIf { it.isNotBlank() }?.let { return it }
        // Fallback to FirebaseAuth displayName
        return auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
    }


    suspend fun sendPasswordResetRequest(
        userEmail: String,
        name: String,
        context: Context
    ): Result<Unit> {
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
            // Save notification to Firestore
            val notificationResult = savePasswordResetNotification(userEmail, name)
            if (notificationResult.isFailure) {
                return Result.failure(notificationResult.exceptionOrNull() ?: Exception("Failed to save password reset notification"))
            }

            val subject = "Password Reset Request for $name's Water Meter Reader Account"
            val message = """
                Dear Administrator,

                This message is to inform you that a password reset request has been initiated for a Water Meter Reader account.
            
                Account Email: $userEmail
                Name: $name
            
                We kindly request your assistance in guiding the user through the password recovery procedures.
            
                Sincerely,
                $name
                Water Meter Reader
            """.trimIndent()

            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = "mailto:".toUri()
                putExtra(Intent.EXTRA_EMAIL, arrayOf(adminEmail))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, message)
            }
            val packageManager = context.packageManager
            val resolveInfo = packageManager.resolveActivity(intent, 0)

            if (resolveInfo != null) {
                Log.d("UserRepository", "Resolved activity: ${resolveInfo.activityInfo.packageName}/${resolveInfo.activityInfo.name}")
                context.startActivity(intent)
                Log.d("UserRepository", "Password reset email intent sent to admin: $adminEmail for user: $userEmail")
                Result.success(Unit)
            } else {
                Log.e("UserRepository", "No email app found to handle password reset request. Querying all SENDTO handlers:")
                val sendToIntent = Intent(Intent.ACTION_SENDTO)
                sendToIntent.data = "mailto:".toUri()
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

    private suspend fun savePasswordResetNotification(
        userEmail: String,
        name: String
    ): Result<Unit> {
        return try {
            val notification = PasswordResetNotification(
                notificationId = UUID.randomUUID().toString(),
                userEmail = userEmail,
                userName = name,
                timestamp = Timestamp.now(),
                status = "pending"
            )
            db.collection(FirestoreUserCollection.NOTIFICATIONS)
                .document(FirestoreUserCollection.GLOBAL_DOCUMENT)
                .collection(FirestoreUserCollection.PASSWORD_REQUEST)
                .document(notification.notificationId)
                .set(notification)
                .await()
            Log.d("UserRepository", "Password reset notification saved for user: $userEmail, notificationId: ${notification.notificationId}")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("UserRepository", "Error saving password reset notification for $userEmail", e)
            Result.failure(e)
        }
    }

    fun clearUserData() {
        _userData.value = null
        _isLoading.value = false
        _errorState.value = null
    }
}