package dev.aums.blink.data.marks

import dev.aums.blink.data.cache.CachedMarksReportHeader
import dev.aums.blink.data.cache.MarksCache

sealed interface MarksSyncResult<out T> {
    data class Success<T>(val value: T) : MarksSyncResult<T>
    data class Failure(val error: MarksError) : MarksSyncResult<Nothing>
}

/**
 * Cache-first marks repository for one signed-in account.
 *
 * Network parsing lives in [MarksApi], persistence in [MarksCache], and session
 * renewal/conflict handling is delegated back to the auth layer. A stale session
 * gets exactly one transparent re-login attempt before failing.
 */
class MarksRepository(
    private val accountKey: String,
    private val api: MarksApi,
    private val cache: MarksCache,
    private val renewSession: suspend () -> Boolean,
    private val reportSessionConflict: suspend () -> Unit,
) {

    suspend fun cachedSemesters(): List<MarksSemesterOption> =
        cache.getSemesterOptions(accountKey)

    suspend fun cachedReportHeaders(): List<CachedMarksReportHeader> =
        cache.getReportHeaders(accountKey)

    suspend fun cachedReport(semesterId: String): MarksReport? =
        cache.getReport(accountKey, semesterId)

    suspend fun syncSemesters(): MarksSyncResult<MarksSemesterPage> {
        val result = runPortalCall { api.fetchSemesterOptions() }
        if (result is MarksSyncResult.Success) {
            cache.replaceSemesterOptions(accountKey, result.value.options)
        }
        return result
    }

    suspend fun syncReport(
        semesterId: String,
        semesterLabel: String,
    ): MarksSyncResult<MarksReport> =
        saveSyncedReport { api.fetchReport(semesterId, semesterLabel) }

    /**
     * Checks whether a non-published semester has marks yet with one cheap
     * request, caching the result so later launches can filter offline.
     */
    suspend fun syncReportProbe(
        semesterId: String,
        semesterLabel: String,
    ): MarksSyncResult<MarksReport> =
        saveSyncedReport { api.probeReport(semesterId, semesterLabel) }

    private suspend fun saveSyncedReport(
        call: suspend () -> MarksApiResult<MarksReport>,
    ): MarksSyncResult<MarksReport> {
        val result = runPortalCall(call)
        if (result is MarksSyncResult.Success) {
            cache.saveReport(accountKey, result.value)
        }
        return result
    }

    private suspend fun <T> runPortalCall(
        call: suspend () -> MarksApiResult<T>,
    ): MarksSyncResult<T> {
        var result = call()
        if (result is MarksApiResult.SessionExpired) {
            result = if (renewSession()) {
                call()
            } else {
                MarksApiResult.Failure(MarksError.SESSION_EXPIRED)
            }
        }

        return when (result) {
            is MarksApiResult.Success -> MarksSyncResult.Success(result.value)
            is MarksApiResult.Failure -> MarksSyncResult.Failure(result.error)
            MarksApiResult.SessionExpired -> MarksSyncResult.Failure(MarksError.SESSION_EXPIRED)

            MarksApiResult.SessionConflict -> {
                reportSessionConflict()
                MarksSyncResult.Failure(MarksError.SESSION_CONFLICT)
            }
        }
    }
}
