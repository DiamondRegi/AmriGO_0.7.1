package dev.aums.blink.data.sites

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Current folder shown in Settings; the course subfolder is added per download. */
data class SiteDownloadLocation(
    val label: String,
    val isCustom: Boolean,
    val available: Boolean,
)

data class DownloadedSiteFile(
    val uri: String,
    val name: String,
    val mimeType: String,
)

sealed interface SaveSiteFileResult {
    data class Saved(val file: DownloadedSiteFile) : SaveSiteFileResult
    data class Failure(val message: String) : SaveSiteFileResult
}

/**
 * Persistent download destination for Sites files.
 *
 * By default files are written to shared storage as
 * `Internal storage/Download/AUMS/<course code>/<file>` through MediaStore
 * (Android 10+), or app external storage below Android 10. The student can
 * choose any folder through the system folder picker in Settings; that tree
 * URI is persisted and receives the same `<course code>` subfolders. Existing
 * files are looked up before downloading so repeated taps open the saved file
 * without another portal request.
 */
class SiteDownloadStore(private val context: Context) {

    private val resolver = context.contentResolver
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun currentLocation(): SiteDownloadLocation {
        val raw = prefs.getString(KEY_TREE_URI, null)
        if (raw.isNullOrBlank()) {
            return SiteDownloadLocation(
                label = defaultLabel(),
                isCustom = false,
                available = true,
            )
        }
        val uri = runCatching { Uri.parse(raw) }.getOrNull()
        if (uri == null) {
            return SiteDownloadLocation(
                label = defaultLabel(),
                isCustom = false,
                available = true,
            )
        }
        return SiteDownloadLocation(
            label = prefs.getString(KEY_TREE_LABEL, null)
                ?.takeIf { it.isNotBlank() }
                ?: treeLabel(uri),
            isCustom = true,
            available = hasPersistedWrite(uri),
        )
    }

    fun setCustomLocation(treeUri: Uri): Boolean = runCatching {
        resolver.takePersistableUriPermission(
            treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        prefs.edit()
            .putString(KEY_TREE_URI, treeUri.toString())
            .putString(KEY_TREE_LABEL, treeLabel(treeUri))
            .apply()
        true
    }.getOrDefault(false)

    fun useDefaultLocation() {
        prefs.getString(KEY_TREE_URI, null)?.let { raw ->
            runCatching {
                val uri = Uri.parse(raw)
                resolver.releasePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        prefs.edit()
            .remove(KEY_TREE_URI)
            .remove(KEY_TREE_LABEL)
            .apply()
    }

    suspend fun findExisting(courseCode: String, fileName: String): DownloadedSiteFile? =
        withContext(Dispatchers.IO) {
            val safeName = safeFileName(fileName)
            val course = courseFolder(courseCode)
            runCatching {
                val treeUri = customTreeUri()
                if (treeUri != null) {
                    findInTree(treeUri, course, safeName)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    findInMediaStore(course, safeName)
                } else {
                    findInLegacyDir(course, safeName)
                }
            }.getOrNull()
        }

    suspend fun saveFile(
        courseCode: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): SaveSiteFileResult = withContext(Dispatchers.IO) {
        val safeName = safeFileName(fileName)
        val course = courseFolder(courseCode)
        val mime = normalizedMimeType(mimeType, safeName)
        runCatching {
            val treeUri = customTreeUri()
            if (treeUri != null) {
                saveInTree(treeUri, course, safeName, mime, bytes)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveInMediaStore(course, safeName, mime, bytes)
            } else {
                saveInLegacyDir(course, safeName, mime, bytes)
            }
        }.getOrElse {
            SaveSiteFileResult.Failure(
                "Couldn't save this file to the download folder. Check free space and try again.",
            )
        }
    }

    // --- Custom SAF folder --------------------------------------------------

    private fun customTreeUri(): Uri? =
        prefs.getString(KEY_TREE_URI, null)
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }

    private fun hasPersistedWrite(treeUri: Uri): Boolean =
        resolver.persistedUriPermissions.any { permission ->
            permission.uri == treeUri && permission.isWritePermission
        }

    private fun treeLabel(uri: Uri): String {
        val documentId = runCatching { DocumentsContract.getTreeDocumentId(uri) }
            .getOrNull()
            ?: return "Selected folder"
        val volume = documentId.substringBefore(':', missingDelimiterValue = "")
        val path = documentId.substringAfter(':', missingDelimiterValue = "")
            .trim('/')
        val volumeLabel = when {
            volume.equals("primary", ignoreCase = true) -> "Internal storage"
            volume.isNotBlank() -> "Storage/$volume"
            else -> "Internal storage"
        }
        return if (path.isBlank() || path == ".") volumeLabel else "$volumeLabel/$path"
    }

    private fun treeRootDocument(treeUri: Uri): Uri =
        DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri),
        )

