package dev.aums.blink.data.home

import dev.aums.blink.data.attendance.AttendanceCourse
import dev.aums.blink.data.attendance.AttendanceReport
import dev.aums.blink.data.attendance.weightedOverallPercentage
import dev.aums.blink.data.grades.GradesReport
import dev.aums.blink.data.marks.MarkCellStatus
import dev.aums.blink.data.marks.MarksReport
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.floor

/**
 * Pure feed assembly for the Home screen: attendance severity, assignment
 * deadlines, newly released assignments, published grades and marks, plus the
 * snapshot-diff NEW flags. Kept free of Android/Room dependencies so every
 * label, ordering, and severity rule is unit tested.
 */
object HomeFeedBuilder {

    private const val PATTERN_PORTAL_DATE = "d MMM yyyy h:mm a"
    private const val PATTERN_TIME = "h:mm a"
    private const val PATTERN_DAY = "d MMM"

    private const val DUE_WINDOW_MS = 7L * 24 * 60 * 60 * 1000
    private const val RELEASE_WINDOW_MS = 7L * 24 * 60 * 60 * 1000
    private const val MAX_DUE = 4
    private const val MAX_RELEASED = 3
    private const val MAX_GRADES = 4
    private const val MAX_MARKS = 3

    fun parsePortalDate(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            SimpleDateFormat(PATTERN_PORTAL_DATE, Locale.US).apply {
                isLenient = false
            }.parse(trimmed)?.time
        }.getOrNull()
    }

    fun greetingFor(hourOfDay: Int): String = when (hourOfDay) {
        in 0..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

    /**
     * How many classes a course can still miss while staying at or above 75%.
     * Uses the same rule as the portal: `maxHeld = floor(attended / 0.75)`.
     */
    fun classesCanMiss(course: AttendanceCourse): Int? {
        val held = course.classesHeld ?: return null
        val attended = course.classesAttended ?: return null
        if (held <= 0.0) return null
        val maxHeld = floor(attended * 4.0 / 3.0)
        return (maxHeld - held).toInt().coerceAtLeast(0)
    }

    fun attendanceSummary(report: AttendanceReport?): HomeAttendanceSummary? {
        if (report == null) return null
        val scored = report.courses.filter { it.percentage != null }
        if (scored.isEmpty() && report.overallPercentage == null) return null

        val low = scored.filter { (it.percentage ?: 0.0) < 75.0 }
        val close = scored.filter { course ->
            val pct = course.percentage ?: 0.0
            pct >= 75.0 && (classesCanMiss(course) ?: Int.MAX_VALUE) <= 1
        }
        val severity = when {
            low.isNotEmpty() -> AttendanceSeverity.DANGER
            close.isNotEmpty() -> AttendanceSeverity.CAREFUL
            else -> AttendanceSeverity.SAFE
        }
        val overall = report.overallPercentage
            ?: weightedOverallPercentage(report.courses)
            ?: scored.mapNotNull { it.percentage }.average()
        return HomeAttendanceSummary(
            overallPercentage = overall,
            severity = severity,
            lowCourses = low,
            closeCourses = close,
            semesterLabel = report.semesterLabel,
            fetchedAt = report.fetchedAt,
        )
    }

    fun build(
        now: Long,
        attendance: AttendanceReport?,
        marks: MarksReport?,
        grades: GradesReport?,
        assignments: List<HomeAssignment>,
        seenKeys: Set<String>,
        courseNames: Map<String, String> = emptyMap(),
    ): HomeFeed {
        val items = mutableListOf<HomeFeedItem>()
        items += assignmentItems(now, assignments, seenKeys)
        items += gradeItems(grades, seenKeys)
        items += marksItems(marks, seenKeys, courseNames)

        val todayStart = startOfDay(now)
        val today = items
            .filter { it.eventAt >= todayStart }
            .sortedWith(compareBy<HomeFeedItem> { priority(it) }.thenByDescending { it.eventAt })
        val earlier = items
            .filter { it.eventAt < todayStart }
            .sortedByDescending { it.eventAt }

        val synced = listOfNotNull(
            attendance?.fetchedAt,
            marks?.fetchedAt,
            grades?.fetchedAt,
        ).maxOrNull()

        return HomeFeed(
            attendance = attendanceSummary(attendance),
            today = today,
            earlier = earlier,
            lastSyncedAt = synced,
        )
    }

    private fun assignmentItems(
        now: Long,
        assignments: List<HomeAssignment>,
        seenKeys: Set<String>,
    ): List<HomeFeedItem> {
        val dueItems = mutableListOf<HomeFeedItem.AssignmentDue>()
        val releasedItems = mutableListOf<HomeFeedItem.AssignmentReleased>()

        for (home in assignments) {
            val assignment = home.assignment
            if (assignment.isSubmitted) continue
            val dueAt = parsePortalDate(assignment.dueDate)
            val openAt = parsePortalDate(assignment.openDate)

            if (dueAt != null && dueAt >= now && dueAt - now <= DUE_WINDOW_MS) {
                val key = "due:${assignment.detailUrl}"
                dueItems += HomeFeedItem.AssignmentDue(
                    key = key,
                    eventAt = dueAt,
                    isNew = key !in seenKeys,
                    title = assignment.title,
                    courseCode = home.courseCode,
                    dueLabel = dueLabel(now, dueAt),
                    detailUrl = assignment.detailUrl,
                )
            } else if (openAt != null && openAt <= now && now - openAt <= RELEASE_WINDOW_MS) {
                val key = "release:${assignment.detailUrl}"
                releasedItems += HomeFeedItem.AssignmentReleased(
                    key = key,
                    eventAt = openAt,
                    isNew = key !in seenKeys,
                    title = assignment.title,
                    courseCode = home.courseCode,
                    detailUrl = assignment.detailUrl,
                )
            }
        }

        return dueItems.sortedBy { it.eventAt }.take(MAX_DUE) +
            releasedItems.sortedByDescending { it.eventAt }.take(MAX_RELEASED)
    }

    private fun gradeItems(
        grades: GradesReport?,
        seenKeys: Set<String>,
    ): List<HomeFeedItem> {
        val report = grades ?: return emptyList()
        return report.entries.take(MAX_GRADES).map { entry ->
            val key = "grade:${report.semesterId}:${entry.courseCode}:${entry.grade}"
            HomeFeedItem.GradePublished(
                key = key,
                eventAt = report.fetchedAt,
                isNew = key !in seenKeys,
                courseCode = entry.courseCode,
                courseName = entry.courseName,
                grade = entry.grade,
            )
        }
    }

    private fun marksItems(
        marks: MarksReport?,
        seenKeys: Set<String>,
        courseNames: Map<String, String>,
    ): List<HomeFeedItem> {
        val report = marks ?: return emptyList()
        val component = report.components.lastOrNull { row ->
            row.cells.any { it.status == MarkCellStatus.SCORE && it.value != null }
        } ?: return emptyList()
        val componentLabel = component.examName.ifBlank { component.examType }
            .ifBlank { "Marks" }

        return report.courses.mapIndexedNotNull { index, course ->
            val cell = component.cells.getOrNull(index) ?: return@mapIndexedNotNull null
            if (cell.status != MarkCellStatus.SCORE || cell.value == null) return@mapIndexedNotNull null
            val key = "marks:${report.semesterId}:${componentLabel}:" +
                "${component.academicPeriod}:${course.code}:${cell.display}"
            HomeFeedItem.MarksPublished(
                key = key,
                eventAt = report.fetchedAt,
                isNew = key !in seenKeys,
                courseCode = course.code,
                courseName = courseNames[course.code],
                componentLabel = componentLabel,
                score = cell.display,
            )
        }.take(MAX_MARKS)
    }

    fun dueLabel(now: Long, dueAt: Long): String {
        val time = SimpleDateFormat(PATTERN_TIME, Locale.US).format(dueAt)
        val dueDay = startOfDay(dueAt)
        val today = startOfDay(now)
        val days = Calendar.getInstance().apply {
            timeInMillis = today
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        return when (dueDay) {
            today -> "Due today · $time"
            days -> "Due tomorrow · $time"
            else -> "Due ${SimpleDateFormat(PATTERN_DAY, Locale.US).format(dueAt)} · $time"
        }
    }

    fun updatedLabel(now: Long, lastSyncedAt: Long?): String {
        if (lastSyncedAt == null) return "Not synced yet"
        val diff = (now - lastSyncedAt).coerceAtLeast(0)
        val minutes = diff / 60_000
        return when {
            minutes < 1 -> "Updated just now"
            minutes < 60 -> "Updated $minutes min ago"
            minutes < 24 * 60 -> {
                val hours = minutes / 60
                "Updated $hours ${if (hours == 1L) "hr" else "hrs"} ago"
            }
            else -> "Updated ${SimpleDateFormat(PATTERN_DAY, Locale.US).format(lastSyncedAt)}"
        }
    }

    private fun priority(item: HomeFeedItem): Int = when (item) {
        is HomeFeedItem.AssignmentDue -> 0
        is HomeFeedItem.AssignmentReleased -> 1
        is HomeFeedItem.GradePublished -> 2
        is HomeFeedItem.MarksPublished -> 3
    }

    private fun startOfDay(time: Long): Long =
        Calendar.getInstance().apply {
            timeInMillis = time
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
