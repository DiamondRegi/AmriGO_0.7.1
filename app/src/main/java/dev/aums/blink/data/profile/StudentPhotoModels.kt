package dev.aums.blink.data.profile

/**
 * Outcome of a photo fetch from the portal home page + FileUploadServlet.
 * Bytes are the raw image so the cache can store them unchanged.
 */
sealed interface StudentPhotoResult {
    data class Success(
        val bytes: ByteArray,
        val personId: String? = null,
    ) : StudentPhotoResult
    data object NoPhoto : StudentPhotoResult
    data object SessionExpired : StudentPhotoResult
    data object SessionConflict : StudentPhotoResult
    data object Failure : StudentPhotoResult
}
