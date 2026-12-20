package dev.aums.blink.data.grades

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
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

sealed interface GradesApiResult<out T> {
    data class Success<T>(val value: T) : GradesApiResult<T>
    data object SessionExpired : GradesApiResult<Nothing>
    data object SessionConflict : GradesApiResult<Nothing>
    data class Failure(val error: GradesError) : GradesApiResult<Nothing>
}

/**
 * Direct call to the AUMS View Grades page using the active auth session's
 * OkHttp client and encrypted cookie jar.
 *
 * The page-level controller needs its screen state initialized before it can
 * accept a semester change: a POST without the preceding GET fails inside the
 * portal with `Specified row (-1) is out of range.` and redirects to its error
 * page. Always GET the init page first, then POST the selected semester.
 */
class GradesApi(
    private val httpClientProvider: () -> OkHttpClient,
    private val endpoints: GradesEndpoints = GradesEndpoints,
) {

    suspend fun fetchReport(
        semesterId: String,
        semesterLabel: String,
    ): GradesApiResult<GradesReport> = withContext(Dispatchers.IO) {
        try {
            val client = httpClientProvider()
            val initRequest = Request.Builder()
                .url(endpoints.pageUrl)
                .get()
                .build()
            when (val init = execute(client, initRequest)) {
                is PageOutcome.Success -> Unit
                PageOutcome.SessionExpired -> return@withContext GradesApiResult.SessionExpired
                PageOutcome.SessionConflict -> return@withContext GradesApiResult.SessionConflict
                is PageOutcome.Failure -> return@withContext GradesApiResult.Failure(init.error)
            }

            val request = Request.Builder()
                .url(endpoints.pageUrl)
                .post(endpoints.formBody(semesterId))
                .build()
            when (val outcome = execute(client, request)) {
                is PageOutcome.Success -> {
                    val report = GradesParser.parseReport(
                        html = outcome.html,
                        semesterId = semesterId,
                        semesterLabel = semesterLabel,
                        fetchedAt = System.currentTimeMillis(),
                    )
                    when {
                        report != null -> GradesApiResult.Success(report)
                        outcome.finalUrl.isPortalErrorPage() ->
                            GradesApiResult.Failure(GradesError.UNKNOWN)

                        else -> GradesApiResult.Failure(GradesError.PORTAL_CHANGED)
                    }
                }

                PageOutcome.SessionExpired -> GradesApiResult.SessionExpired
                PageOutcome.SessionConflict -> GradesApiResult.SessionConflict
                is PageOutcome.Failure -> GradesApiResult.Failure(outcome.error)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            GradesApiResult.Failure(GradesError.NETWORK)
        } catch (_: Exception) {
            GradesApiResult.Failure(GradesError.UNKNOWN)
        }
    }

    private suspend fun execute(client: OkHttpClient, request: Request): PageOutcome {
        return client.newCall(request).await().use { response ->
            val html = response.body?.string().orEmpty()
            val finalUrl = response.request.url
            when {
                CasLoginParser.hasSessionConflict(html) -> PageOutcome.SessionConflict
                PortalEndpoints.isCasLoginUrl(finalUrl) -> PageOutcome.SessionExpired
                response.isSuccessful && CasLoginParser.hasLoginForm(html) ->
                    PageOutcome.SessionExpired

                !response.isSuccessful -> PageOutcome.Failure(GradesError.UNKNOWN)
                else -> PageOutcome.Success(html = html, finalUrl = finalUrl)
            }
        }
    }

    private sealed interface PageOutcome {
        data class Success(val html: String, val finalUrl: HttpUrl) : PageOutcome
        data object SessionExpired : PageOutcome
        data object SessionConflict : PageOutcome
        data class Failure(val error: GradesError) : PageOutcome
    }
}

private fun HttpUrl.isPortalErrorPage(): Boolean =
    encodedPath.endsWith("/ErrorPageDisplay.jsp", ignoreCase = true)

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
