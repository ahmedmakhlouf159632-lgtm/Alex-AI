package com.example.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _currentUser = MutableStateFlow<FirebaseUser?>(authRepository.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _successMessage = MutableStateFlow<String?>(null)
    val successMessage: StateFlow<String?> = _successMessage.asStateFlow()

    private val _isEmailVerified = MutableStateFlow(authRepository.currentUser?.isEmailVerified ?: false)
    val isEmailVerified: StateFlow<Boolean> = _isEmailVerified.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.authStateFlow.collect { user ->
                _currentUser.value = user
                _isEmailVerified.value = user?.isEmailVerified ?: false
            }
        }
    }

    fun clearMessages() {
        _errorMessage.value = null
        _successMessage.value = null
    }

    fun setAuthLoading(loading: Boolean) {
        _isLoading.value = loading
        if (loading) {
            _errorMessage.value = null
            _successMessage.value = null
        }
    }

    fun setAuthError(message: String) {
        _isLoading.value = false
        _successMessage.value = null
        _errorMessage.value = message
    }

    fun signUp(email: String, password: String, displayName: String) {
        if (email.isBlank() || password.isBlank()) {
            _errorMessage.value = "Email and password cannot be empty."
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null
            val result = authRepository.signUpWithEmail(email, password, displayName)
            _isLoading.value = false
            result.fold(
                onSuccess = { user ->
                    _currentUser.value = user
                    _isEmailVerified.value = user.isEmailVerified
                    _successMessage.value = "Account created successfully. Please check your email for verification."
                },
                onFailure = { e ->
                    _errorMessage.value = e.localizedMessage ?: "Registration failed."
                }
            )
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _errorMessage.value = "Email and password cannot be empty."
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null
            val result = authRepository.signInWithEmail(email, password)
            _isLoading.value = false
            result.fold(
                onSuccess = { user ->
                    _currentUser.value = user
                    _isEmailVerified.value = user.isEmailVerified
                    _successMessage.value = "Signed in successfully."
                },
                onFailure = { e ->
                    _errorMessage.value = e.localizedMessage ?: "Sign in failed."
                }
            )
        }
    }

    fun signInWithGoogleIdToken(idToken: String) {
        if (idToken.isBlank()) {
            setAuthError("Google ID token was empty.")
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null
            val result = authRepository.signInWithGoogleIdToken(idToken)
            _isLoading.value = false
            result.fold(
                onSuccess = { user ->
                    _currentUser.value = user
                    _isEmailVerified.value = user.isEmailVerified
                    _successMessage.value = "Google sign-in successful."
                },
                onFailure = { e ->
                    _errorMessage.value = e.localizedMessage ?: "Google sign-in failed."
                }
            )
        }
    }

    fun signInWithCredential(credential: AuthCredential) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null
            val result = authRepository.signInWithCredential(credential)
            _isLoading.value = false
            result.fold(
                onSuccess = { user ->
                    _currentUser.value = user
                    _isEmailVerified.value = user.isEmailVerified
                    _successMessage.value = "Google sign-in successful."
                },
                onFailure = { e ->
                    _errorMessage.value = e.localizedMessage ?: "Google sign-in failed."
                }
            )
        }
    }

    fun sendPasswordReset(email: String) {
        if (email.isBlank()) {
            _errorMessage.value = "Please enter your email address."
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null
            val result = authRepository.sendPasswordReset(email)
            _isLoading.value = false
            result.fold(
                onSuccess = {
                    _successMessage.value = "Password reset email sent."
                },
                onFailure = { e ->
                    _errorMessage.value = e.localizedMessage ?: "Failed to send password reset email."
                }
            )
        }
    }

    fun sendEmailVerification() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null
            val result = authRepository.sendEmailVerification()
            _isLoading.value = false
            result.fold(
                onSuccess = {
                    _successMessage.value = "Verification email sent."
                },
                onFailure = { e ->
                    _errorMessage.value = e.localizedMessage ?: "Failed to send verification email."
                }
            )
        }
    }

    fun checkVerificationStatus() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null
            try {
                val user = authRepository.reloadUser().getOrNull()
                val verified = user?.isEmailVerified == true || authRepository.checkEmailVerified()
                _isEmailVerified.value = verified
                _currentUser.value = user ?: authRepository.currentUser
                if (verified) {
                    _successMessage.value = "Email verified successfully!"
                } else {
                    _errorMessage.value = "Email is not verified yet. Please check your inbox and click the verification link."
                }
            } catch (e: Exception) {
                _errorMessage.value = e.localizedMessage ?: "Failed to verify email status."
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _isLoading.value = true
            authRepository.signOut()
            _currentUser.value = null
            _isEmailVerified.value = false
            _isLoading.value = false
            _successMessage.value = "Signed out successfully."
        }
    }

    fun isUserVerifiedOrGoogle(): Boolean {
        val user = _currentUser.value ?: return false
        val isGoogle = user.providerData.any { it.providerId == "google.com" }
        return user.isEmailVerified || isGoogle
    }
}

