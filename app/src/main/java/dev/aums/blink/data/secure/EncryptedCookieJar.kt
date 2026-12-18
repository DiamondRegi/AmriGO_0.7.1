package dev.aums.blink.data.secure

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import org.json.JSONArray
import org.json.JSONObject

/**
 * OkHttp cookie jar whose contents are encrypted on disk.
 *
 * [persistent] is false when the student did not choose "Remember me"; in that
 * case cookies live in memory only and disappear with the process.
 */
class EncryptedCookieJar(
    private val secureStore: KeystoreSecureStore,
    persistent: Boolean,
) : CookieJar {

    @Volatile
    private var persistent: Boolean = persistent
    private val lock = Any()
    private val cookies = mutableListOf<Cookie>()
    private var loaded = false

    /**
     * Turns disk persistence on or off without losing the live in-memory
     * session. Turning it off removes the encrypted cookie payload immediately;
     * turning it on writes the current cookies so the next launch can reuse them.
     */
    fun setPersistence(enabled: Boolean) {
        synchronized(lock) {
            ensureLoaded()
            persistent = enabled
            if (enabled) {
                writeCookies()
            } else {
                secureStore.remove(KEY)
            }
        }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        synchronized(lock) {
            ensureLoaded()
            val now = System.currentTimeMillis()
            for (cookie in cookies) {
                this.cookies.removeAll { existing ->
                    existing.name == cookie.name &&
                        existing.domain == cookie.domain &&
                        existing.path == cookie.path
                }
                // An already-expired cookie is a server-side deletion signal.
                if (cookie.persistent && cookie.expiresAt <= now) continue
                this.cookies += cookie
            }
            this.cookies.removeAll { it.persistent && it.expiresAt <= now }
            if (persistent) writeCookies()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(lock) {
        ensureLoaded()
        val now = System.currentTimeMillis()
        cookies.removeAll { it.persistent && it.expiresAt <= now }
        cookies.filter { it.matches(url) }
    }

    fun clear() {
        synchronized(lock) {
            loaded = true
            cookies.clear()
            secureStore.remove(KEY)
        }
    }

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        if (persistent) {
            cookies += readCookies()
        }
    }

    private fun readCookies(): List<Cookie> {
        val raw = secureStore.get(KEY) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val json = array.getJSONObject(index)
                    val builder = Cookie.Builder()
                        .name(json.getString("name"))
                        .value(json.getString("value"))
                        .path(json.optString("path", "/"))

                    val domain = json.getString("domain")
                    if (json.optBoolean("hostOnly", false)) {
                        builder.hostOnlyDomain(domain)
                    } else {
                        builder.domain(domain)
                    }

                    if (json.optBoolean("persistent", false)) {
                        builder.expiresAt(json.getLong("expiresAt"))
                    }
                    if (json.optBoolean("secure", false)) builder.secure()
                    if (json.optBoolean("httpOnly", false)) builder.httpOnly()

                    val sameSite = json.optString("sameSite", "")
                    if (sameSite.isNotEmpty()) builder.sameSite(sameSite)

                    add(builder.build())
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun writeCookies() {
        val array = JSONArray()
        cookies.forEach { cookie ->
            array.put(
                JSONObject()
                    .put("name", cookie.name)
                    .put("value", cookie.value)
                    .put("domain", cookie.domain)
                    .put("path", cookie.path)
                    .put("expiresAt", cookie.expiresAt)
                    .put("persistent", cookie.persistent)
                    .put("hostOnly", cookie.hostOnly)
                    .put("secure", cookie.secure)
                    .put("httpOnly", cookie.httpOnly)
                    .put("sameSite", cookie.sameSite),
            )
        }
        secureStore.put(KEY, array.toString())
    }

    private companion object {
        const val KEY = "portal_cookies_v1"
    }
}
