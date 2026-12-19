package dev.aums.blink.data.sites

import android.content.Context
import androidx.core.content.FileProvider
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Stores downloaded/selected site files in the app cache so they can be opened
 * with the device's document viewers through a FileProvider. The whole folder
 * is deleted by logout and Settings > Clear cache.
 */
class SiteFileStore(private val cacheDir: File) {

    private val root = File(cacheDir, FOLDER_NAME)
    private val counter = AtomicLong(0)

    suspend fun save(name: String, bytes: ByteArray): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(root, "downloads")
            if (!dir.exists() && !dir.mkdirs()) return@runCatching null
            val safeName = sanitize(name).ifBlank { "file" }
            val unique = "${System.currentTimeMillis()}_${counter.incrementAndGet()}_$safeName"
            val target = File(dir, unique)
            target.writeBytes(bytes)
            target.absolutePath
        }.getOrNull()
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        runCatching {
            if (root.exists()) root.deleteRecursively()
        }
        Unit
    }

    fun clearAllSync() {
        runCatching {
            if (root.exists()) root.deleteRecursively()
        }
    }

    fun uriFor(context: Context, path: String): android.net.Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.files", File(path))

    companion object {
        const val FOLDER_NAME = "sites_files"
        private val unsafe = Regex("[^A-Za-z0-9._-]")

        internal fun sanitize(raw: String): String =
            raw.substringAfterLast('/')
                .substringAfterLast('\\')
                .replace(unsafe, "_")
                .trim('.')
                .take(96)
    }
}
