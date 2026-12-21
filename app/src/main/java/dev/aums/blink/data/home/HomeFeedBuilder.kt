package dev.aums.blink.data.home

import dev.aums.blink.data.attendance.AttendanceCourse
import dev.aums.blink.data.attendance.AttendanceReport
import dev.aums.blink.data.attendance.weightedOverallPercentage
import dev.aums.blink.data.grades.GradeCalculator
import dev.aums.blink.data.grades.GradesReport
import dev.aums.blink.data.marks.MarkCellStatus
import dev.aums.blink.data.marks.MarksReport
import dev.aums.blink.ui.components.RelativeTime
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
    private const val MAX_UPCOMING = 4
    private const val MAX_RELEASED = 3
    private const val MAX_GRADES = 4
    private const val MAX_MARKS = 4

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
        val held = report.courses.sumOf { it.classesHeld ?: 0.0 }
        val attended = report.courses.sumOf { it.classesAttended ?: 0.0 }
        val hasTotals = held > 0.0
        return HomeAttendanceSummary(
            overallPercentage = overall,
            severity = severity,
            lowCourses = low,
            closeCourses = close,
            semesterLabel = report.semesterLabel,
            fetchedAt = report.fetchedAt,
            attendedClasses = if (hasTotals) attended else null,
            heldClasses = if (hasTotals) held else null,
            absentClasses = if (hasTotals) (held - attended).coerceAtLeast(0.0) else null,
            classesCanMiss = scored.mapNotNull { classesCanMiss(it) }.minOrNull(),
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
        val assignmentFeed = assignmentItems(now, assignments, seenKeys)
        items += assignmentFeed.due
        items += assignmentFeed.released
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

        val summary = attendanceSummary(attendance)
        return HomeFeed(
            attendance = summary,
            today = today,
            upcoming = assignmentFeed.upcoming.sortedBy { it.eventAt }.take(MAX_UPCOMING),
            earlier = earlier,
            lastSyncedAt = synced,
            overview = overview(
                now = now,
                attendance = attendance,
                summary = summary,
                grades = grades,
                assignments = assignments,
            ),
        )
    }

    private fun overview(
        now: Long,
        attendance: AttendanceReport?,
        summary: HomeAttendanceSummary?,
        grades: GradesReport?,
        assignments: List<HomeAssignment>,
    ): HomeOverview? {
        if (attendance == null && grades == null && assignments.isEmpty()) return null
        val courses = attendance?.courses.orEmpty()
        val pending = assignments.count { home ->
            val assignment = home.assignment
            if (assignment.isSubmitted) return@count false
            val dueAt = parsePortalDate(assignment.dueDate)
            dueAt != null && dueAt >= now
        }
        return HomeOverview(
            courseCount = courses.size,
            atRiskCount = summary?.let { it.lowCourses.size + it.closeCourses.size } ?: 0,
            expectedSgpa = GradeCalculator.expectedSgpa(grades?.entries.orEmpty()),
            pendingAssignments = pending,
        )
    }

    private data class AssignmentFeed(
        val due: List<HomeFeedItem.AssignmentDue>,
        val upcoming: List<HomeFeedItem.AssignmentDue>,
        val released: List<HomeFeedItem.AssignmentReleased>,
    )

    private fun assignmentItems(
        now: Long,
        assignments: List<HomeAssignment>,
        seenKeys: Set<String>,
    ): AssignmentFeed {
        val dueItems = mutableListOf<HomeFeedItem.AssignmentDue>()
        val upcomingItems = mutableListOf<HomeFeedItem.AssignmentDue>()
        val releasedItems = mutableListOf<HomeFeedItem.AssignmentReleased>()

        for (home in assignments) {
            val assignment = home.assignment
            if (assignment.isSubmitted) continue
            val dueAt = parsePortalDate(assignment.dueDate)
            val openAt = parsePortalDate(assignment.openDate)
            val releasedAt = openAt?.takeIf { openTime ->
                openTime <= now && now - openTime <= RELEASE_WINDOW_MS
            }

            when {
                dueAt != null && dueAt >= now && dueAt - now <= DUE_WINDOW_MS -> {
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
                }

                releasedAt != null -> {
                    val key = "release:${assignment.detailUrl}"
                    releasedItems += HomeFeedItem.AssignmentReleased(
                        key = key,
                        eventAt = releasedAt,
                        isNew = key !in seenKeys,
                        title = assignment.title,
                        courseCode = home.courseCode,
                        detailUrl = assignment.detailUrl,
                    )
                }

                dueAt != null && dueAt > now + DUE_WINDOW_MS -> {
                    val key = "due:${assignment.detailUrl}"
                    upcomingItems += HomeFeedItem.AssignmentDue(
                        key = key,
                        eventAt = dueAt,
                        isNew = key !in seenKeys,
                        title = assignment.title,
                        courseCode = home.courseCode,
                        dueLabel = dueLabel(now, dueAt),
                        detailUrl = assignment.detailUrl,
                    )
                }
            }
        }

        return AssignmentFeed(
            due = dueItems.sortedBy { it.eventAt }.take(MAX_DUE),
            upcoming = upcomingItems.sortedBy { it.eventAt },
            released = releasedItems.sortedByDescending { it.eventAt }.take(MAX_RELEASED),
        )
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
                semesterLabel = report.semesterLabel,
            )
        }
    }

    private fun marksItems(
        marks: MarksReport?,
        seenKeys: Set<String>,
        courseNames: Map<String, String>,
    ): List<HomeFeedItem> {
        val report = marks ?: return emptyList()
        val newestFirst = report.components.asReversed()
        val items = mutableListOf<HomeFeedItem.MarksPublished>()

        report.courses.forEachIndexed { index, course ->
            val component = newestFirst.firstOrNull { candidate ->
                val cell = candidate.cells.getOrNull(index)
                cell != null && cell.status == MarkCellStatus.SCORE && cell.value != null
            } ?: return@forEachIndexed
            val cell = component.cells.getOrNull(index) ?: return@forEachIndexed
            val componentLabel = component.examName.ifBlank { component.examType }
                .ifBlank { "Marks" }
            val key = "marks:${report.semesterId}:$componentLabel:" +
                "${component.academicPeriod}:${course.code}:${cell.display}"
            items += HomeFeedItem.MarksPublished(
                key = key,
                eventAt = report.fetchedAt,
                isNew = key !in seenKeys,
                courseCode = course.code,
                courseName = courseNames[course.code],
                componentLabel = componentLabel,
                semesterLabel = report.semesterLabel,
            )
        }
        return items.take(MAX_MARKS)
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
        return RelativeTime.updatedLabel(now, lastSyncedAt)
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
