package dev.aums.blink.data.grades

data class GradeEntry(
    val semester: String,
    val courseCode: String,
    val courseName: String,
    val academicTermPeriod: String,
    val type: String,
    val grade: String,
)

/**
 * One semester's View Grades report. [status] is the portal's hidden state
 * text (for example "Result Not Published."); [entries] are the published rows.
 */
data class GradesReport(
    val semesterId: String,
    val semesterLabel: String,
    val status: String,
    val entries: List<GradeEntry>,
    val fetchedAt: Long,
)

enum class GradesError {
    NETWORK,
    PORTAL_CHANGED,
    SESSION_EXPIRED,
    SESSION_CONFLICT,
    UNKNOWN,
}

data class GradesUiState(
    val semesterId: String? = null,
    val report: GradesReport? = null,
    val isLoading: Boolean = false,
    val error: GradesError? = null,
)
