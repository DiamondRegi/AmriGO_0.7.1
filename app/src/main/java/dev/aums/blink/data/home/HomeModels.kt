package dev.aums.blink.data.home

import dev.aums.blink.data.attendance.AttendanceCourse
import dev.aums.blink.data.grades.ExpectedSgpa
import dev.aums.blink.data.profile.StudentProfile
import dev.aums.blink.data.sites.AssignmentSummary

enum class AttendanceSeverity {
    SAFE,
    CAREFUL,
    DANGER,
}

/**
 * Attendance card data for Home. [lowCourses] are below 75% (danger state);
 * [closeCourses] are at or above 75% but one miss away from dropping below
 * (careful state). Empty both means safe.
 */
data class HomeAttendanceSummary(
    val overallPercentage: Double?,
    val severity: AttendanceSeverity,
    val lowCourses: List<AttendanceCourse>,
    val closeCourses: List<AttendanceCourse>,
    val semesterLabel: String,
    val fetchedAt: Long,
    val attendedClasses: Double? = null,
    val heldClasses: Double? = null,
    val absentClasses: Double? = null,
    val classesCanMiss: Int? = null,
)

/** At-a-glance semester counters shown as compact tiles on Home. */
data class HomeOverview(
    val courseCount: Int,
    val atRiskCount: Int,
    val expectedSgpa: ExpectedSgpa?,
    val pendingAssignments: Int,
)

/** One assignment from the current term's course sites, with its site context. */
data class HomeAssignment(
    val siteId: String,
    val courseCode: String,
    val assignment: AssignmentSummary,
)

sealed interface HomeFeedItem {
    val key: String
    val eventAt: Long
    val isNew: Boolean

    data class AssignmentDue(
        override val key: String,
        override val eventAt: Long,
        override val isNew: Boolean,
        val title: String,
        val courseCode: String,
        val dueLabel: String,
        val detailUrl: String,
    ) : HomeFeedItem

    data class AssignmentReleased(
        override val key: String,
        override val eventAt: Long,
        override val isNew: Boolean,
        val title: String,
        val courseCode: String,
        val detailUrl: String,
    ) : HomeFeedItem

    data class GradePublished(
        override val key: String,
        override val eventAt: Long,
        override val isNew: Boolean,
        val courseCode: String,
        val courseName: String,
        val grade: String,
        val semesterLabel: String,
    ) : HomeFeedItem

    data class MarksPublished(
        override val key: String,
        override val eventAt: Long,
        override val isNew: Boolean,
        val courseCode: String,
        val courseName: String?,
        val componentLabel: String,
        val semesterLabel: String,
    ) : HomeFeedItem
}

data class HomeFeed(
    val attendance: HomeAttendanceSummary?,
    val today: List<HomeFeedItem>,
    val earlier: List<HomeFeedItem>,
    val lastSyncedAt: Long?,
    val upcoming: List<HomeFeedItem.AssignmentDue> = emptyList(),
    val overview: HomeOverview? = null,
)

data class HomeUiState(
    val profile: StudentProfile? = null,
    val photo: ByteArray? = null,
    val greeting: String = "Good morning",
    val attendance: HomeAttendanceSummary? = null,
    val overview: HomeOverview? = null,
    val today: List<HomeFeedItem> = emptyList(),
    val upcoming: List<HomeFeedItem.AssignmentDue> = emptyList(),
    val earlier: List<HomeFeedItem> = emptyList(),
    val lastSyncedAt: Long? = null,
    val isSyncing: Boolean = true,
    val isInitialLoading: Boolean = true,
)
