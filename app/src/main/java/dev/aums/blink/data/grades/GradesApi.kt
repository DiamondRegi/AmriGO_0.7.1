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
 * OkHttp client and encrypted cookie jar. Selecting a semester is a single POST
 * and works without loading the init page first.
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
            val request = Request.Builder()
                .url(endpoints.pageUrl)
                .post(endpoints.formBody(semesterId))
                .build()
            httpClientProvider().newCall(request).await().use { response ->
                val html = response.body?.string().orEmpty()
                val finalUrl = response.request.url
                when {
                    CasLoginParser.hasSessionConflict(html) -> GradesApiResult.SessionConflict
                    PortalEndpoints.isCasLoginUrl(finalUrl) -> GradesApiResult.SessionExpired
                    response.isSuccessful && CasLoginParser.hasLoginForm(html) ->
                        GradesApiResult.SessionExpired

                    !response.isSuccessful -> GradesApiResult.Failure(GradesError.UNKNOWN)
                    else -> {
                        val report = GradesParser.parseReport(
                            html = html,
                            semesterId = semesterId,
                            semesterLabel = semesterLabel,
                            fetchedAt = System.currentTimeMillis(),
                        )
                        if (report == null) {
                            GradesApiResult.Failure(GradesError.PORTAL_CHANGED)
                        } else {
                            GradesApiResult.Success(report)
                        }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            GradesApiResult.Failure(GradesError.NETWORK)
        } catch (_: Exception) {
            GradesApiResult.Failure(GradesError.UNKNOWN)
        }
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