    private fun treeDocumentUri(treeUri: Uri, documentId: String): Uri =
        DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)

    private fun treeChildren(treeUri: Uri, parentDocumentUri: Uri): List<TreeChild> {
        val parentId = DocumentsContract.getDocumentId(parentDocumentUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        val children = mutableListOf<TreeChild>()
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            )
            val nameIndex = cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            )
            val mimeIndex = cursor.getColumnIndexOrThrow(
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
            while (cursor.moveToNext()) {
                val id = cursor.getString(idIndex).orEmpty()
                if (id.isBlank()) continue
                children += TreeChild(
                    documentId = id,
                    name = cursor.getString(nameIndex).orEmpty(),
                    mimeType = cursor.getString(mimeIndex).orEmpty(),
                )
            }
        }
        return children
    }

    private data class TreeChild(
        val documentId: String,
        val name: String,
        val mimeType: String,
    )

    private fun findInTree(
        treeUri: Uri,
        course: String,
        fileName: String,
    ): DownloadedSiteFile? {
        if (!hasPersistedWrite(treeUri)) return null
        val root = treeRootDocument(treeUri)
        val courseFolder = treeChildren(treeUri, root).firstOrNull { child ->
            child.name == course && child.mimeType == DocumentsContract.Document.MIME_TYPE_DIR
        } ?: return null
        val folderUri = treeDocumentUri(treeUri, courseFolder.documentId)
        val file = treeChildren(treeUri, folderUri).firstOrNull { child ->
            child.name == fileName && child.mimeType != DocumentsContract.Document.MIME_TYPE_DIR
        } ?: return null
        return DownloadedSiteFile(
            uri = treeDocumentUri(treeUri, file.documentId).toString(),
            name = file.name,
            mimeType = normalizedMimeType(file.mimeType, file.name),
        )
    }

    private fun ensureTreeCourseFolder(treeUri: Uri, course: String): Uri? {
        val root = treeRootDocument(treeUri)
        val existing = treeChildren(treeUri, root).firstOrNull { child ->
            child.name == course && child.mimeType == DocumentsContract.Document.MIME_TYPE_DIR
        }
        if (existing != null) return treeDocumentUri(treeUri, existing.documentId)
        val created = DocumentsContract.createDocument(
            resolver,
            root,
            DocumentsContract.Document.MIME_TYPE_DIR,
            course,
        ) ?: return null
        val createdId = runCatching { DocumentsContract.getDocumentId(created) }.getOrNull()
        return if (createdId.isNullOrBlank()) created else treeDocumentUri(treeUri, createdId)
    }

    private fun saveInTree(
        treeUri: Uri,
        course: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): SaveSiteFileResult {
        if (!hasPersistedWrite(treeUri)) {
            return SaveSiteFileResult.Failure(
                "The chosen download folder is no longer available. Choose it again in Settings.",
            )
        }
        val existing = runCatching { findInTree(treeUri, course, fileName) }.getOrNull()
        if (existing != null) return SaveSiteFileResult.Saved(existing)
        val folderUri = ensureTreeCourseFolder(treeUri, course)
            ?: return SaveSiteFileResult.Failure(
                "Couldn't create the course folder in the chosen download folder.",
            )
        val created = runCatching {
            DocumentsContract.createDocument(resolver, folderUri, mimeType, fileName)
        }.getOrNull() ?: return SaveSiteFileResult.Failure(
            "Couldn't save this file to the chosen download folder.",
        )
        return try {
            val output = resolver.openOutputStream(created, "w")
                ?: throw IOException("No output stream")
            output.use { stream -> stream.write(bytes) }
            SaveSiteFileResult.Saved(
                DownloadedSiteFile(
                    uri = created.toString(),
                    name = fileName,
                    mimeType = mimeType,
                ),
            )
        } catch (_: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, created) }
            SaveSiteFileResult.Failure(
                "Couldn't save this file to the chosen download folder. Check free space and try again.",
            )
        }
    }

    // --- Default shared Downloads (Android 10+) ---------------------------

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun findInMediaStore(course: String, fileName: String): DownloadedSiteFile? {
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.MIME_TYPE,
        )
        val selection = "${MediaStore.Downloads.RELATIVE_PATH} = ? AND " +
            "${MediaStore.Downloads.DISPLAY_NAME} = ?"
        val args = arrayOf(mediaRelativePath(course), fileName)
        resolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            args,
            "${MediaStore.Downloads._ID} DESC",
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(0)
                val displayName = cursor.getString(1).orEmpty().ifBlank { fileName }
                val mime = normalizedMimeType(cursor.getString(2).orEmpty(), displayName)
                return DownloadedSiteFile(
                    uri = ContentUris.withAppendedId(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        id,
                    ).toString(),
                    name = displayName,
                    mimeType = mime,
                )
            }
        }
        return null
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveInMediaStore(
        course: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): SaveSiteFileResult {
        findInMediaStore(course, fileName)?.let { existing ->
            return SaveSiteFileResult.Saved(existing)
        }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, mediaRelativePath(course))
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return SaveSiteFileResult.Failure(
                "Couldn't create the file in Download/AUMS. Check free space and try again.",
            )
        return try {
            val output = resolver.openOutputStream(uri)
                ?: throw IOException("No output stream")
            output.use { stream -> stream.write(bytes) }
            val done = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(uri, done, null, null)
            SaveSiteFileResult.Saved(
                DownloadedSiteFile(
                    uri = uri.toString(),
                    name = fileName,
                    mimeType = mimeType,
                ),
            )
        } catch (_: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            SaveSiteFileResult.Failure(
                "Couldn't save this file to Download/AUMS. Check free space and try again.",
            )
        }
    }

    // --- Legacy app external storage (Android 8/9) ------------------------

    private fun legacyRoot(): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.filesDir
        return File(base, DEFAULT_ROOT)
    }

    private fun legacyFile(course: String, fileName: String): File =
        File(File(legacyRoot(), course), fileName)

    private fun legacyUri(file: File): String =
        FileProvider.getUriForFile(context, "${context.packageName}.files", file).toString()

    private fun findInLegacyDir(course: String, fileName: String): DownloadedSiteFile? {
        val file = legacyFile(course, fileName)
        if (!file.isFile) return null
        return DownloadedSiteFile(
            uri = legacyUri(file),
            name = file.name,
            mimeType = normalizedMimeType("", file.name),
        )
    }

    private fun saveInLegacyDir(
        course: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): SaveSiteFileResult {
        findInLegacyDir(course, fileName)?.let { existing ->
            return SaveSiteFileResult.Saved(existing)
        }
        val file = legacyFile(course, fileName)
        val folder = file.parentFile
        if (folder == null || (!folder.exists() && !folder.mkdirs())) {
            return SaveSiteFileResult.Failure(
                "Couldn't create the download folder. Check free space and try again.",
            )
        }
        file.writeBytes(bytes)
        runCatching {
            MediaScannerConnection.scanFile(
                context,
                arrayOf(file.absolutePath),
                arrayOf(mimeType),
                null,
            )
        }
        return SaveSiteFileResult.Saved(
            DownloadedSiteFile(
                uri = legacyUri(file),
                name = file.name,
                mimeType = mimeType,
            ),
        )
    }

    // --- Shared helpers -----------------------------------------------------

    private fun defaultLabel(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "Internal storage/Download/$DEFAULT_ROOT"
        } else {
            "App storage/Download/$DEFAULT_ROOT"
        }

    private fun normalizedMimeType(raw: String, fileName: String): String {
        val trimmed = raw.substringBefore(';').trim()
        if (trimmed.isNotBlank() && !trimmed.equals("application/octet-stream", ignoreCase = true)) {
            return trimmed
        }
        return guessMimeType(fileName)
    }

    private fun guessMimeType(fileName: String): String {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        if (extension.isBlank()) return "application/octet-stream"
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "application/octet-stream"
    }

    companion object {
        const val DEFAULT_ROOT = "AUMS"
        const val GENERAL_FOLDER = "General"
        private const val PREFS_NAME = "site_download_location"
        private const val KEY_TREE_URI = "tree_uri"
        private const val KEY_TREE_LABEL = "tree_label"

        internal fun safeFileName(raw: String): String =
            SiteFileStore.sanitize(raw.trim()).ifBlank { "file" }

        internal fun courseFolder(raw: String): String =
            SiteFileStore.sanitize(raw.trim()).trim('.').take(64).ifBlank { GENERAL_FOLDER }

        internal fun mediaRelativePath(courseCode: String): String =
            "Download/$DEFAULT_ROOT/${courseFolder(courseCode)}/"
    }
}
