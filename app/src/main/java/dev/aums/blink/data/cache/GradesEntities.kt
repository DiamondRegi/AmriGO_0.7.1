package dev.aums.blink.data.cache

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(
    tableName = "grades_reports",
    primaryKeys = ["account_key", "semester_id"],
)
data class CachedGradesReportEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "semester_id") val semesterId: String,
    @ColumnInfo(name = "semester_label") val semesterLabel: String,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "entry_count") val entryCount: Int,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
    @ColumnInfo(name = "official_cgpa") val officialCgpa: Double? = null,
    @ColumnInfo(name = "official_sgpa") val officialSgpa: Double? = null,
)

@Entity(
    tableName = "grades_entries",
    primaryKeys = ["account_key", "semester_id", "position"],
)
data class CachedGradeEntryEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "semester_id") val semesterId: String,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "row_semester") val rowSemester: String,
    @ColumnInfo(name = "course_code") val courseCode: String,
    @ColumnInfo(name = "course_name") val courseName: String,
    @ColumnInfo(name = "academic_term_period") val academicTermPeriod: String,
    @ColumnInfo(name = "course_type") val courseType: String,
    @ColumnInfo(name = "grade") val grade: String,
)
