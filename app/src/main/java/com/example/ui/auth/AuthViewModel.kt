package com.example.ui.auth

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WhatsBotApp
import com.example.domain.auth.AuthResult
import com.example.domain.auth.AuthUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val authRepository = (application as WhatsBotApp).authRepository

    val currentUser: StateFlow<AuthUser?> = authRepository.currentUser
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val isLoggedIn: StateFlow<Boolean> = authRepository.isLoggedIn
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _successMessage = MutableStateFlow<String?>(null)
    val successMessage: StateFlow<String?> = _successMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun signUpWithEmail(email: String, pass: String, name: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null

            authRepository.signUpWithEmail(email, pass, name).collect { result ->
                _isLoading.value = false
                when (result) {
                    is AuthResult.Success -> {
                        _successMessage.value = result.message ?: "Conta criada com sucesso!"
                        onSuccess()
                    }
                    is AuthResult.Cancelled -> Unit
                    is AuthResult.Error -> {
                        _errorMessage.value = result.message
                    }
                }
            }
        }
    }

    fun signInWithEmail(email: String, pass: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null

            authRepository.signInWithEmail(email, pass).collect { result ->
                _isLoading.value = false
                when (result) {
                    is AuthResult.Success -> {
                        _successMessage.value = result.message ?: "Login realizado com sucesso!"
                        onSuccess()
                    }
                    is AuthResult.Cancelled -> Unit
                    is AuthResult.Error -> {
                        _errorMessage.value = result.message
                    }
                }
            }
        }
    }

    fun signInWithGoogle(context: Context, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null

            authRepository.signInWithGoogle(context).collect { result ->
                _isLoading.value = false
                when (result) {
                    is AuthResult.Success -> {
                        _successMessage.value = result.message ?: "Conectado com Google!"
                        onSuccess()
                    }
                    is AuthResult.Cancelled -> Unit
                    is AuthResult.Error -> {
                        _errorMessage.value = result.message
                    }
                }
            }
        }
    }

    fun resetPassword(email: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null

            authRepository.sendPasswordResetEmail(email).collect { result ->
                _isLoading.value = false
                when (result) {
                    is AuthResult.Success -> {
                        _successMessage.value = result.message ?: "E-mail de recuperação enviado!"
                    }
                    is AuthResult.Cancelled -> Unit
                    is AuthResult.Error -> {
                        _errorMessage.value = result.message
                    }
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
            _successMessage.value = "Você desconectou da conta."
        }
    }

    fun clearMessages() {
        _errorMessage.value = null
        _successMessage.value = null
    }

    suspend fun checkAuthStatus(context: Context? = null): Boolean {
        return try {
            if (authRepository.isLoggedIn.first()) {
                true
            } else if (context != null) {
                authRepository.attemptSilentSignIn(context)
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }
}
