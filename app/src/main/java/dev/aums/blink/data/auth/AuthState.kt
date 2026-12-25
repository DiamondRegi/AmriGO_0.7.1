package dev.aums.blink.data.auth

enum class AuthError {
    INVALID_CREDENTIALS,
    SESSION_CONFLICT,
    NETWORK,
    PORTAL_CHANGED,
    UNKNOWN,
}

sealed interface AuthState {

    data object Checking : AuthState

    data class SignedOut(
        val username: String = "",
        val error: AuthError? = null,
        val isSubmitting: Boolean = false,
    ) : AuthState

    data class SignedIn(
        val username: String,
        /** True when startup could not reach the portal and the shell is running from cache. */
        val offline: Boolean = false,
    ) : AuthState
}
