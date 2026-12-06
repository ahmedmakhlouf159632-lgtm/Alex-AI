package com.example.auth

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        Firebase.auth
    )

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    val authStateFlow: Flow<FirebaseUser?>
        get() = auth.authStateFlow()

    suspend fun signUpWithEmail(email: String, password: String, displayName: String): Result<FirebaseUser> {
        return try {
            val authResult = auth.createUserWithEmailAndPassword(email, password).await()
            val user = authResult.user ?: throw IllegalStateException("User creation failed: null user returned")

            // Send email verification
            user.sendEmailVerification().await()

            // Create user profile in Firestore if it does not exist (using only the 9 permitted fields)
            ensureUserProfileExistsSafely(user, displayName)

            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser> {
        return try {
            val authResult = auth.signInWithEmailAndPassword(email, password).await()
            val user = authResult.user ?: throw IllegalStateException("Sign in failed: null user returned")

            // Ensure profile exists without overwriting existing data/statistics
            ensureUserProfileExistsSafely(user, user.displayName ?: "")

            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithGoogleIdToken(idToken: String): Result<FirebaseUser> {
        if (idToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Google ID token cannot be blank"))
        }
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        return signInWithCredential(credential)
    }

    suspend fun signInWithCredential(credential: AuthCredential): Result<FirebaseUser> {
        return try {
            val authResult = auth.signInWithCredential(credential).await()
            val user = authResult.user ?: throw IllegalStateException("Credential sign-in failed: null user returned")

            // Ensure profile exists without overwriting existing data/statistics
            ensureUserProfileExistsSafely(user, user.displayName ?: "")

            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendEmailVerification(): Result<Unit> {
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("No signed-in user found")
            user.sendEmailVerification().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reloadUser(): Result<FirebaseUser?> {
        return try {
            val user = auth.currentUser
            if (user != null) {
                user.reload().await()
            }
            Result.success(auth.currentUser)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun checkEmailVerified(): Boolean {
        val user = auth.currentUser ?: return false
        user.reload().await()
        return user.isEmailVerified
    }

    suspend fun signOut() {
        auth.signOut()
    }

    private suspend fun ensureUserProfileExistsSafely(user: FirebaseUser, defaultDisplayName: String) {
        try {
            ensureUserProfileExists(user, defaultDisplayName)
        } catch (e: Exception) {
            // Authentication itself succeeded; TutorRepository also reconciles the 9-field profile on Dashboard load.
            Log.w("AuthRepository", "Deferred profile initialization after auth: ${e.message}", e)
        }
    }

    suspend fun ensureUserProfileExists(user: FirebaseUser, defaultDisplayName: String) {
        val uid = user.uid
        val docRef = db.collection("users").document(uid)

        val snapshot = docRef.get().await()
        if (!snapshot.exists()) {
            val rawName = user.displayName?.takeIf { it.isNotBlank() }
                ?: defaultDisplayName.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "Student"
            val finalDisplayName = rawName.trim().ifBlank { "Student" }.take(80)

            val profileData = mapOf(
                "userId" to uid,
                "displayName" to finalDisplayName,
                "preferredLanguage" to "en",
                "dailyGoalMinutes" to 10L,
                "streakDays" to 0L,
                "knowledgePoints" to 0L,
                "repairedGapsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(profileData).await()
        }
    }
}

