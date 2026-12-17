package dev.aums.blink.data.auth

import dev.aums.blink.data.secure.CredentialStore
import dev.aums.blink.data.secure.EncryptedCookieJar
import dev.aums.blink.data.secure.KeystoreSecureStore
import dev.aums.blink.data.secure.SavedCredentials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Coordinates saved credentials, encrypted cookie jars, CAS login, and the
 * signed-in / signed-out state shown by the UI.
 *
 * Remember me ON: credentials + cookies are encrypted and persist.
 * Remember me OFF: cookies are memory-only and nothing is saved to disk.
 */
class AuthRepository(
    private val secureStore: KeystoreSecureStore,
    private val endpoints: PortalEndpoints = PortalEndpoints,
) {

    private val credentialStore = CredentialStore(secureStore)
    private val persistentJar = EncryptedCookieJar(secureStore, persistent = true)
    private val ephemeralJar = EncryptedCookieJar(secureStore, persistent = false)

    private val persistentClient = AumsAuthClient(
        httpClient = AumsAuthClient.defaultHttpClient(persistentJar),
        endpoints = endpoints,
    )
    private val ephemeralClient = AumsAuthClient(
        httpClient = AumsAuthClient.defaultHttpClient(ephemeralJar),
        endpoints = endpoints,
    )

    private var activeClient: AumsAuthClient = ephemeralClient

    private val mutex = Mutex()
    private val _state = MutableStateFlow<AuthState>(AuthState.Checking)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    suspend fun restoreSession() = withContext(Dispatchers.IO) {
        mutex.withLock {
            restoreSessionLocked()
        }
    }

    private suspend fun restoreSessionLocked() {
        _state.value = AuthState.Checking
        val saved = credentialStore.load()
        if (saved == null) {
            activeClient = ephemeralClient
            _state.value = AuthState.SignedOut()
            return
        }

        activeClient = persistentClient
        when (persistentClient.validateSession()) {
            SessionStatus.VALID -> {
                _state.value = AuthState.SignedIn(saved.username)
            }

            SessionStatus.EXPIRED -> {
                persistentJar.clear()
                when (persistentClient.login(saved.username, saved.password)) {
                    LoginResult.SUCCESS -> {
                        _state.value = AuthState.SignedIn(saved.username)
                    }

                    LoginResult.INVALID_CREDENTIALS -> {
                        clearRememberedAuth()
                        _state.value = AuthState.SignedOut(
                            username = saved.username,
                            error = AuthError.INVALID_CREDENTIALS,
                        )
                    }

                    LoginResult.NETWORK_ERROR -> {
                        _state.value = AuthState.SignedOut(
                            username = saved.username,
                            error = AuthError.NETWORK,
                        )
                    }

                    LoginResult.SESSION_CONFLICT -> {
                        // Stop auto-retrying, but keep the remembered username so a
                        // later retry is easy after the other device signs out.
                        persistentJar.clear()
                        _state.value = AuthState.SignedOut(
                            username = saved.username,
                            error = AuthError.SESSION_CONFLICT,
                        )
                    }

                    LoginResult.PORTAL_CHANGED, LoginResult.UNKNOWN -> {
                        _state.value = AuthState.SignedOut(
                            username = saved.username,
                            error = AuthError.PORTAL_CHANGED,
                        )
                    }
                }
            }

            SessionStatus.CONFLICT -> {
                persistentJar.clear()
                _state.value = AuthState.SignedOut(
                    username = saved.username,
                    error = AuthError.SESSION_CONFLICT,
                )
            }

            SessionStatus.NETWORK_ERROR -> {
                _state.value = AuthState.SignedOut(
                    username = saved.username,
                    error = AuthError.NETWORK,
                )
            }

            SessionStatus.UNKNOWN -> {
                _state.value = AuthState.SignedOut(
                    username = saved.username,
                    error = AuthError.PORTAL_CHANGED,
                )
            }
        }
    }

    suspend fun login(username: String, password: String, rememberMe: Boolean) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                loginLocked(username, password, rememberMe)
            }
        }

    private suspend fun loginLocked(username: String, password: String, rememberMe: Boolean) {
        val cleanUsername = username.trim()
        if (cleanUsername.isEmpty() || password.isEmpty()) {
            _state.value = AuthState.SignedOut(
                username = cleanUsername,
                error = AuthError.INVALID_CREDENTIALS,
            )
            return
        }

        _state.value = AuthState.SignedOut(
            username = cleanUsername,
            isSubmitting = true,
        )

        if (rememberMe) {
            activeClient = persistentClient
            persistentJar.clear()
        } else {
            clearRememberedAuth()
            ephemeralJar.clear()
            activeClient = ephemeralClient
        }

        when (activeClient.login(cleanUsername, password)) {
            LoginResult.SUCCESS -> {
                if (rememberMe) {
                    credentialStore.save(
                        SavedCredentials(username = cleanUsername, password = password),
                    )
                }
                _state.value = AuthState.SignedIn(cleanUsername)
            }

            LoginResult.INVALID_CREDENTIALS -> {
                if (!rememberMe) ephemeralJar.clear() else clearRememberedAuth()
                _state.value = AuthState.SignedOut(
                    username = cleanUsername,
                    error = AuthError.INVALID_CREDENTIALS,
                )
            }

            LoginResult.NETWORK_ERROR -> {
                _state.value = AuthState.SignedOut(
                    username = cleanUsername,
                    error = AuthError.NETWORK,
                )
            }

            LoginResult.SESSION_CONFLICT -> {
                persistentJar.clear()
                ephemeralJar.clear()
                _state.value = AuthState.SignedOut(
                    username = cleanUsername,
                    error = AuthError.SESSION_CONFLICT,
                )
            }

            LoginResult.PORTAL_CHANGED, LoginResult.UNKNOWN -> {
                _state.value = AuthState.SignedOut(
                    username = cleanUsername,
                    error = AuthError.PORTAL_CHANGED,
                )
            }
        }
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        mutex.withLock {
            clearRememberedAuth()
            ephemeralJar.clear()
            secureStore.clearAll()
            activeClient = ephemeralClient
            _state.value = AuthState.SignedOut()
        }
    }

    private fun clearRememberedAuth() {
        credentialStore.clear()
        persistentJar.clear()
    }
}
