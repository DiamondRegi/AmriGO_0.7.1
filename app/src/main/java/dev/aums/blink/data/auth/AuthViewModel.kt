package dev.aums.blink.data.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    val state: StateFlow<AuthState> = repository.state

    init {
        viewModelScope.launch { repository.restoreSession() }
    }

    fun login(username: String, password: String, rememberMe: Boolean) {
        viewModelScope.launch {
            repository.login(username, password, rememberMe)
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
        }
    }

    class Factory(
        private val repository: AuthRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
                return AuthViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
