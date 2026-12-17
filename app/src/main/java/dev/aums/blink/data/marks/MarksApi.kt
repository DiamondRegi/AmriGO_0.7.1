package dev.aums.blink.data.marks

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

sealed interface MarksApiResult<out T> {
    data class Success<T>(val value: T) : MarksApiResult<T>
    data object SessionExpired : MarksApiResult<Nothing>
    data object SessionConflict : MarksApiResult<Nothing>
    data class Failure(val error: MarksError) : MarksApiResult<Nothing>
}

/**
 * Direct calls to the AUMS View Published Marks page using the active auth
 * session's OkHttp client and encrypted cookie jar.
 *
 * The init page is fetched first so the portal establishes its page state, then
 * the semester-selection action returns the published marks matrix.
 */
class MarksApi(
    private val httpClientProvider: () -> OkHttpClient,
    private val endpoints: MarksEndpoints = MarksEndpoints,
) {

    suspend fun fetchSemesterOptions(): MarksApiResult<MarksSemesterPage> =
        withContext(Dispatchers.IO) {
            when (val page = getPage()) {
                is PageOutcome.Success -> {
                    val parsed = MarksParser.parseSemesters(page.html)
                    if (parsed == null) {
                        MarksApiResult.Failure(MarksError.PORTAL_CHANGED)
                    } else {
                        MarksApiResult.Success(parsed)
                    }
                }

                PageOutcome.SessionExpired -> MarksApiResult.SessionExpired
                PageOutcome.SessionConflict -> MarksApiResult.SessionConflict
                is PageOutcome.Failure -> MarksApiResult.Failure(page.error)
            }
        }

    suspend fun fetchReport(
        semesterId: String,
        semesterLabel: String,
    ): MarksApiResult<MarksReport> = withContext(Dispatchers.IO) {
        when (val init = getPage()) {
            is PageOutcome.Success -> Unit
            PageOutcome.SessionExpired -> return@withContext MarksApiResult.SessionExpired
            PageOutcome.SessionConflict -> return@withContext MarksApiResult.SessionConflict
            is PageOutcome.Failure -> return@withContext MarksApiResult.Failure(init.error)
        }

        reportFrom(
            outcome = postSemester(semesterId),
            semesterId = semesterId,
            semesterLabel = semesterLabel,
        )
    }

    /**
     * Lightweight discovery probe: selecting a semester directly with the
     * marks action tells whether that semester has published marks, without
     * loading the init page first. Used only to filter the semester selector.
     */
    suspend fun probeReport(
        semesterId: String,
        semesterLabel: String,
    ): MarksApiResult<MarksReport> = withContext(Dispatchers.IO) {
        reportFrom(
            outcome = postSemester(semesterId),
            semesterId = semesterId,
            semesterLabel = semesterLabel,
        )
    }

    private fun reportFrom(
        outcome: PageOutcome,
        semesterId: String,
        semesterLabel: String,
    ): MarksApiResult<MarksReport> = when (outcome) {
        is PageOutcome.Success -> {
            val report = MarksParser.parseReport(
                html = outcome.html,
                semesterId = semesterId,
                semesterLabel = semesterLabel,
                fetchedAt = System.currentTimeMillis(),
            )
            if (report == null) {
                MarksApiResult.Failure(MarksError.PORTAL_CHANGED)
            } else {
                MarksApiResult.Success(report)
            }
        }

        PageOutcome.SessionExpired -> MarksApiResult.SessionExpired
        PageOutcome.SessionConflict -> MarksApiResult.SessionConflict
        is PageOutcome.Failure -> MarksApiResult.Failure(outcome.error)
    }

    private suspend fun getPage(): PageOutcome = execute(
        Request.Builder()
            .url(endpoints.pageUrl)
            .get()
            .build(),
    )

    private suspend fun postSemester(semesterId: String): PageOutcome = execute(
        Request.Builder()
            .url(endpoints.pageUrl)
            .post(endpoints.formBody(semesterId))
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

                    !response.isSuccessful -> PageOutcome.Failure(MarksError.UNKNOWN)
                    else -> PageOutcome.Success(html)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            PageOutcome.Failure(MarksError.NETWORK)
        } catch (_: Exception) {
            PageOutcome.Failure(MarksError.UNKNOWN)
        }
    }

    private sealed interface PageOutcome {
        data class Success(val html: String) : PageOutcome
        data object SessionExpired : PageOutcome
        data object SessionConflict : PageOutcome
        data class Failure(val error: MarksError) : PageOutcome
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
