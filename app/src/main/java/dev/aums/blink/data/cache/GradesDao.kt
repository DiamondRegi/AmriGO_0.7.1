package dev.aums.blink.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
abstract class GradesDao {

    @Query(
        "SELECT * FROM grades_reports " +
            "WHERE account_key = :accountKey AND semester_id = :semesterId LIMIT 1",
    )
    abstract suspend fun getReport(
        accountKey: String,
        semesterId: String,
    ): CachedGradesReportEntity?

    @Query(
        "SELECT * FROM grades_entries " +
            "WHERE account_key = :accountKey AND semester_id = :semesterId " +
            "ORDER BY position ASC",
    )
    abstract suspend fun getEntries(
        accountKey: String,
        semesterId: String,
    ): List<CachedGradeEntryEntity>

    @Query("DELETE FROM grades_reports WHERE account_key = :accountKey AND semester_id = :semesterId")
    abstract suspend fun deleteReport(accountKey: String, semesterId: String)

    @Query("DELETE FROM grades_entries WHERE account_key = :accountKey AND semester_id = :semesterId")
    abstract suspend fun deleteEntries(accountKey: String, semesterId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertReport(report: CachedGradesReportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertEntries(entries: List<CachedGradeEntryEntity>)

    @Transaction
    open suspend fun saveReport(
        report: CachedGradesReportEntity,
        entries: List<CachedGradeEntryEntity>,
    ) {
        deleteEntries(report.accountKey, report.semesterId)
        deleteReport(report.accountKey, report.semesterId)
        insertReport(report)
        if (entries.isNotEmpty()) insertEntries(entries)
    }

    @Query("DELETE FROM grades_reports")
    abstract suspend fun clearReports()

    @Query("DELETE FROM grades_entries")
    abstract suspend fun clearEntries()

    @Transaction
    open suspend fun clearAll() {
        clearEntries()
        clearReports()
    }
}
