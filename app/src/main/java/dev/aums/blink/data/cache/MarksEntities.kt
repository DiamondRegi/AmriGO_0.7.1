package dev.aums.blink.data.cache

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(
    tableName = "marks_semester_options",
    primaryKeys = ["account_key", "semester_id"],
)
data class CachedMarksSemesterOptionEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "semester_id") val semesterId: String,
    @ColumnInfo(name = "label") val label: String,
    @ColumnInfo(name = "order_index") val orderIndex: Int,
)

@Entity(
    tableName = "marks_reports",
    primaryKeys = ["account_key", "semester_id"],
)
data class CachedMarksReportEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "semester_id") val semesterId: String,
    @ColumnInfo(name = "semester_label") val semesterLabel: String,
    @ColumnInfo(name = "course_count") val courseCount: Int,
    @ColumnInfo(name = "component_count") val componentCount: Int,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
)

@Entity(
    tableName = "marks_courses",
    primaryKeys = ["account_key", "semester_id", "position"],
)
data class CachedMarksCourseEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "semester_id") val semesterId: String,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "code") val code: String,
)

@Entity(
    tableName = "marks_components",
    primaryKeys = ["account_key", "semester_id", "position"],
)
data class CachedMarksComponentEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "semester_id") val semesterId: String,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "exam_name") val examName: String,
    @ColumnInfo(name = "academic_period") val academicPeriod: String,
    @ColumnInfo(name = "exam_type") val examType: String,
)

@Entity(
    tableName = "marks_values",
    primaryKeys = ["account_key", "semester_id", "component_position", "course_position"],
)
data class CachedMarksValueEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "semester_id") val semesterId: String,
    @ColumnInfo(name = "component_position") val componentPosition: Int,
    @ColumnInfo(name = "course_position") val coursePosition: Int,
    @ColumnInfo(name = "display") val display: String,
    @ColumnInfo(name = "numeric_value") val numericValue: Double?,
    @ColumnInfo(name = "status") val status: String,
)
