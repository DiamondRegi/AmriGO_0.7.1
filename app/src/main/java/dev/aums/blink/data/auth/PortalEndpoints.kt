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
    private const val FILE_UPLOAD_PATH = "/aums/FileUploadServlet"

    private const val ACTION_SHOW_PERSON_PHOTO = "UMS-SRMHR_SHOW_PERSON_PHOTO"

    val portalHomeUrl: HttpUrl = "$BASE_URL$PORTAL_HOME_PATH".toHttpUrl()

    val casLoginUrl: HttpUrl = "$BASE_URL$CAS_LOGIN_PATH".toHttpUrl()
        .newBuilder()
        .addQueryParameter("service", "$BASE_URL$PORTAL_HOME_PATH")
        .build()

    /**
     * The portal home page embeds a per-person token and points its header
     * avatar at this servlet action. Keep the path here so markup changes stay
     * isolated.
     */
    fun studentPhotoUrl(personId: String): HttpUrl =
        "$BASE_URL$FILE_UPLOAD_PATH".toHttpUrl()
            .newBuilder()
            .addQueryParameter("action", ACTION_SHOW_PERSON_PHOTO)
            .addQueryParameter("personId", personId)
            .build()

    fun isCasLoginUrl(url: HttpUrl): Boolean =
        url.encodedPath == CAS_LOGIN_PATH || url.encodedPath.startsWith("$CAS_LOGIN_PATH/")
}
