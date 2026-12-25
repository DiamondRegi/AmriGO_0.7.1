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
import okhttp3.OkHttpClient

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
    private val onLogout: suspend () -> Unit = {},
) {

    private val credentialStore = CredentialStore(secureStore)
    private var persistentJar = EncryptedCookieJar(secureStore, persistent = true)
    private val ephemeralJar = EncryptedCookieJar(secureStore, persistent = false)

    private var persistentHttpClient = AumsAuthClient.defaultHttpClient(persistentJar)
    private val ephemeralHttpClient = AumsAuthClient.defaultHttpClient(ephemeralJar)

    private var persistentClient = AumsAuthClient(
        httpClient = persistentHttpClient,
        endpoints = endpoints,
    )
    private val ephemeralClient = AumsAuthClient(
        httpClient = ephemeralHttpClient,
        endpoints = endpoints,
    )

    @Volatile
    private var activeClient: AumsAuthClient = ephemeralClient

    @Volatile
    private var activeHttpClient: OkHttpClient = ephemeralHttpClient

    private fun activate(client: AumsAuthClient, httpClient: OkHttpClient) {
        activeClient = client
        activeHttpClient = httpClient
    }

    /**
     * The OkHttp client sharing the active authenticated cookie jar.
     * Data-layer clients (attendance, marks) use this so every portal request
     * reuses the same session and does not trigger extra CAS logins.
     */
    fun currentHttpClient(): OkHttpClient = activeHttpClient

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
            activate(ephemeralClient, ephemeralHttpClient)
            _state.value = AuthState.SignedOut()
            return
        }

        activate(persistentClient, persistentHttpClient)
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
                        // Portal unreachable: keep the shell open on cached data
                        // instead of dropping to the login screen.
                        _state.value = AuthState.SignedIn(
                            saved.username,
                            offline = true,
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
                // No connection at startup: stay signed in so the cached
                // attendance, marks, grades and Sites data can render.
                _state.value = AuthState.SignedIn(
                    saved.username,
                    offline = true,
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
            activate(persistentClient, persistentHttpClient)
            persistentJar.clear()
        } else {
            clearRememberedAuth()
            ephemeralJar.clear()
            activate(ephemeralClient, ephemeralHttpClient)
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
            activate(ephemeralClient, ephemeralHttpClient)
            runCatching { onLogout() }
            _state.value = AuthState.SignedOut()
        }
    }

    /**
     * Re-authenticates once after a portal call reports an expired session.
     * Returns true only when a fresh session was established. If the student
     * opted out of remembering credentials, or the saved credentials are no
     * longer valid, auth state moves to SignedOut and the login gate takes over.
     */
    suspend fun renewSession(): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock { renewSessionLocked() }
    }

    private suspend fun renewSessionLocked(): Boolean {
        val current = _state.value as? AuthState.SignedIn ?: return false
        val saved = credentialStore.load()
        if (saved == null) {
            ephemeralJar.clear()
            persistentJar.clear()
            activate(ephemeralClient, ephemeralHttpClient)
            _state.value = AuthState.SignedOut(username = current.username)
            return false
        }

        activate(persistentClient, persistentHttpClient)
        persistentJar.clear()
        return when (persistentClient.login(saved.username, saved.password)) {
            LoginResult.SUCCESS -> {
                _state.value = AuthState.SignedIn(saved.username)
                true
            }

            LoginResult.INVALID_CREDENTIALS -> {
                clearRememberedAuth()
                _state.value = AuthState.SignedOut(
                    username = saved.username,
                    error = AuthError.INVALID_CREDENTIALS,
                )
                false
            }

            LoginResult.SESSION_CONFLICT -> {
                persistentJar.clear()
                _state.value = AuthState.SignedOut(
                    username = saved.username,
                    error = AuthError.SESSION_CONFLICT,
                )
                false
            }

            // Keep the signed-in shell (and any cached attendance) visible on
            // transient failures so the next manual refresh can try again.
            LoginResult.NETWORK_ERROR,
            LoginResult.PORTAL_CHANGED,
            LoginResult.UNKNOWN,
            -> false
        }
    }

    /** Called when a data endpoint returns the portal's other-device notice. */
    suspend fun reportSessionConflict() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val username = (_state.value as? AuthState.SignedIn)?.username.orEmpty()
            persistentJar.clear()
            ephemeralJar.clear()
            activate(ephemeralClient, ephemeralHttpClient)
            _state.value = AuthState.SignedOut(
                username = username,
                error = AuthError.SESSION_CONFLICT,
            )
        }
    }

    /** Whether encrypted credentials are currently stored for auto-login. */
    suspend fun autoLoginEnabled(): Boolean = withContext(Dispatchers.IO) {
        credentialStore.load() != null
    }

    /**
     * Turns auto-login off for the current session without signing the student
     * out: saved credentials are deleted and the live cookie jar stops writing
     * to disk (its in-memory cookies keep the session alive until logout/exit).
     */
    suspend fun disableAutoLogin() = withContext(Dispatchers.IO) {
        mutex.withLock {
            credentialStore.clear()
            persistentJar.setPersistence(false)
        }
    }

    /**
     * Turns auto-login on from Settings. The password is verified with a fresh
     * portal login before encrypted credentials are saved; on success that new
     * session becomes the active one. Failure leaves the existing session and
     * auto-login state untouched.
     */
    suspend fun enableAutoLogin(password: String): LoginResult = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = _state.value as? AuthState.SignedIn
                ?: return@withLock LoginResult.UNKNOWN
            if (password.isEmpty()) return@withLock LoginResult.INVALID_CREDENTIALS

            val freshJar = EncryptedCookieJar(secureStore, persistent = false)
            val freshHttpClient = AumsAuthClient.defaultHttpClient(freshJar)
            val freshClient = AumsAuthClient(
                httpClient = freshHttpClient,
                endpoints = endpoints,
            )

            when (val result = freshClient.login(current.username, password)) {
                LoginResult.SUCCESS -> {
                    if (!credentialStore.save(
                            SavedCredentials(
                                username = current.username,
                                password = password,
                            ),
                        )
                    ) {
                        freshJar.clear()
                        return@withLock LoginResult.UNKNOWN
                    }
                    freshJar.setPersistence(true)
                    persistentJar = freshJar
                    persistentHttpClient = freshHttpClient
                    persistentClient = freshClient
                    activate(persistentClient, persistentHttpClient)
                    _state.value = AuthState.SignedIn(current.username)
                    LoginResult.SUCCESS
                }

                else -> {
                    freshJar.clear()
                    result
                }
            }
        }
    }

    private fun clearRememberedAuth() {
        credentialStore.clear()
        persistentJar.clear()
    }
}
