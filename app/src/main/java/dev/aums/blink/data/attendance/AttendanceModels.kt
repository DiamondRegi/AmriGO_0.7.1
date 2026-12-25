package dev.aums.blink.data.attendance

import dev.aums.blink.data.profile.StudentProfile

data class AttendanceSemesterOption(
    val id: String,
    val label: String,
)

data class AttendanceSemesterPage(
    val options: List<AttendanceSemesterOption>,
    val selectedId: String?,
)

data class AttendanceCourse(
    val code: String,
    val name: String,
    val type: String,
    val academicPeriod: String,
    val examType: String,
    val classesHeld: Double?,
    val classesAttended: Double?,
    val percentage: Double?,
)

data class AttendanceReport(
    val semesterId: String,
    val semesterLabel: String,
    val courses: List<AttendanceCourse>,
    val overallPercentage: Double?,
    val fetchedAt: Long,
    val studentProfile: StudentProfile? = null,
)

enum class AttendanceError {
    NETWORK,
    PORTAL_CHANGED,
    SESSION_EXPIRED,
    SESSION_CONFLICT,
    UNKNOWN,
}

data class AttendanceUiState(
    val semesters: List<AttendanceSemesterOption> = emptyList(),
    val selectedSemesterId: String? = null,
    val report: AttendanceReport? = null,
    val isSyncing: Boolean = true,
    /** True only for user-initiated refreshes; silent startup sync stays false. */
    val isRefreshing: Boolean = false,
    val error: AttendanceError? = null,
)

/**
 * Weighted overall attendance: total attended / total held across every
 * course+type row. Returns null when the portal supplied no held counts.
 */
fun weightedOverallPercentage(courses: List<AttendanceCourse>): Double? {
    val held = courses.sumOf { it.classesHeld ?: 0.0 }
    val attended = courses.sumOf { it.classesAttended ?: 0.0 }
    if (held <= 0.0) return null
    return (attended / held) * 100.0
}
