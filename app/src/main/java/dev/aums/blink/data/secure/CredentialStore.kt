package dev.aums.blink.data.secure

import org.json.JSONObject

data class SavedCredentials(
    val username: String,
    val password: String,
)

/**
 * Stores the remembered AUMS login inside [KeystoreSecureStore].
 * Only used when the student opts into "Remember me".
 */
class CredentialStore(private val secureStore: KeystoreSecureStore) {

    fun load(): SavedCredentials? {
        val raw = secureStore.get(KEY) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            val username = json.getString("username")
            val password = json.getString("password")
            if (username.isBlank() || password.isEmpty()) {
                null
            } else {
                SavedCredentials(username = username, password = password)
            }
        }.getOrNull()
    }

    fun save(credentials: SavedCredentials): Boolean {
        val raw = JSONObject()
            .put("username", credentials.username)
            .put("password", credentials.password)
            .toString()
        return secureStore.put(KEY, raw)
    }

    fun clear() {
        secureStore.remove(KEY)
    }

    private companion object {
        const val KEY = "saved_credentials_v1"
    }
}
