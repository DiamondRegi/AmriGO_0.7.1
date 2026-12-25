package dev.aums.blink.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class AttendanceDao {

    @Query(
        "SELECT * FROM attendance_semester_options " +
            "WHERE account_key = :accountKey ORDER BY order_index ASC",
    )
    abstract suspend fun getSemesterOptions(accountKey: String): List<CachedSemesterOptionEntity>

    @Query("DELETE FROM attendance_semester_options WHERE account_key = :accountKey")
    abstract suspend fun deleteSemesterOptions(accountKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSemesterOptions(options: List<CachedSemesterOptionEntity>)

    @Transaction
    open suspend fun replaceSemesterOptions(
        accountKey: String,
        options: List<CachedSemesterOptionEntity>,
    ) {
        deleteSemesterOptions(accountKey)
        if (options.isNotEmpty()) insertSemesterOptions(options)
    }

    @Query(
        "SELECT * FROM attendance_reports " +
            "WHERE account_key = :accountKey AND semester_id = :semesterId LIMIT 1",
    )
    abstract suspend fun getReport(
        accountKey: String,
        semesterId: String,
    ): CachedAttendanceReportEntity?

    @Query(
        "SELECT * FROM attendance_courses " +
            "WHERE account_key = :accountKey AND semester_id = :semesterId " +
            "ORDER BY position ASC",
    )
    abstract suspend fun getCourses(
        accountKey: String,
        semesterId: String,
    ): List<CachedAttendanceCourseEntity>

    @Query("DELETE FROM attendance_reports WHERE account_key = :accountKey AND semester_id = :semesterId")
    abstract suspend fun deleteReport(accountKey: String, semesterId: String)

    @Query("DELETE FROM attendance_courses WHERE account_key = :accountKey AND semester_id = :semesterId")
    abstract suspend fun deleteCourses(accountKey: String, semesterId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertReport(report: CachedAttendanceReportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertCourses(courses: List<CachedAttendanceCourseEntity>)

    @Transaction
    open suspend fun saveReport(
        report: CachedAttendanceReportEntity,
        courses: List<CachedAttendanceCourseEntity>,
    ) {
        deleteCourses(report.accountKey, report.semesterId)
        deleteReport(report.accountKey, report.semesterId)
        insertReport(report)
        if (courses.isNotEmpty()) insertCourses(courses)
    }

    @Query("SELECT * FROM attendance_reports WHERE account_key = :accountKey")
    abstract suspend fun getReportHeaders(accountKey: String): List<CachedAttendanceReportEntity>

    @Query(
        "SELECT * FROM student_profiles " +
            "WHERE account_key = :accountKey LIMIT 1",
    )
    abstract suspend fun getStudentProfile(accountKey: String): CachedStudentProfileEntity?

    @Query(
        "SELECT * FROM student_profiles " +
            "WHERE account_key = :accountKey LIMIT 1",
    )
    abstract fun observeStudentProfile(accountKey: String): Flow<CachedStudentProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertStudentProfile(profile: CachedStudentProfileEntity)

    @Query("DELETE FROM student_profiles")
    abstract suspend fun clearStudentProfiles()

    @Query(
        "SELECT photo FROM student_photos " +
            "WHERE account_key = :accountKey LIMIT 1",
    )
    abstract suspend fun getStudentPhoto(accountKey: String): ByteArray?

    @Query(
        "SELECT person_id FROM student_photos " +
            "WHERE account_key = :accountKey LIMIT 1",
    )
    abstract suspend fun getStudentPhotoPersonId(accountKey: String): String?

    @Query(
        "SELECT photo FROM student_photos " +
            "WHERE account_key = :accountKey LIMIT 1",
    )
    abstract fun observeStudentPhoto(accountKey: String): Flow<ByteArray?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertStudentPhoto(photo: CachedStudentPhotoEntity)

    @Query("DELETE FROM student_photos WHERE account_key = :accountKey")
    abstract suspend fun deleteStudentPhoto(accountKey: String)

    @Query("DELETE FROM student_photos")
    abstract suspend fun clearStudentPhotos()

    @Query("DELETE FROM attendance_semester_options")
    abstract suspend fun clearSemesterOptions()

    @Query("DELETE FROM attendance_reports")
    abstract suspend fun clearReports()

    @Query("DELETE FROM attendance_courses")
    abstract suspend fun clearCourses()

    @Transaction
    open suspend fun clearAll() {
        clearCourses()
        clearReports()
        clearSemesterOptions()
        clearStudentProfiles()
        clearStudentPhotos()
    }
}
