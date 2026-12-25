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
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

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
    private var siteCourseCount: Int? = null

    private var profile: StudentProfile? = null
    private var photo: ByteArray? = null
    private var attendance: AttendanceUiState = AttendanceUiState()
    private var latestAttendance: AttendanceReport? = null
    private var marks: MarksUiState = MarksUiState()

    private var seenLoaded = false
    private var seenAt: Map<String, Long> = emptyMap()
    private var seeded = false

    private var assignmentsJob: Job? = null

    /** True only after an explicit pull-to-refresh; cleared once every source settles. */
    private var userRefreshing = false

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
                seenDao.getSeenEntries(accountKey).associate { it.itemKey to it.seenAt }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyMap()
            }
            seenAt = existing
            seeded = existing.isNotEmpty()
            seenLoaded = true
            recompute()
        }
        loadAssignments(sync = true)
    }

    /** Manual pull-to-refresh: re-sync every source Home depends on. */
    fun refresh() {
        userRefreshing = true
        refreshAttendance()
        refreshMarks()
        refreshSites()
        loadAssignments(sync = true)
        recompute()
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
        val attendanceReport = latestAttendance ?: attendance.report

        var feed = HomeFeedBuilder.build(
            now = now,
            attendance = attendanceReport,
            marks = marks.report,
            grades = marks.grades.report,
            assignments = assignments.value,
            seenAt = if (seeded) seenAt else emptyMap(),
            siteCourseCount = siteCourseCount,
        )

        if (seenLoaded && !seeded) {
            // First ever Home load for this account: remember everything that
            // already exists so nothing is falsely flagged NEW.
            val keys = (feed.assignments + feed.updates)
                .flatMap { it.memberKeys }
                .distinct()
            if (keys.isNotEmpty()) {
                seenAt = keys.associateWith { now }
                seeded = true
                markSeen(keys)
                feed = HomeFeedBuilder.build(
                    now = now,
                    attendance = attendanceReport,
                    marks = marks.report,
                    grades = marks.grades.report,
                    assignments = assignments.value,
                    seenAt = seenAt,
                    siteCourseCount = siteCourseCount,
                )
            }
        }

        val syncing = attendance.isSyncing ||
            marks.isSyncing ||
            marks.grades.isLoading ||
            isLoadingAssignments
        if (!syncing) userRefreshing = false
        val hasAnyData = attendanceReport != null ||
            marks.report != null ||
            marks.grades.report != null ||
            feed.assignments.isNotEmpty() ||
            feed.updates.isNotEmpty()
        _state.value = HomeUiState(
            profile = currentProfile,
            photo = photo,
            attendance = feed.attendance,
            overview = feed.overview,
            assignments = feed.assignments,
            updates = feed.updates,
            lastSyncedAt = feed.lastSyncedAt,
            isSyncing = syncing,
            isRefreshing = userRefreshing && syncing,
            isInitialLoading = syncing && !hasAnyData,
        )
    }

    private fun loadAssignments(sync: Boolean) {
        assignmentsJob?.cancel()
        isLoadingAssignments = true
        assignmentsJob = viewModelScope.launch {
            try {
                val cachedTerms = sitesRepository.cachedTerms()
                updateSiteCourseCount(cachedTerms.firstOrNull())
                val cachedTerm = cachedTerms.firstOrNull()
                if (cachedTerm != null) {
                    val cached = enrichSubmittedDates(
                        readCachedAssignments(cachedTerm),
                        allowFetch = false,
                    )
                    if (cached.isNotEmpty()) assignments.value = cached
                }

                if (sync) {
                    val termsResult = sitesRepository.syncTerms()
                    val terms = (termsResult as? SitesSyncResult.Success)?.value ?: cachedTerms
                    val currentTerm = terms.firstOrNull()
                    updateSiteCourseCount(currentTerm)
                    if (currentTerm != null) {
                        val fresh = fetchCurrentTermAssignments(currentTerm)
                        val base = if (fresh.isNotEmpty() || currentTerm.sites.isEmpty()) {
                            fresh
                        } else {
                            readCachedAssignments(currentTerm)
                        }
                        val enriched = enrichSubmittedDates(base, allowFetch = true)
                        if (enriched.isNotEmpty() || currentTerm.sites.isEmpty()) {
                            assignments.value = enriched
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

    /**
     * Courses tile counts the course sites of the newest Sites term, which is
     * the semester the student is currently studying.
     */
    private fun updateSiteCourseCount(term: SiteTerm?) {
        val count = term?.sites?.count { !it.courseCode.isNullOrBlank() } ?: return
        if (siteCourseCount != count) {
            siteCourseCount = count
            recompute()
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

    /**
     * Resolves exact submission times for submitted assignments: cached detail
     * pages first, then a bounded prefetch of missing detail pages during sync.
     * Anything unresolved falls back to the due date in [HomeFeedBuilder].
     */
    private suspend fun enrichSubmittedDates(
        list: List<HomeAssignment>,
        allowFetch: Boolean,
    ): List<HomeAssignment> {
        if (list.none { it.assignment.isSubmitted && it.submittedAt == null }) return list
        val resolved = mutableMapOf<String, Long>()
        for (home in list) {
            if (!home.assignment.isSubmitted || home.submittedAt != null) continue
            val cached = try {
                sitesRepository.cachedAssignmentDetail(home.assignment.detailUrl)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            HomeFeedBuilder.parsePortalDate(cached?.submittedDate.orEmpty())
                ?.let { resolved[home.assignment.detailUrl] = it }
        }
        if (allowFetch) {
            val missing = list.filter { home ->
                home.assignment.isSubmitted &&
                    home.submittedAt == null &&
                    home.assignment.detailUrl !in resolved
            }
            resolved += prefetchSubmittedDates(missing)
        }
        if (resolved.isEmpty()) return list
        return list.map { home ->
            if (!home.assignment.isSubmitted || home.submittedAt != null) return@map home
            val at = resolved[home.assignment.detailUrl] ?: return@map home
            home.copy(submittedAt = at)
        }
    }

    /**
     * Fetches detail pages for submitted work whose submission time is not
     * cached yet, capped by count, concurrency, and a time budget so Home stays
     * responsive. Failures are ignored and fall back to the due date.
     */
    private suspend fun prefetchSubmittedDates(
        candidates: List<HomeAssignment>,
    ): Map<String, Long> {
        val now = clock()
        val eligible = candidates
            .filter { home ->
                val dueAt = HomeFeedBuilder.parsePortalDate(home.assignment.dueDate)
                dueAt == null || dueAt >= now - PREFETCH_LOOKBACK_MS
            }
            .take(MAX_DETAIL_FETCHES)
        if (eligible.isEmpty()) return emptyMap()
        val deadline = System.currentTimeMillis() + PREFETCH_BUDGET_MS
        return withTimeoutOrNull(PREFETCH_BUDGET_MS) {
            coroutineScope {
                val semaphore = Semaphore(PREFETCH_CONCURRENCY)
                eligible.map { home ->
                    async {
                        semaphore.withPermit {
                            if (System.currentTimeMillis() > deadline) return@withPermit null
                            val result = try {
                                sitesRepository.syncAssignmentDetail(home.assignment.detailUrl)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null
                            }
                            val detail = (result as? SitesSyncResult.Success)?.value
                                ?: return@withPermit null
                            val at = HomeFeedBuilder.parsePortalDate(detail.submittedDate.orEmpty())
                                ?: return@withPermit null
                            home.assignment.detailUrl to at
                        }
                    }
                }.awaitAll()
            }
        }.orEmpty().filterNotNull().toMap()
    }

    private companion object {
        const val PREFETCH_LOOKBACK_MS = 30L * 24 * 60 * 60 * 1000
        const val PREFETCH_BUDGET_MS = 8_000L
        const val MAX_DETAIL_FETCHES = 12
        const val PREFETCH_CONCURRENCY = 3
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
