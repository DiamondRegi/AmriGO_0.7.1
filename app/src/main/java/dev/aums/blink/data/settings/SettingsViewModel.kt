package dev.aums.blink.data.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.aums.blink.data.auth.AuthRepository
import dev.aums.blink.data.auth.LoginResult
import dev.aums.blink.data.profile.StudentProfile
import dev.aums.blink.data.sites.SiteDownloadLocation
import dev.aums.blink.data.sites.SiteDownloadStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val profile: StudentProfile? = null,
    val photo: ByteArray? = null,
    val isPhotoLoading: Boolean = false,
    val autoLoginEnabled: Boolean? = null,
    val isUpdatingAutoLogin: Boolean = false,
    val autoLoginError: String? = null,
    val isClearingCache: Boolean = false,
    val cacheCleared: Boolean = false,
    val downloadLocation: SiteDownloadLocation? = null,
    val downloadLocationError: String? = null,
)

/**
 * Settings state holder: profile read from the cached portal header, auto-login
 * toggle backed by encrypted credentials, the local-cache clear action, and
 * the Sites download folder choice.
 */
class SettingsViewModel(
    private val authRepository: AuthRepository,
    profileFlow: Flow<StudentProfile?>,
    photoFlow: Flow<ByteArray?>,
    private val refreshPhoto: suspend () -> Unit,
    private val downloadStore: SiteDownloadStore,
    private val onClearCache: suspend () -> Unit,
) : ViewModel() {

    private val _state = MutableStateFlow(
        SettingsUiState(
            downloadLocation = runCatching { downloadStore.currentLocation() }.getOrNull(),
        ),
    )
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private var photoRefreshRunning = false

    init {
        viewModelScope.launch {
            val enabled = runCatching { authRepository.autoLoginEnabled() }.getOrDefault(false)
            _state.update { it.copy(autoLoginEnabled = enabled) }
        }
        viewModelScope.launch {
            profileFlow.collect { profile ->
                _state.update { it.copy(profile = profile) }
            }
        }
        viewModelScope.launch {
            photoFlow.collect { photo ->
                _state.update { it.copy(photo = photo) }
            }
        }
        // Cache-first: the flow above shows any saved photo immediately. The
        // background refresh waits briefly so it does not compete with the
        // attendance/marks/Sites burst for OkHttp's per-host connection slots.
        viewModelScope.launch {
            delay(PHOTO_REFRESH_DELAY_MS)
            refreshPhotoInBackground()
        }
    }

    /**
     * Called when Settings is opened. If the startup refresh failed (or never
     * produced a photo), try once more so the avatar is not stuck on the icon.
     */
    fun ensurePhoto() {
        if (_state.value.photo == null) refreshPhotoInBackground()
    }

    private fun refreshPhotoInBackground() {
        if (photoRefreshRunning) return
        photoRefreshRunning = true
        viewModelScope.launch {
            _state.update { it.copy(isPhotoLoading = true) }
            runCatching { refreshPhoto() }
            _state.update { it.copy(isPhotoLoading = false) }
            photoRefreshRunning = false
        }
    }

    private companion object {
        const val PHOTO_REFRESH_DELAY_MS = 3_000L
    }

    fun disableAutoLogin() {
        if (_state.value.isUpdatingAutoLogin) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isUpdatingAutoLogin = true,
                    autoLoginError = null,
                    cacheCleared = false,
                )
            }
            val changed = runCatching { authRepository.disableAutoLogin() }.isSuccess
            _state.update {
                it.copy(
                    isUpdatingAutoLogin = false,
                    autoLoginEnabled = if (changed) false else it.autoLoginEnabled,
                    autoLoginError = if (changed) null else {
                        "Couldn't update auto-login. Try again."
                    },
                )
            }
        }
    }

    fun enableAutoLogin(password: String) {
        if (_state.value.isUpdatingAutoLogin) return
        if (password.isEmpty()) {
            _state.update {
                it.copy(autoLoginError = "Enter your AUMS password to turn on auto-login.")
            }
            return
        }
        viewModelScope.launch {
            _state.update {
                it.copy(isUpdatingAutoLogin = true, autoLoginError = null)
            }
            val result = runCatching { authRepository.enableAutoLogin(password) }
                .getOrElse { LoginResult.UNKNOWN }
            _state.update {
                when (result) {
                    LoginResult.SUCCESS -> it.copy(
                        isUpdatingAutoLogin = false,
                        autoLoginEnabled = true,
                        autoLoginError = null,
                    )

                    LoginResult.INVALID_CREDENTIALS -> it.copy(
                        isUpdatingAutoLogin = false,
                        autoLoginError = "That password didn't match. Auto-login is still off.",
                    )

                    LoginResult.NETWORK_ERROR -> it.copy(
                        isUpdatingAutoLogin = false,
                        autoLoginError = "Couldn't reach AUMS. Check your connection and try again.",
                    )

                    LoginResult.SESSION_CONFLICT -> it.copy(
                        isUpdatingAutoLogin = false,
                        autoLoginError = "AUMS reported another active session. Try signing in again.",
                    )

                    LoginResult.PORTAL_CHANGED,
                    LoginResult.UNKNOWN,
                    -> it.copy(
                        isUpdatingAutoLogin = false,
                        autoLoginError = "AUMS didn't respond as expected. Try again.",
                    )
                }
            }
        }
    }

    fun clearAutoLoginError() {
        _state.update { it.copy(autoLoginError = null) }
    }

    fun clearCache() {
        if (_state.value.isClearingCache) return
        viewModelScope.launch {
            _state.update { it.copy(isClearingCache = true, cacheCleared = false) }
            val cleared = runCatching { onClearCache() }.isSuccess
            _state.update {
                it.copy(
                    isClearingCache = false,
                    cacheCleared = cleared,
                )
            }
        }
    }

    fun selectDownloadFolder(treeUri: Uri) {
        val saved = runCatching { downloadStore.setCustomLocation(treeUri) }.getOrDefault(false)
        val location = runCatching { downloadStore.currentLocation() }.getOrNull()
        _state.update {
            it.copy(
                downloadLocation = location ?: it.downloadLocation,
                downloadLocationError = if (saved) {
                    null
                } else {
                    "Couldn't use that folder. Choose another folder or use the default."
                },
            )
        }
    }

    fun useDefaultDownloadFolder() {
        runCatching { downloadStore.useDefaultLocation() }
        val location = runCatching { downloadStore.currentLocation() }.getOrNull()
        _state.update {
            it.copy(
                downloadLocation = location ?: it.downloadLocation,
                downloadLocationError = null,
            )
        }
    }

    class Factory(
        private val authRepository: AuthRepository,
        private val profileFlow: Flow<StudentProfile?>,
        private val photoFlow: Flow<ByteArray?>,
        private val refreshPhoto: suspend () -> Unit,
        private val downloadStore: SiteDownloadStore,
        private val onClearCache: suspend () -> Unit,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
                return SettingsViewModel(
                    authRepository = authRepository,
                    profileFlow = profileFlow,
                    photoFlow = photoFlow,
                    refreshPhoto = refreshPhoto,
                    downloadStore = downloadStore,
                    onClearCache = onClearCache,
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
