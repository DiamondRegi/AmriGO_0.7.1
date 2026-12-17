package dev.aums.blink.data.secure

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts small auth payloads with a device-bound Android Keystore key.
 *
 * Ciphertext format: base64(iv) + ":" + base64(ciphertext).
 * The key never leaves the Keystore; values are AES-256-GCM authenticated.
 * If the key is invalidated (lock-screen reset, etc.) reads fail closed and
 * the unreadable entry is removed so the user is sent back to login.
 */
class KeystoreSecureStore(context: Context) {

    private val appContext = context.applicationContext

    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val keyStore by lazy {
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    }

    @Synchronized
    fun put(key: String, value: String): Boolean {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val ciphertext = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            val payload = buildString {
                append(Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                append(IV_SEPARATOR)
                append(Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            }
            prefs.edit().putString(key, payload).commit()
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    fun get(key: String): String? {
        val payload = prefs.getString(key, null) ?: return null
        val parts = payload.split(IV_SEPARATOR, limit = 2)
        if (parts.size != 2) {
            prefs.edit().remove(key).apply()
            return null
        }
        return try {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                existingKey() ?: return null,
                GCMParameterSpec(GCM_TAG_BITS, iv),
            )
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            prefs.edit().remove(key).apply()
            null
        }
    }

    @Synchronized
    fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    /** Clears all encrypted auth data and retires the Keystore key. */
    @Synchronized
    fun clearAll() {
        prefs.edit().clear().commit()
        runCatching { keyStore.deleteEntry(KEY_ALIAS) }
    }

    private fun existingKey(): SecretKey? = runCatching {
        keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    }.getOrNull()

    private fun getOrCreateKey(): SecretKey {
        existingKey()?.let { return it }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE,
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "aums_blink_auth_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
        const val IV_SEPARATOR = ":"
        const val PREFS_NAME = "aums_blink_secure_auth"
    }
}
