package dev.aums.blink.data.auth

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * The small, stable set of AUMS URLs the auth layer needs.
 * Keep portal paths here so a portal change is a one-file fix.
 */
object PortalEndpoints {

    const val BASE_URL = "https://aumsam.amrita.edu"

    private const val PORTAL_HOME_PATH = "/aums/Jsp/Core_Common/index.jsp?task=off"
    private const val CAS_LOGIN_PATH = "/cas/login"

    val portalHomeUrl: HttpUrl = "$BASE_URL$PORTAL_HOME_PATH".toHttpUrl()

    val casLoginUrl: HttpUrl = "$BASE_URL$CAS_LOGIN_PATH".toHttpUrl()
        .newBuilder()
        .addQueryParameter("service", "$BASE_URL$PORTAL_HOME_PATH")
        .build()

    fun isCasLoginUrl(url: HttpUrl): Boolean =
        url.encodedPath == CAS_LOGIN_PATH || url.encodedPath.startsWith("$CAS_LOGIN_PATH/")
}
