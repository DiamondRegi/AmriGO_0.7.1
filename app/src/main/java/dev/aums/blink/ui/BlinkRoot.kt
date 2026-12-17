package dev.aums.blink.ui

import androidx.compose.runtime.Composable
import dev.aums.blink.data.auth.AuthState
import dev.aums.blink.ui.auth.AuthCheckingScreen
import dev.aums.blink.ui.auth.LoginScreen

/**
 * Top-level auth gate: startup check -> login -> signed-in app shell.
 *
 * The signed-in content builder receives the real username so data
 * repositories and their ViewModels stay scoped to the active account.
 */
@Composable
fun BlinkRoot(
    state: AuthState,
    onLogin: (username: String, password: String, rememberMe: Boolean) -> Unit,
    onLogout: () -> Unit,
    signedInContent: @Composable (username: String) -> Unit,
) {
    when (state) {
        AuthState.Checking -> AuthCheckingScreen()

        is AuthState.SignedOut -> LoginScreen(
            state = state,
            onLogin = onLogin,
        )

        is AuthState.SignedIn -> signedInContent(state.username)
    }
}
