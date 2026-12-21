package dev.aums.blink.data.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.aums.blink.data.attendance.AttendanceRepository
import dev.aums.blink.data.attendance.AttendanceReport
import dev.aums.blink.data.attendance.AttendanceUiState
import dev.aums.blink.data.cache.HomeSeenDao
import dev.aums.blink.data.cache.CachedFeedSeenEntity
import dev.aums.blink.data.marks.MarksUiState
import dev.aums.blink.data.profile.StudentProfile
import dev.aums.blink.data.sites.AssignmentSummary
import dev.aums.blink.data.sites.SiteTerm
import dev.aums.blink.data.sites.SitesRepository
import dev.aums.blink.data.sites.SitesSyncResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Home state holder.
 *
 * Attendance and marks arrive from the already-running tab ViewModels so the
 * portal is not queried twice at startup. Assignments are aggregated here from
 * every course site in the current term (newest term first) using the Sites
 * repository cache, then refreshed in parallel. New-item detection compares the
 * current feed keys against the per-account seen snapshot stored in Room.
 */
class HomeViewModel(
    private val accountKey: String,
    private val profileFlow: Flow<StudentProfile?>,
    private val photoFlow: Flow<ByteArray?>,
    private val attendanceState: StateFlow<AttendanceUiState>,
    private val attendanceRepository: AttendanceRepository,
    private val marksState: StateFlow<MarksUiState>,
    private val sitesRepository: SitesRepository,
    private val seenDao: HomeSeenDao,
    private val refreshAttendance: () -> Unit,
    private val refreshMarks: () -> Unit,
    private val refreshSites: () -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val assignments = MutableStateFlow<List<HomeAssignment>>(emptyList())
    private var isLoadingAssignments = true

    private var profile: StudentProfile? = null
    private var photo: ByteArray? = null
    private var attendance: AttendanceUiState = AttendanceUiState()
    private var latestAttendance: AttendanceReport? = null
    private var marks: MarksUiState = MarksUiState()

    private var seenLoaded = false
    private var seenKeys: Set<String> = emptySet()
    private var seeded = false

    private var assignmentsJob: Job? = null

    init {
        viewModelScope.launch {
            profileFlow.collect {
                profile = it
                recompute()
            }
        }
        viewModelScope.launch {
            photoFlow.collect {
                photo = it
                recompute()
            }
        }
        viewModelScope.launch {
            attendanceState.collect { next ->
                attendance = next
                latestAttendance = resolveLatestAttendance(next)
                recompute()
            }
        }
        viewModelScope.launch {
            marksState.collect {
                marks = it
                recompute()
            }
        }
        viewModelScope.launch {
            assignments.collect {
                recompute()
            }
        }
        viewModelScope.launch {
            val existing = try {
                seenDao.getSeenKeys(accountKey).toSet()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptySet()
            }
            seenKeys = existing
            seeded = existing.isNotEmpty()
            seenLoaded = true
            recompute()
        }
        loadAssignments(sync = true)
    }

    /** Manual pull-to-refresh: re-sync every source Home depends on. */
    fun refresh() {
        refreshAttendance()
        refreshMarks()
        refreshSites()
        loadAssignments(sync = true)
    }

    /**
     * Records the currently visible feed keys as seen. The in-memory snapshot
     * is deliberately left untouched so NEW markers stay visible until the next
     * launch or explicit reload.
     */
    fun markSeen(keys: Collection<String>) {
        if (keys.isEmpty()) return
        val now = clock()
        viewModelScope.launch {
            try {
                seenDao.insertSeen(
                    keys.map { key ->
                        CachedFeedSeenEntity(
                            accountKey = accountKey,
                            itemKey = key,
                            seenAt = now,
                        )
                    },
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Seen-state is best effort; a failed write only means the item
                // may be marked NEW once more.
            }
        }
    }

    /**
     * Home always reflects the newest published semester, even while the
     * Attendance tab is showing an older one. The selected report is reused
     * when it is already the latest; otherwise the latest report is read from
     * the cache populated by the Attendance tab.
     */
    private suspend fun resolveLatestAttendance(state: AttendanceUiState): AttendanceReport? {
        val latestId = state.semesters.lastOrNull()?.id ?: return state.report
        if (state.report?.semesterId == latestId) return state.report
        return try {
            attendanceRepository.cachedReport(latestId)
                ?: latestAttendance?.takeIf { it.semesterId == latestId }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            latestAttendance?.takeIf { it.semesterId == latestId }
        }
    }

    private fun recompute() {
        val now = clock()
        val currentProfile = profile
        val hour = Calendar.getInstance().apply { timeInMillis = now }
            .get(Calendar.HOUR_OF_DAY)
        val attendanceReport = latestAttendance ?: attendance.report
        val courseNames = attendanceReport?.courses
            ?.associate { course -> course.code to course.name }
            .orEmpty()

        var feed = HomeFeedBuilder.build(
            now = now,
            attendance = attendanceReport,
            marks = marks.report,
            grades = marks.grades.report,
            assignments = assignments.value,
            seenKeys = if (seeded) seenKeys else emptySet(),
            courseNames = courseNames,
        )

        if (seenLoaded && !seeded) {
            // First ever Home load for this account: remember everything that
            // already exists so nothing is falsely flagged NEW.
            val keys = (feed.today + feed.upcoming + feed.earlier).map { it.key }
            if (keys.isNotEmpty()) {
                seenKeys = keys.toSet()
                seeded = true
                markSeen(keys)
                feed = HomeFeedBuilder.build(
                    now = now,
                    attendance = attendanceReport,
                    marks = marks.report,
                    grades = marks.grades.report,
                    assignments = assignments.value,
                    seenKeys = seenKeys,
                    courseNames = courseNames,
                )
            }
        }

        val syncing = attendance.isSyncing ||
            marks.isSyncing ||
            marks.grades.isLoading ||
            isLoadingAssignments
        val hasAnyData = attendanceReport != null ||
            marks.report != null ||
            marks.grades.report != null ||
            feed.today.isNotEmpty() ||
            feed.upcoming.isNotEmpty() ||
            feed.earlier.isNotEmpty()
        _state.value = HomeUiState(
            profile = currentProfile,
            photo = photo,
            greeting = HomeFeedBuilder.greetingFor(hour),
            attendance = feed.attendance,
            overview = feed.overview,
            today = feed.today,
            upcoming = feed.upcoming,
            earlier = feed.earlier,
            lastSyncedAt = feed.lastSyncedAt,
            isSyncing = syncing,
            isInitialLoading = syncing && !hasAnyData,
        )
    }

    private fun loadAssignments(sync: Boolean) {
        assignmentsJob?.cancel()
        isLoadingAssignments = true
        assignmentsJob = viewModelScope.launch {
            try {
                val cachedTerms = sitesRepository.cachedTerms()
                val cachedTerm = cachedTerms.firstOrNull()
                if (cachedTerm != null) {
                    val cached = readCachedAssignments(cachedTerm)
                    if (cached.isNotEmpty()) assignments.value = cached
                }

                if (sync) {
                    val termsResult = sitesRepository.syncTerms()
                    val terms = (termsResult as? SitesSyncResult.Success)?.value ?: cachedTerms
                    val currentTerm = terms.firstOrNull()
                    if (currentTerm != null) {
                        val fresh = fetchCurrentTermAssignments(currentTerm)
                        if (fresh.isNotEmpty() || currentTerm.sites.isEmpty()) {
                            assignments.value = fresh
                        } else {
                            val fallback = readCachedAssignments(currentTerm)
                            if (fallback.isNotEmpty()) assignments.value = fallback
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep whatever cache is already on screen.
            } finally {
                isLoadingAssignments = false
                recompute()
            }
        }
    }

    private suspend fun readCachedAssignments(term: SiteTerm): List<HomeAssignment> =
        coroutineScope {
            term.sites.map { site ->
                async {
                    val cached = try {
                        sitesRepository.cachedAssignments(site.id)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                    cached.orEmpty().map { assignment ->
                        HomeAssignment(
                            siteId = site.id,
                            courseCode = site.courseCode ?: site.displayTitle,
                            assignment = assignment,
                        )
                    }
                }
            }.awaitAll().flatten()
        }

    private suspend fun fetchCurrentTermAssignments(term: SiteTerm): List<HomeAssignment> =
        coroutineScope {
            term.sites.map { site ->
                async {
                    val courseCode = site.courseCode ?: site.displayTitle
                    try {
                        val tools = sitesRepository.cachedTools(site.id)
                            ?: (sitesRepository.syncTools(site.id) as? SitesSyncResult.Success)?.value
                        val url = tools?.assignmentsUrl
                        if (url.isNullOrBlank()) return@async emptyList()
                        when (val result = sitesRepository.syncAssignments(site.id, url)) {
                            is SitesSyncResult.Success -> result.value.map { assignment ->
                                HomeAssignment(
                                    siteId = site.id,
                                    courseCode = courseCode,
                                    assignment = assignment,
                                )
                            }
                            is SitesSyncResult.Failure -> sitesRepository.cachedAssignments(site.id)
                                .orEmpty()
                                .map { assignment ->
                                    HomeAssignment(
                                        siteId = site.id,
                                        courseCode = courseCode,
                                        assignment = assignment,
                                    )
                                }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        emptyList<HomeAssignment>()
                    }
                }
            }.awaitAll().flatten()
        }

    class Factory(
        private val accountKey: String,
        private val profileFlow: Flow<StudentProfile?>,
        private val photoFlow: Flow<ByteArray?>,
        private val attendanceState: StateFlow<AttendanceUiState>,
        private val attendanceRepository: AttendanceRepository,
        private val marksState: StateFlow<MarksUiState>,
        private val sitesRepository: SitesRepository,
        private val seenDao: HomeSeenDao,
        private val refreshAttendance: () -> Unit,
        private val refreshMarks: () -> Unit,
        private val refreshSites: () -> Unit,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
                return HomeViewModel(
                    accountKey = accountKey,
                    profileFlow = profileFlow,
                    photoFlow = photoFlow,
                    attendanceState = attendanceState,
                    attendanceRepository = attendanceRepository,
                    marksState = marksState,
                    sitesRepository = sitesRepository,
                    seenDao = seenDao,
                    refreshAttendance = refreshAttendance,
                    refreshMarks = refreshMarks,
                    refreshSites = refreshSites,
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
