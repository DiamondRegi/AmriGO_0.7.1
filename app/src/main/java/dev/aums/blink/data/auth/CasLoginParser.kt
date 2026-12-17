package dev.aums.blink.data.auth

import okhttp3.HttpUrl
import org.jsoup.Jsoup

data class CasLoginForm(
    val actionUrl: String,
    val fields: Map<String, String>,
)

/**
 * Pure HTML parsing for the Apereo CAS 4.x login page used by AUMS.
 * Kept separate from networking so it can be unit-tested without a device.
 */
object CasLoginParser {

    fun parse(html: String, baseUrl: HttpUrl): CasLoginForm? {
        val document = Jsoup.parse(html, baseUrl.toString())
        val form = document.selectFirst("form#fm1")
            ?: document.selectFirst("form:has(input[name=username])")
            ?: return null

        val hasUsername = form.selectFirst("input[name=username]") != null
        val hasPassword = form.selectFirst("input[name=password]") != null
        if (!hasUsername || !hasPassword) return null

        val action = form.absUrl("action").ifBlank { baseUrl.toString() }
        val fields = linkedMapOf<String, String>()
        form.select("input[type=hidden]").forEach { input ->
            val name = input.attr("name").trim()
            if (name.isNotEmpty() && name != "username" && name != "password") {
                fields[name] = input.attr("value")
            }
        }
        if ("_eventId" !in fields) fields["_eventId"] = "submit"
        if ("submit" !in fields) fields["submit"] = "LOGIN"

        return CasLoginForm(actionUrl = action, fields = fields)
    }

    fun hasLoginForm(html: String): Boolean {
        val document = Jsoup.parse(html)
        return document.selectFirst("form#fm1") != null ||
            document.selectFirst("input[name=username]") != null
    }

    fun hasInvalidCredentials(html: String): Boolean =
        html.contains("Invalid credentials", ignoreCase = true)

    /**
     * Best-effort detection for portal pages that reject or terminate a session
     * because the account is active elsewhere. The portal is undocumented, so
     * match only unambiguous phrases to avoid flagging normal dashboard copy.
     */
    fun hasSessionConflict(html: String): Boolean {
        val text = html.lowercase()
        return CONFLICT_MARKERS.any { marker -> text.contains(marker) }
    }

    private val CONFLICT_MARKERS = listOf(
        "already logged in",
        "already signed in",
        "another device",
        "another session",
        "another computer",
        "another browser",
        "other device",
        "already active session",
        "only one active session",
        "concurrent session",
        "session conflict",
        "multiple sessions",
        "maximum number of sessions",
        "logged in from another",
        "logged in elsewhere",
        "signed in elsewhere",
        "session has been terminated",
        "session was terminated",
    )
}
