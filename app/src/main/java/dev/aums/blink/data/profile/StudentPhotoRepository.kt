package dev.aums.blink.data.profile

import dev.aums.blink.data.cache.AttendanceCache
import kotlinx.coroutines.flow.Flow

/**
 * Cache-first profile photo for one signed-in account.
 *
 * Settings observes the cached bytes from Room, and each sign-in triggers one
 * background refresh. Failed refreshes keep the last cached photo; a portal
 * answer of "no photo" clears it. Session expiry gets one transparent renewal,
 * and session conflicts are reported to auth like the other repositories.
 */
class StudentPhotoRepository(
    private val accountKey: String,
    private val api: StudentPhotoApi,
    private val cache: AttendanceCache,
    private val renewSession: suspend () -> Boolean,
    private val reportSessionConflict: suspend () -> Unit,
) {

    fun observePhoto(): Flow<ByteArray?> = cache.observeStudentPhoto(accountKey)

    suspend fun refresh() {
        val cachedPersonId = cache.getStudentPhotoPersonId(accountKey)
        var result = api.fetchPhoto(cachedPersonId)
        if (result is StudentPhotoResult.SessionExpired) {
            result = if (renewSession()) {
                api.fetchPhoto(cachedPersonId)
            } else {
                StudentPhotoResult.Failure
            }
        }

        when (result) {
            is StudentPhotoResult.Success ->
                cache.saveStudentPhoto(accountKey, result.bytes, result.personId)
            StudentPhotoResult.NoPhoto -> cache.deleteStudentPhoto(accountKey)
            StudentPhotoResult.SessionConflict -> reportSessionConflict()
            StudentPhotoResult.SessionExpired,
            StudentPhotoResult.Failure,
            -> Unit
        }
    }
}
