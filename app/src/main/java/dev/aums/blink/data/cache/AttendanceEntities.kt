package dev.aums.blink.data.cache

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(
    tableName = "attendance_semester_options",
    primaryKeys = ["account_key", "semester_id"],
)
data class CachedSemesterOptionEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "semester_id") val semesterId: String,
    @ColumnInfo(name = "label") val label: String,
    @ColumnInfo(name = "order_index") val orderIndex: Int,
)

@Entity(
    tableName = "attendance_reports",
    primaryKeys = ["account_key", "semester_id"],
)
data class CachedAttendanceReportEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "semester_id") val semesterId: String,
    @ColumnInfo(name = "semester_label") val semesterLabel: String,
    @ColumnInfo(name = "overall_percentage") val overallPercentage: Double?,
    @ColumnInfo(name = "course_count") val courseCount: Int,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
)

@Entity(
    tableName = "attendance_courses",
    primaryKeys = ["account_key", "semester_id", "position"],
)
data class CachedAttendanceCourseEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "semester_id") val semesterId: String,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "code") val code: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "type") val type: String,
    @ColumnInfo(name = "academic_period") val academicPeriod: String,
    @ColumnInfo(name = "exam_type") val examType: String,
    @ColumnInfo(name = "classes_held") val classesHeld: Double?,
    @ColumnInfo(name = "classes_attended") val classesAttended: Double?,
    @ColumnInfo(name = "percentage") val percentage: Double?,
)

@Entity(
    tableName = "student_profiles",
    primaryKeys = ["account_key"],
)
data class CachedStudentProfileEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "roll_number") val rollNumber: String,
    @ColumnInfo(name = "program_branch") val programBranch: String,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
)

@Entity(
    tableName = "student_photos",
    primaryKeys = ["account_key"],
)
data class CachedStudentPhotoEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "photo") val photo: ByteArray,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
    /** Per-person token scraped from the portal home page; null until first fetch. */
    @ColumnInfo(name = "person_id") val personId: String? = null,
)
