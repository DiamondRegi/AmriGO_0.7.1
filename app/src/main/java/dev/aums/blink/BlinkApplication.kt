package dev.aums.blink

import android.app.Application
import dev.aums.blink.data.attendance.AttendanceApi
import dev.aums.blink.data.attendance.AttendanceRepository
import dev.aums.blink.data.auth.AuthRepository
import dev.aums.blink.data.cache.AttendanceCache
import dev.aums.blink.data.cache.BlinkDatabase
import dev.aums.blink.data.secure.KeystoreSecureStore

class BlinkApplication : Application() {

    val database: BlinkDatabase by lazy {
        BlinkDatabase.create(this)
    }

    private val attendanceCache: AttendanceCache by lazy {
        AttendanceCache(database.attendanceDao())
    }

    val authRepository: AuthRepository by lazy {
        AuthRepository(
            secureStore = KeystoreSecureStore(this),
            onLogout = { attendanceCache.clearAll() },
        )
    }

    private val attendanceApi: AttendanceApi by lazy {
        AttendanceApi(httpClientProvider = { authRepository.currentHttpClient() })
    }

    /**
     * One attendance repository per signed-in account key. Cache queries are
     * scoped to the normalized username, so accounts never see each other's data.
     */
    fun attendanceRepository(username: String): AttendanceRepository =
        AttendanceRepository(
            accountKey = username.trim().lowercase(),
            api = attendanceApi,
            cache = attendanceCache,
            renewSession = authRepository::renewSession,
            reportSessionConflict = authRepository::reportSessionConflict,
        )
}
