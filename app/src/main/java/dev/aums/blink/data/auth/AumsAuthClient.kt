package dev.aums.blink.data.auth

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request

enum class LoginResult {
    SUCCESS,
    INVALID_CREDENTIALS,
    SESSION_CONFLICT,
    NETWORK_ERROR,
    PORTAL_CHANGED,
    UNKNOWN,
}

enum class SessionStatus {
    VALID,
    EXPIRED,
    CONFLICT,
    NETWORK_ERROR,
    UNKNOWN,
}

/**
 * Talks to the AUMS CAS login flow directly.
 *
 * The client owns no credentials. Callers pass them in for one login attempt,
 * and OkHttp's cookie jar (supplied by the caller) retains the resulting
 * session cookies. Nothing sensitive is logged here.
 */
class AumsAuthClient(
    private val httpClient: OkHttpClient,
    private val endpoints: PortalEndpoints = PortalEndpoints,
) {

    suspend fun login(username: String, password: String): LoginResult = withContext(Dispatchers.IO) {
        try {
            val loginPageRequest = Request.Builder()
                .url(endpoints.casLoginUrl)
                .get()
                .build()

            val page = httpClient.newCall(loginPageRequest).execute().use { response ->
                if (!response.isSuccessful) return@withContext LoginResult.UNKNOWN
                val finalUrl = response.request.url
                val html = response.body.string()

                // Already authenticated: CAS redirects straight to the service.
                if (!endpoints.isCasLoginUrl(finalUrl) && !CasLoginParser.hasLoginForm(html)) {
                    return@withContext if (CasLoginParser.hasSessionConflict(html)) {
                        LoginResult.SESSION_CONFLICT
                    } else {
                        LoginResult.SUCCESS
                    }
                }
                html
            }

            val form = CasLoginParser.parse(page, endpoints.casLoginUrl)
                ?: return@withContext LoginResult.PORTAL_CHANGED

            val formBody = FormBody.Builder().apply {
                form.fields.forEach { (name, value) -> add(name, value) }
                add("username", username)
                add("password", password)
            }.build()

            val postRequest = Request.Builder()
                .url(form.actionUrl)
                .post(formBody)
                .build()

            httpClient.newCall(postRequest).execute().use { response ->
                if (!response.isSuccessful) return@withContext LoginResult.UNKNOWN
                val finalUrl = response.request.url
                val html = response.body.string()
                if (endpoints.isCasLoginUrl(finalUrl)) {
                    return@withContext when {
                        CasLoginParser.hasInvalidCredentials(html) -> LoginResult.INVALID_CREDENTIALS
                        CasLoginParser.hasSessionConflict(html) -> LoginResult.SESSION_CONFLICT
                        else -> LoginResult.PORTAL_CHANGED
                    }
                }
                if (CasLoginParser.hasSessionConflict(html)) {
                    LoginResult.SESSION_CONFLICT
                } else {
                    LoginResult.SUCCESS
                }
            }
        } catch (_: IOException) {
            LoginResult.NETWORK_ERROR
        } catch (_: Exception) {
            LoginResult.UNKNOWN
        }
    }

    suspend fun validateSession(): SessionStatus = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(endpoints.portalHomeUrl)
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext SessionStatus.UNKNOWN
                val finalUrl = response.request.url
                if (endpoints.isCasLoginUrl(finalUrl)) {
                    return@withContext SessionStatus.EXPIRED
                }
                val html = response.body.string()
                when {
                    CasLoginParser.hasSessionConflict(html) -> SessionStatus.CONFLICT
                    CasLoginParser.hasLoginForm(html) -> SessionStatus.EXPIRED
                    else -> SessionStatus.VALID
                }
            }
        } catch (_: IOException) {
            SessionStatus.NETWORK_ERROR
        } catch (_: Exception) {
            SessionStatus.UNKNOWN
        }
    }

    companion object {
        fun defaultHttpClient(cookieJar: okhttp3.CookieJar): OkHttpClient =
            OkHttpClient.Builder()
                .cookieJar(cookieJar)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .callTimeout(45, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
    }
}
