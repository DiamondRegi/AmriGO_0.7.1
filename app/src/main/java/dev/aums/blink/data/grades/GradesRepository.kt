package dev.aums.blink.data.grades

import dev.aums.blink.data.cache.GradesCache

sealed interface GradesSyncResult<out T> {
    data class Success<T>(val value: T) : GradesSyncResult<T>
    data class Failure(val error: GradesError) : GradesSyncResult<Nothing>
}

/**
 * Cache-first grades repository for one signed-in account. Network parsing
 * lives in [GradesApi], persistence in [GradesCache], and session renewal /
 * conflict handling is delegated back to the auth layer.
 */
class GradesRepository(
    private val accountKey: String,
    private val api: GradesApi,
    private val cache: GradesCache,
    private val renewSession: suspend () -> Boolean,
    private val reportSessionConflict: suspend () -> Unit,
) {

    suspend fun cachedReport(semesterId: String): GradesReport? =
        cache.getReport(accountKey, semesterId)

    suspend fun syncReport(
        semesterId: String,
        semesterLabel: String,
    ): GradesSyncResult<GradesReport> {
        var result = api.fetchReport(semesterId, semesterLabel)
        if (result is GradesApiResult.SessionExpired) {
            result = if (renewSession()) {
                api.fetchReport(semesterId, semesterLabel)
            } else {
                GradesApiResult.Failure(GradesError.SESSION_EXPIRED)
            }
        }

        return when (result) {
            is GradesApiResult.Success -> {
                cache.saveReport(accountKey, result.value)
                GradesSyncResult.Success(result.value)
            }

            is GradesApiResult.Failure -> GradesSyncResult.Failure(result.error)
            GradesApiResult.SessionExpired ->
                GradesSyncResult.Failure(GradesError.SESSION_EXPIRED)

            GradesApiResult.SessionConflict -> {
                reportSessionConflict()
                GradesSyncResult.Failure(GradesError.SESSION_CONFLICT)
            }
        }
    }
}
