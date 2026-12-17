package dev.aums.blink.data.attendance

import dev.aums.blink.data.cache.AttendanceCache
import dev.aums.blink.data.cache.CachedReportHeader

sealed interface AttendanceSyncResult<out T> {
    data class Success<T>(val value: T) : AttendanceSyncResult<T>
    data class Failure(val error: AttendanceError) : AttendanceSyncResult<Nothing>
}

/**
 * Cache-first attendance repository for one signed-in account.
 *
 * Network parsing lives in [AttendanceApi], persistence in [AttendanceCache],
 * and session renewal/conflict handling is delegated back to the auth layer.
 * A stale session gets exactly one transparent re-login attempt before failing.
 */
class AttendanceRepository(
    private val accountKey: String,
    private val api: AttendanceApi,
    private val cache: AttendanceCache,
    private val renewSession: suspend () -> Boolean,
    private val reportSessionConflict: suspend () -> Unit,
) {

    suspend fun cachedSemesters(): List<AttendanceSemesterOption> =
        cache.getSemesterOptions(accountKey)

    suspend fun cachedReportHeaders(): List<CachedReportHeader> =
        cache.getReportHeaders(accountKey)

    suspend fun cachedReport(semesterId: String): AttendanceReport? =
        cache.getReport(accountKey, semesterId)

    suspend fun syncSemesters(): AttendanceSyncResult<AttendanceSemesterPage> {
        val result = runPortalCall { api.fetchSemesterOptions() }
        if (result is AttendanceSyncResult.Success) {
            cache.replaceSemesterOptions(accountKey, result.value.options)
        }
        return result
    }

    suspend fun syncReport(
        semesterId: String,
        semesterLabel: String,
    ): AttendanceSyncResult<AttendanceReport> =
        saveSyncedReport { api.fetchReport(semesterId, semesterLabel) }

    /**
     * Checks whether a non-published semester has data yet with one cheap
     * request, caching the result so later launches can filter offline.
     */
    suspend fun syncReportProbe(
        semesterId: String,
        semesterLabel: String,
    ): AttendanceSyncResult<AttendanceReport> =
        saveSyncedReport { api.probeReport(semesterId, semesterLabel) }

    private suspend fun saveSyncedReport(
        call: suspend () -> AttendanceApiResult<AttendanceReport>,
    ): AttendanceSyncResult<AttendanceReport> {
        val result = runPortalCall(call)
        if (result is AttendanceSyncResult.Success) {
            cache.saveReport(accountKey, result.value)
        }
        return result
    }

    private suspend fun <T> runPortalCall(
        call: suspend () -> AttendanceApiResult<T>,
    ): AttendanceSyncResult<T> {
        var result = call()
        if (result is AttendanceApiResult.SessionExpired) {
            result = if (renewSession()) {
                call()
            } else {
                AttendanceApiResult.Failure(AttendanceError.SESSION_EXPIRED)
            }
        }

        return when (result) {
            is AttendanceApiResult.Success -> AttendanceSyncResult.Success(result.value)
            is AttendanceApiResult.Failure -> AttendanceSyncResult.Failure(result.error)
            AttendanceApiResult.SessionExpired ->
                AttendanceSyncResult.Failure(AttendanceError.SESSION_EXPIRED)

            AttendanceApiResult.SessionConflict -> {
                reportSessionConflict()
                AttendanceSyncResult.Failure(AttendanceError.SESSION_CONFLICT)
            }
        }
    }
}
