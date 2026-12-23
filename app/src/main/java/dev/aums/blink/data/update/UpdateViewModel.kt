package dev.aums.blink.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.aums.blink.BuildConfig
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Checks GitHub Releases for a newer signed AmriGO build, streams the APK
 * in-app, and hands it to the system installer. A check runs once when the
 * signed-in shell starts and again whenever Home is pulled to refresh.
 */
class UpdateViewModel(
    private val appContext: Context,
    private val repository: UpdateRepository = UpdateRepository(appContext),
    private val currentVersion: String = BuildConfig.VERSION_NAME,
) : ViewModel() {

    private val _state = MutableStateFlow(UpdateUiState(currentVersion = currentVersion))
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    init {
        check()
    }

    fun check() {
        if (checkJob?.isActive == true || downloadJob?.isActive == true) return
        checkJob = viewModelScope.launch {
            _state.update { it.copy(isChecking = true, checkError = null) }
            val result = repository.fetchLatestRelease()
            result.onSuccess { release ->
                val available = release?.takeIf {
                    UpdateVersion.isNewer(it.versionName, currentVersion)
                }
                _state.update { current ->
                    val same = current.available?.versionName == available?.versionName
                    current.copy(
                        isChecking = false,
                        available = available,
                        checkError = null,
                        checkedAt = System.currentTimeMillis(),
                        downloadError = if (same) current.downloadError else null,
                        downloadedPath = if (same) current.downloadedPath else null,
                        downloadedVersion = if (same) current.downloadedVersion else null,
                        downloadProgress = if (same) current.downloadProgress else null,
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isChecking = false,
                        checkError = error.message ?: "Couldn't check for updates.",
                        checkedAt = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    fun downloadUpdate() {
        if (downloadJob?.isActive == true) return
        val release = _state.value.available ?: return
        downloadJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isDownloading = true,
                    downloadProgress = 0f,
                    downloadError = null,
                    downloadedPath = null,
                    downloadedVersion = null,
                )
            }
            try {
                val result = repository.downloadApk(release) { progress ->
                    _state.update { it.copy(downloadProgress = progress) }
                }
                result.onSuccess { file ->
                    _state.update {
                        it.copy(
                            isDownloading = false,
                            downloadProgress = 1f,
                            downloadedPath = file.absolutePath,
                            downloadedVersion = release.versionName,
                            downloadError = null,
                        )
                    }
                }.onFailure { error ->
                    _state.update {
                        it.copy(
                            isDownloading = false,
                            downloadError = error.message ?: "Download failed. Try again.",
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                _state.update { it.copy(isDownloading = false) }
                throw cancelled
            }
        }
    }

    fun installDownloadedUpdate() {
        val current = _state.value
        val path = current.downloadedPath ?: return
        val version = current.downloadedVersion ?: return
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) {
            _state.update {
                it.copy(
                    downloadedPath = null,
                    downloadedVersion = null,
                    downloadError = "The downloaded update is missing. Download it again.",
                )
            }
            return
        }
        if (version != current.available?.versionName) {
            _state.update {
                it.copy(
                    downloadedPath = null,
                    downloadedVersion = null,
                    downloadError = "Download the latest update again.",
                )
            }
            return
        }
        if (!appContext.packageManager.canRequestPackageInstalls()) {
            _state.update {
                it.copy(
                    downloadError =
                        "Allow installs from AmriGO in the next screen, then tap Install again.",
                )
            }
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { appContext.startActivity(settings) }.onFailure {
                _state.update {
                    it.copy(downloadError = "Couldn't open install permissions. Try again.")
                }
            }
            return
        }
        val uri = runCatching {
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.files",
                file,
            )
        }.getOrElse {
            _state.update { it.copy(downloadError = "Couldn't open the downloaded update.") }
            return
        }
        val install = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        _state.update { it.copy(downloadError = null) }
        runCatching { appContext.startActivity(install) }.onFailure {
            _state.update { it.copy(downloadError = "Couldn't open the installer. Try again.") }
        }
    }

    class Factory(
        private val appContext: Context,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(UpdateViewModel::class.java)) {
                return UpdateViewModel(appContext.applicationContext) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
