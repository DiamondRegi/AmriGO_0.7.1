package dev.aums.blink.data.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.aums.blink.data.cache.CachedReportHeader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Cache-first attendance state holder.
 *
 * Startup reads cached semesters/report immediately, then refreshes in the
 * background. Switching semesters and pull-to-refresh cancel any in-flight
 * request so the UI always reflects the student's latest choice.
 */
class AttendanceViewModel(private val repository: AttendanceRepository) : ViewModel() {

    private val _state = MutableStateFlow(AttendanceUiState())
    val state: StateFlow<AttendanceUiState> = _state.asStateFlow()

    private var syncJob: Job? = null

    init {
        startInitialLoad()
    }

    fun selectSemester(semesterId: String) {
        if (semesterId == _state.value.selectedSemesterId) return
        syncJob?.cancel()

        syncJob = viewModelScope.launch {
            val options = _state.value.semesters
            val cached = repository.cachedReport(semesterId)
            _state.update {
                it.copy(
                    selectedSemesterId = semesterId,
                    report = cached,
                    error = null,
                    isSyncing = true,
                )
            }
            fetchReport(semesterId, options)
        }
    }

    fun refresh() {
        syncJob?.cancel()

        syncJob = viewModelScope.launch {
            _state.update { it.copy(isSyncing = true, error = null) }
            val current = _state.value
            val selected = current.selectedSemesterId
            if (selected != null && current.semesters.isNotEmpty()) {
                fetchReport(selected, current.semesters)
            } else {
                syncAll()
            }
        }
    }

    private fun startInitialLoad() {
        syncJob?.cancel()

        syncJob = viewModelScope.launch {
            val cachedOptions = repository.cachedSemesters()
            if (cachedOptions.isNotEmpty()) {
                val headers = repository.cachedReportHeaders()
                val selected = chooseCachedDefault(cachedOptions, headers)
                val cachedReport = selected?.let { repository.cachedReport(it) }
                _state.value = AttendanceUiState(
                    semesters = cachedOptions,
                    selectedSemesterId = selected,
                    report = cachedReport,
                    isSyncing = true,
                    error = null,
                )
            }
            syncAll()
        }
    }

    private suspend fun syncAll() {
        try {
            when (val optionsResult = repository.syncSemesters()) {
                is AttendanceSyncResult.Failure -> {
                    _state.update {
                        it.copy(isSyncing = false, error = optionsResult.error)
                    }
                    return
                }

                is AttendanceSyncResult.Success -> {
                    val page = optionsResult.value
                    val options = page.options
                    val current = _state.value
                    val selected = current.selectedSemesterId
                        ?.takeIf { id -> options.any { it.id == id } }
                        ?: page.selectedId?.takeIf { id -> options.any { it.id == id } }
                        ?: options.lastOrNull()?.id
                    val cachedReport = when {
                        selected == null -> null
                        current.report?.semesterId == selected -> current.report
                        else -> repository.cachedReport(selected)
                    }

                    _state.update {
                        it.copy(
                            semesters = options,
                            selectedSemesterId = selected,
                            report = cachedReport,
                            error = null,
                            isSyncing = true,
                        )
                    }

                    if (selected == null) {
                        _state.update { it.copy(isSyncing = false) }
                    } else {
                        fetchReport(selected, options)
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _state.update { it.copy(isSyncing = false, error = AttendanceError.UNKNOWN) }
        }
    }

    private suspend fun fetchReport(
        semesterId: String,
        options: List<AttendanceSemesterOption>,
    ) {
        val label = options.firstOrNull { it.id == semesterId }?.label
            ?: _state.value.report?.semesterLabel
            ?: "Semester $semesterId"

        try {
            when (val result = repository.syncReport(semesterId, label)) {
                is AttendanceSyncResult.Success -> {
                    if (_state.value.selectedSemesterId == semesterId) {
                        _state.update {
                            it.copy(
                                report = result.value,
                                error = null,
                                isSyncing = false,
                            )
                        }
                    }
                }

                is AttendanceSyncResult.Failure -> {
                    if (_state.value.selectedSemesterId == semesterId) {
                        _state.update {
                            it.copy(
                                error = result.error,
                                isSyncing = false,
                            )
                        }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (_state.value.selectedSemesterId == semesterId) {
                _state.update {
                    it.copy(error = AttendanceError.UNKNOWN, isSyncing = false)
                }
            }
        }
    }

    private fun chooseCachedDefault(
        options: List<AttendanceSemesterOption>,
        headers: List<CachedReportHeader>,
    ): String? {
        val withData = headers
            .filter { header -> header.courseCount > 0 }
            .map { header -> header.semesterId }
            .toSet()
        val latestWithData = options.lastOrNull { option -> option.id in withData }
        if (latestWithData != null) return latestWithData.id
        return if (headers.isNotEmpty()) options.lastOrNull()?.id else null
    }

    class Factory(
        private val repository: AttendanceRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AttendanceViewModel::class.java)) {
                return AttendanceViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
