package dev.aums.blink.data.attendance

import dev.aums.blink.data.auth.CasLoginParser
import dev.aums.blink.data.auth.PortalEndpoints
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

sealed interface AttendanceApiResult<out T> {
    data class Success<T>(val value: T) : AttendanceApiResult<T>
    data object SessionExpired : AttendanceApiResult<Nothing>
    data object SessionConflict : AttendanceApiResult<Nothing>
    data class Failure(val error: AttendanceError) : AttendanceApiResult<Nothing>
}

/**
 * Direct calls to the AUMS attendance endpoints using the active auth session's
 * OkHttp client (and therefore its encrypted cookie jar).
 *
 * The page is always fetched first, then the semester-change action, then the
 * summary action, mirroring the portal's own JSP workflow.
 */
class AttendanceApi(
    private val httpClientProvider: () -> OkHttpClient,
    private val endpoints: AttendanceEndpoints = AttendanceEndpoints,
) {

    suspend fun fetchSemesterOptions(): AttendanceApiResult<AttendanceSemesterPage> =
        withContext(Dispatchers.IO) {
            when (val page = getPage()) {
                is PageOutcome.Success -> {
                    val parsed = AttendanceParser.parseSemesters(page.html)
                    if (parsed == null) {
                        AttendanceApiResult.Failure(AttendanceError.PORTAL_CHANGED)
                    } else {
                        AttendanceApiResult.Success(parsed)
                    }
                }

                PageOutcome.SessionExpired -> AttendanceApiResult.SessionExpired
                PageOutcome.SessionConflict -> AttendanceApiResult.SessionConflict
                is PageOutcome.Failure -> AttendanceApiResult.Failure(page.error)
            }
        }

    suspend fun fetchReport(
        semesterId: String,
        semesterLabel: String,
    ): AttendanceApiResult<AttendanceReport> = withContext(Dispatchers.IO) {
        val init = getPage()
        when (init) {
            is PageOutcome.Success -> Unit
            PageOutcome.SessionExpired -> return@withContext AttendanceApiResult.SessionExpired
            PageOutcome.SessionConflict -> return@withContext AttendanceApiResult.SessionConflict
            is PageOutcome.Failure -> return@withContext AttendanceApiResult.Failure(init.error)
        }

        val change = postAction(AttendanceEndpoints.ACTION_CHANGE_SEMESTER, semesterId)
        when (change) {
            is PageOutcome.Success -> Unit
            PageOutcome.SessionExpired -> return@withContext AttendanceApiResult.SessionExpired
            PageOutcome.SessionConflict -> return@withContext AttendanceApiResult.SessionConflict
            is PageOutcome.Failure -> return@withContext AttendanceApiResult.Failure(change.error)
        }

        summaryReport(
            summary = postAction(AttendanceEndpoints.ACTION_SHOW_SUMMARY, semesterId),
            semesterId = semesterId,
            semesterLabel = semesterLabel,
        )
    }

    /**
     * Lightweight discovery probe: the summary action reads
     * `htmlPageTopContainer_selectSem` directly, so one POST tells whether a
     * semester has published attendance. Used only to filter the semester
     * selector; full report loads still follow the page flow above.
     */
    suspend fun probeReport(
        semesterId: String,
        semesterLabel: String,
    ): AttendanceApiResult<AttendanceReport> = withContext(Dispatchers.IO) {
        summaryReport(
            summary = postAction(AttendanceEndpoints.ACTION_SHOW_SUMMARY, semesterId),
            semesterId = semesterId,
            semesterLabel = semesterLabel,
        )
    }

    private fun summaryReport(
        summary: PageOutcome,
        semesterId: String,
        semesterLabel: String,
    ): AttendanceApiResult<AttendanceReport> = when (summary) {
        is PageOutcome.Success -> {
            val report = AttendanceParser.parseReport(
                html = summary.html,
                semesterId = semesterId,
                semesterLabel = semesterLabel,
                fetchedAt = System.currentTimeMillis(),
            )
            if (report == null) {
                AttendanceApiResult.Failure(AttendanceError.PORTAL_CHANGED)
            } else {
                AttendanceApiResult.Success(report)
            }
        }

        PageOutcome.SessionExpired -> AttendanceApiResult.SessionExpired
        PageOutcome.SessionConflict -> AttendanceApiResult.SessionConflict
        is PageOutcome.Failure -> AttendanceApiResult.Failure(summary.error)
    }

    private suspend fun getPage(): PageOutcome = execute(
        Request.Builder()
            .url(endpoints.pageUrl)
            .get()
            .build(),
    )

    private suspend fun postAction(action: String, semesterId: String): PageOutcome = execute(
        Request.Builder()
            .url(endpoints.pageUrl)
            .post(endpoints.formBody(action, semesterId))
            .build(),
    )

    private suspend fun execute(request: Request): PageOutcome {
        return try {
            httpClientProvider().newCall(request).await().use { response ->
                val html = response.body.string()
                val finalUrl = response.request.url

                when {
                    CasLoginParser.hasSessionConflict(html) -> PageOutcome.SessionConflict
                    PortalEndpoints.isCasLoginUrl(finalUrl) -> PageOutcome.SessionExpired
                    response.isSuccessful && CasLoginParser.hasLoginForm(html) ->
                        PageOutcome.SessionExpired

                    !response.isSuccessful -> PageOutcome.Failure(AttendanceError.UNKNOWN)
                    else -> PageOutcome.Success(html)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            PageOutcome.Failure(AttendanceError.NETWORK)
        } catch (_: Exception) {
            PageOutcome.Failure(AttendanceError.UNKNOWN)
        }
    }

    private sealed interface PageOutcome {
        data class Success(val html: String) : PageOutcome
        data object SessionExpired : PageOutcome
        data object SessionConflict : PageOutcome
        data class Failure(val error: AttendanceError) : PageOutcome
    }
}

private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(
        object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) {
                    continuation.resumeWithException(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isActive) {
                    continuation.resume(response)
                } else {
                    response.close()
                }
            }
        },
    )
}
