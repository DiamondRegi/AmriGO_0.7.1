package dev.aums.blink.data.marks

import dev.aums.blink.data.grades.GradesUiState

data class MarksSemesterOption(
    val id: String,
    val label: String,
)

enum class MarksSection {
    MARKS,
    GRADES,
}

data class MarksSemesterPage(
    val options: List<MarksSemesterOption>,
    val selectedId: String?,
)

enum class MarkCellStatus {
    SCORE,
    NOT_PUBLISHED,
    EMPTY,
    OTHER,
}

/**
 * One course value in the marks matrix. [display] keeps the portal's exact
 * text (for example `10.0` or `NP`), while [value] is set only for scores.
 */
data class MarkCell(
    val display: String,
    val value: Double?,
    val status: MarkCellStatus,
)

data class MarksCourse(
    val code: String,
)

data class MarksComponent(
    val examName: String,
    val academicPeriod: String,
    val examType: String,
    val cells: List<MarkCell>,
)

data class MarksReport(
    val semesterId: String,
    val semesterLabel: String,
    val courses: List<MarksCourse>,
    val components: List<MarksComponent>,
    val fetchedAt: Long,
)

enum class MarksError {
    NETWORK,
    PORTAL_CHANGED,
    SESSION_EXPIRED,
    SESSION_CONFLICT,
    UNKNOWN,
}

data class MarksUiState(
    val semesters: List<MarksSemesterOption> = emptyList(),
    val selectedSemesterId: String? = null,
    val report: MarksReport? = null,
    val isSyncing: Boolean = true,
    /** True only for user-initiated refreshes; silent startup sync stays false. */
    val isRefreshing: Boolean = false,
    val error: MarksError? = null,
    val section: MarksSection = MarksSection.MARKS,
    val grades: GradesUiState = GradesUiState(),
)
