package dev.aums.blink.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
abstract class MarksDao {

    @Query(
        "SELECT * FROM marks_semester_options " +
            "WHERE account_key = :accountKey ORDER BY order_index ASC",
    )
    abstract suspend fun getSemesterOptions(accountKey: String): List<CachedMarksSemesterOptionEntity>

    @Query("DELETE FROM marks_semester_options WHERE account_key = :accountKey")
    abstract suspend fun deleteSemesterOptions(accountKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSemesterOptions(options: List<CachedMarksSemesterOptionEntity>)

    @Transaction
    open suspend fun replaceSemesterOptions(
        accountKey: String,
        options: List<CachedMarksSemesterOptionEntity>,
    ) {
        deleteSemesterOptions(accountKey)
        if (options.isNotEmpty()) insertSemesterOptions(options)
    }

    @Query(
        "SELECT * FROM marks_reports " +
            "WHERE account_key = :accountKey AND semester_id = :semesterId LIMIT 1",
    )
    abstract suspend fun getReport(
        accountKey: String,
        semesterId: String,
    ): CachedMarksReportEntity?

    @Query(
        "SELECT * FROM marks_courses " +
            "WHERE account_key = :accountKey AND semester_id = :semesterId " +
            "ORDER BY position ASC",
    )
    abstract suspend fun getCourses(accountKey: String, semesterId: String): List<CachedMarksCourseEntity>

    @Query(
        "SELECT * FROM marks_components " +
            "WHERE account_key = :accountKey AND semester_id = :semesterId " +
            "ORDER BY position ASC",
    )
    abstract suspend fun getComponents(
        accountKey: String,
        semesterId: String,
    ): List<CachedMarksComponentEntity>

    @Query(
        "SELECT * FROM marks_values " +
            "WHERE account_key = :accountKey AND semester_id = :semesterId",
    )
    abstract suspend fun getValues(accountKey: String, semesterId: String): List<CachedMarksValueEntity>

    @Query("DELETE FROM marks_reports WHERE account_key = :accountKey AND semester_id = :semesterId")
    abstract suspend fun deleteReport(accountKey: String, semesterId: String)

    @Query("DELETE FROM marks_courses WHERE account_key = :accountKey AND semester_id = :semesterId")
    abstract suspend fun deleteCourses(accountKey: String, semesterId: String)

    @Query("DELETE FROM marks_components WHERE account_key = :accountKey AND semester_id = :semesterId")
    abstract suspend fun deleteComponents(accountKey: String, semesterId: String)

    @Query("DELETE FROM marks_values WHERE account_key = :accountKey AND semester_id = :semesterId")
    abstract suspend fun deleteValues(accountKey: String, semesterId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertReport(report: CachedMarksReportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertCourses(courses: List<CachedMarksCourseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertComponents(components: List<CachedMarksComponentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertValues(values: List<CachedMarksValueEntity>)

    @Transaction
    open suspend fun saveReport(
        report: CachedMarksReportEntity,
        courses: List<CachedMarksCourseEntity>,
        components: List<CachedMarksComponentEntity>,
        values: List<CachedMarksValueEntity>,
    ) {
        deleteValues(report.accountKey, report.semesterId)
        deleteComponents(report.accountKey, report.semesterId)
        deleteCourses(report.accountKey, report.semesterId)
        deleteReport(report.accountKey, report.semesterId)
        insertReport(report)
        if (courses.isNotEmpty()) insertCourses(courses)
        if (components.isNotEmpty()) insertComponents(components)
        if (values.isNotEmpty()) insertValues(values)
    }

    @Query("SELECT * FROM marks_reports WHERE account_key = :accountKey")
    abstract suspend fun getReportHeaders(accountKey: String): List<CachedMarksReportEntity>

    @Query("DELETE FROM marks_semester_options")
    abstract suspend fun clearSemesterOptions()

    @Query("DELETE FROM marks_reports")
    abstract suspend fun clearReports()

    @Query("DELETE FROM marks_courses")
    abstract suspend fun clearCourses()

    @Query("DELETE FROM marks_components")
    abstract suspend fun clearComponents()

    @Query("DELETE FROM marks_values")
    abstract suspend fun clearValues()

    @Transaction
    open suspend fun clearAll() {
        clearValues()
        clearComponents()
        clearCourses()
        clearReports()
        clearSemesterOptions()
    }
}
