package dev.aums.blink.data.profile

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

/**
 * Fetches the student profile photo through the active auth session.
 *
 * The dashboard supplies the per-person token, then the photo itself comes
 * from the portal's FileUploadServlet as an image response. Session expiry and
 * single-device conflicts are reported the same way as the other APIs.
 */
class StudentPhotoApi(
    private val httpClientProvider: () -> OkHttpClient,
    private val endpoints: PortalEndpoints = PortalEndpoints,
) {

    suspend fun fetchPhoto(cachedPersonId: String? = null): StudentPhotoResult =
        withContext(Dispatchers.IO) {
            // A cached token skips the dashboard scrape; the photo request is the
            // only round trip. When the servlet rejects the token, fall back to
            // scraping the home page once before giving up.
            if (!cachedPersonId.isNullOrBlank()) {
                val direct = fetchPhotoBytes(cachedPersonId)
                if (direct !is StudentPhotoResult.Failure) return@withContext direct
                val home = getHome()
                return@withContext when (home) {
                    is HomeOutcome.Failure -> home.result
                    is HomeOutcome.Success -> fetchPhotoBytes(home.personId)
                }
            }
            val home = getHome()
            when (home) {
                is HomeOutcome.Failure -> home.result
                is HomeOutcome.Success -> fetchPhotoBytes(home.personId)
            }
        }

    private suspend fun getHome(): HomeOutcome {
        return try {
            httpClientProvider().newCall(
                Request.Builder().url(endpoints.portalHomeUrl).get().build(),
            ).await().use { response ->
                val html = response.body?.string().orEmpty()
                val finalUrl = response.request.url
                val parsed = StudentPhotoParser.parse(html)
                when {
                    CasLoginParser.hasSessionConflict(html) -> HomeOutcome.Failure(
                        StudentPhotoResult.SessionConflict,
                    )

                    PortalEndpoints.isCasLoginUrl(finalUrl) || CasLoginParser.hasLoginForm(html) ->
                        HomeOutcome.Failure(StudentPhotoResult.SessionExpired)

                    !response.isSuccessful -> HomeOutcome.Failure(StudentPhotoResult.Failure)

                    else -> when (val page = parsed) {
                        is StudentPhotoPage.Available -> HomeOutcome.Success(page.personId)
                        StudentPhotoPage.NoPhoto -> HomeOutcome.Failure(StudentPhotoResult.NoPhoto)
                        StudentPhotoPage.Unavailable ->
                            HomeOutcome.Failure(StudentPhotoResult.Failure)
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            HomeOutcome.Failure(StudentPhotoResult.Failure)
        } catch (_: Exception) {
            HomeOutcome.Failure(StudentPhotoResult.Failure)
        }
    }

    private suspend fun fetchPhotoBytes(personId: String): StudentPhotoResult {
        val request = Request.Builder()
            .url(endpoints.studentPhotoUrl(personId))
            .get()
            .build()
        return try {
            httpClientProvider().newCall(request).await().use { response ->
                val contentType = response.header("Content-Type").orEmpty()
                val finalUrl = response.request.url
                when {
                    PortalEndpoints.isCasLoginUrl(finalUrl) ->
                        StudentPhotoResult.SessionExpired

                    response.isSuccessful && contentType.startsWith("image/", ignoreCase = true) -> {
                        val bytes = response.body?.bytes()
                        if (bytes != null && bytes.isNotEmpty() && bytes.size <= MAX_PHOTO_BYTES) {
                            StudentPhotoResult.Success(bytes, personId)
                        } else {
                            StudentPhotoResult.Failure
                        }
                    }

                    else -> {
                        val body = response.body?.string().orEmpty()
                        when {
                            CasLoginParser.hasSessionConflict(body) ->
                                StudentPhotoResult.SessionConflict

                            CasLoginParser.hasLoginForm(body) ->
                                StudentPhotoResult.SessionExpired

                            else -> StudentPhotoResult.Failure
                        }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            StudentPhotoResult.Failure
        } catch (_: Exception) {
            StudentPhotoResult.Failure
        }
    }

    private sealed interface HomeOutcome {
        data class Success(val personId: String) : HomeOutcome
        data class Failure(val result: StudentPhotoResult) : HomeOutcome
    }

    private companion object {
        const val MAX_PHOTO_BYTES = 8 * 1024 * 1024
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
