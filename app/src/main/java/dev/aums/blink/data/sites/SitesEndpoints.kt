package dev.aums.blink.data.sites

import dev.aums.blink.data.auth.PortalEndpoints
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Portal URLs used by the Sites feature. Most content/resource URLs come from
 * anchors in the portal HTML and are resolved there; only stable entry points
 * live here.
 */
object SitesEndpoints {

    val portalLoginUrl: HttpUrl = "${PortalEndpoints.BASE_URL}/portal/login".toHttpUrl()

    fun portalSiteUrl(siteId: String): HttpUrl =
        "${PortalEndpoints.BASE_URL}/portal/site/${siteId.trim()}".toHttpUrl()

    fun resourceGroupUrl(siteId: String): HttpUrl =
        "${PortalEndpoints.BASE_URL}/access/content/group/${siteId.trim()}/".toHttpUrl()

    /**
     * Sakai keeps the last opened assignment panel in server-side tool state,
     * so a bare tool URL can return a detail page. doView_student resets the
     * Assignments tool to its list view before loading.
     */
    fun assignmentListUrl(toolUrl: String): String? =
        toolUrl.toHttpUrlOrNull()
            ?.newBuilder()
            ?.setQueryParameter("sakai_action", "doView_student")
            ?.build()
            ?.toString()
}
