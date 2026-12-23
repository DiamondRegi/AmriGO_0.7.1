package dev.aums.blink.data.home

import dev.aums.blink.data.attendance.AttendanceCourse
import dev.aums.blink.data.attendance.AttendanceReport
import dev.aums.blink.data.grades.GradeEntry
import dev.aums.blink.data.grades.GradesReport
import dev.aums.blink.data.marks.MarkCell
import dev.aums.blink.data.marks.MarkCellStatus
import dev.aums.blink.data.marks.MarksComponent
import dev.aums.blink.data.marks.MarksCourse
import dev.aums.blink.data.marks.MarksReport
import dev.aums.blink.data.sites.AssignmentSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class HomeFeedBuilderTest {

    private fun date(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): Long = Calendar.getInstance().apply {
        set(year, month, day, hour, minute, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun course(
        code: String,
        held: Double,
        attended: Double,
    ): AttendanceCourse = AttendanceCourse(
        code = code,
        name = "Course $code",
        type = "Theory",
        academicPeriod = "2026-2027",
        examType = "Regular",
        classesHeld = held,
        classesAttended = attended,
        percentage = if (held > 0) attended / held * 100.0 else null,
    )

    private fun attendanceReport(courses: List<AttendanceCourse>): AttendanceReport =
        AttendanceReport(
            semesterId = "590",
            semesterLabel = "Semester 5",
            courses = courses,
            overallPercentage = null,
            fetchedAt = 1_700_000_000_000L,
        )

    private fun assignment(
        title: String,
        due: String,
        open: String = "1 Dec 2026 10:00 AM",
        status: String = "Not Submitted",
        url: String = "https://aums/$title",
    ): AssignmentSummary = AssignmentSummary(
        title = title,
        status = status,
        openDate = open,
        dueDate = due,
        detailUrl = url,
    )

    private fun home(
        courseCode: String,
        assignment: AssignmentSummary,
        submittedAt: Long? = null,
    ): HomeAssignment = HomeAssignment(
        siteId = "s-$courseCode",
        courseCode = courseCode,
        assignment = assignment,
        submittedAt = submittedAt,
    )

    @Test
    fun parsePortalDate_parsesPortalTimestamp() {
        val parsed = HomeFeedBuilder.parsePortalDate("21 Dec 2026 10:50 PM")
        assertNotNull(parsed)
        val cal = Calendar.getInstance().apply { timeInMillis = parsed!! }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(21, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(22, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(50, cal.get(Calendar.MINUTE))
    }

    @Test
    fun parsePortalDate_parsesCommaSeparatedPortalTimestamp() {
        val parsed = HomeFeedBuilder.parsePortalDate("4 Jan, 2027 10:10 AM")
        assertNotNull(parsed)
        val cal = Calendar.getInstance().apply { timeInMillis = parsed!! }
        assertEquals(2027, cal.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, cal.get(Calendar.MONTH))
        assertEquals(4, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(10, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(10, cal.get(Calendar.MINUTE))
    }

    @Test
    fun parsePortalDate_rejectsGarbage() {
        assertNull(HomeFeedBuilder.parsePortalDate(""))
        assertNull(HomeFeedBuilder.parsePortalDate("not a date"))
    }

    @Test
    fun attendanceSummary_flagsDangerWhenAnyCourseBelow75() {
        val summary = HomeFeedBuilder.attendanceSummary(
            attendanceReport(
                listOf(
                    course("26AIE111", held = 40.0, attended = 28.0), // 70%
                    course("26MAT201", held = 40.0, attended = 38.0), // 95%
                ),
            ),
        )!!
        assertEquals(AttendanceSeverity.DANGER, summary.severity)
        assertEquals(listOf("26AIE111"), summary.lowCourses.map { it.code })
        assertTrue(summary.closeCourses.isEmpty())
        assertEquals(82.5, summary.overallPercentage!!, 0.01)
    }

    @Test
    fun attendanceSummary_flagsCarefulWhenCourseCanMissAtMostOne() {
        val summary = HomeFeedBuilder.attendanceSummary(
            attendanceReport(
                listOf(
                    course("26AIE111", held = 100.0, attended = 76.0), // maxHeld 101 -> can miss 1
                    course("26MAT201", held = 40.0, attended = 38.0),
                ),
            ),
        )!!
        assertEquals(AttendanceSeverity.CAREFUL, summary.severity)
        assertTrue(summary.lowCourses.isEmpty())
        assertEquals(listOf("26AIE111"), summary.closeCourses.map { it.code })
    }

    @Test
    fun attendanceSummary_safeWhenAllCoursesComfortable() {
        val summary = HomeFeedBuilder.attendanceSummary(
            attendanceReport(listOf(course("26AIE111", held = 40.0, attended = 38.0))),
        )!!
        assertEquals(AttendanceSeverity.SAFE, summary.severity)
        assertTrue(summary.lowCourses.isEmpty())
        assertTrue(summary.closeCourses.isEmpty())
    }

    @Test
    fun attendanceSummary_nullForMissingReport() {
        assertNull(HomeFeedBuilder.attendanceSummary(null))
    }

    @Test
    fun classesCanMiss_matches75PercentRule() {
        assertEquals(22, HomeFeedBuilder.classesCanMiss(course("A", held = 100.0, attended = 92.0)))
        assertEquals(0, HomeFeedBuilder.classesCanMiss(course("B", held = 100.0, attended = 75.0)))
        assertEquals(1, HomeFeedBuilder.classesCanMiss(course("C", held = 100.0, attended = 76.0)))
    }

    @Test
    fun dueLabel_formatsTodayTomorrowAndLater() {
        val now = date(2026, Calendar.DECEMBER, 21, 12, 0)
        val today = date(2026, Calendar.DECEMBER, 21, 23, 55)
        val tomorrow = date(2026, Calendar.DECEMBER, 22, 10, 0)
        val later = date(2026, Calendar.DECEMBER, 24, 9, 5)

        assertEquals("Due today · 11:55 PM", HomeFeedBuilder.dueLabel(now, today))
        assertEquals("Due tomorrow · 10:00 AM", HomeFeedBuilder.dueLabel(now, tomorrow))
        assertEquals("Due 24 Dec · 9:05 AM", HomeFeedBuilder.dueLabel(now, later))
    }

    @Test
    fun build_emitsPendingAssignmentsWithNewFlagsAndUpcoming() {
        val now = date(2026, Calendar.DECEMBER, 21, 12, 0)
        val assignments = listOf(
            home(
                "26AIE111",
                assignment(
                    title = "Assignment 3",
                    due = "21 Dec 2026 11:55 PM",
                    open = "15 Dec 2026 10:00 AM",
                    url = "https://aums/a3",
                ),
            ),
            home(
                "26CSL201",
                assignment(
                    title = "Lab Record",
                    due = "30 Dec 2026 11:55 PM",
                    open = "20 Dec 2026 9:00 AM",
                    url = "https://aums/lab",
                ),
            ),
        )

        val feed = HomeFeedBuilder.build(
            now = now,
            attendance = null,
            marks = null,
            grades = null,
            assignments = assignments,
            seenAt = mapOf("due:https://aums/a3" to now - 60_000),
        )

        val due = feed.assignments.single { it.title == "Assignment 3" }
        assertEquals("Assignment 3", due.title)
        assertEquals(HomeAssignmentStatus.PENDING, due.status)
        assertEquals("Due today · 11:55 PM", due.statusLabel)
        assertFalse(due.isNew)

        val upcoming = feed.assignments.single { it.title == "Lab Record" }
        assertEquals("26CSL201", upcoming.courseCode)
        assertTrue(upcoming.isNew)
    }

    @Test
    fun build_showsRecentSubmittedAndAlwaysShowsDrafts() {
        val now = date(2026, Calendar.DECEMBER, 21, 12, 0)
        val assignments = listOf(
            home(
                "26MAT201",
                assignment(
                    title = "Already done",
                    due = "20 Dec 2026 11:55 PM",
                    status = "Submitted",
                ),
                submittedAt = date(2026, Calendar.DECEMBER, 20, 10, 0),
            ),
            home(
                "26PHY106",
                assignment(
                    title = "Old done",
                    due = "10 Dec 2026 11:55 PM",
                    status = "Submitted",
                ),
                submittedAt = date(2026, Calendar.DECEMBER, 10, 9, 0),
            ),
            home(
                "26AIE111",
                assignment(
                    title = "Fallback done",
                    due = "21 Dec 2026 8:00 AM",
                    status = "Submitted",
                ),
            ),
            home(
                "26CSL201",
                assignment(
                    title = "Draft lab",
                    due = "18 Dec 2026 11:55 PM",
                    status = "Draft - In progress",
                ),
            ),
            home(
                "26MAT201",
                assignment(
                    title = "Late quiz",
                    due = "19 Dec 2026 11:55 PM",
                ),
            ),
        )

        val feed = HomeFeedBuilder.build(
            now = now,
            attendance = null,
            marks = null,
            grades = null,
            assignments = assignments,
            seenAt = emptyMap(),
        )
        val all = feed.assignments

        val submitted = all.filterIsInstance<HomeFeedItem.AssignmentUpdate>()
            .filter { it.status == HomeAssignmentStatus.SUBMITTED }
        assertEquals(setOf("Already done", "Fallback done"), submitted.map { it.title }.toSet())
        assertEquals(
            "1 day ago",
            submitted.single { it.title == "Already done" }.timeLabel,
        )
        assertEquals(
            "4 hrs ago",
            submitted.single { it.title == "Fallback done" }.timeLabel,
        )
        assertTrue(submitted.none { it.isNew })

        val draft = all.filterIsInstance<HomeFeedItem.AssignmentUpdate>()
            .single { it.title == "Draft lab" }
        assertEquals(HomeAssignmentStatus.DRAFT, draft.status)
        assertEquals("DRAFT · IN PROGRESS", draft.statusLabel)
        assertTrue(draft.isNew)

        val overdue = all.filterIsInstance<HomeFeedItem.AssignmentUpdate>()
            .single { it.title == "Late quiz" }
        assertEquals(HomeAssignmentStatus.PENDING, overdue.status)
        assertEquals("OVERDUE · Due 19 Dec", overdue.statusLabel)

        assertTrue(all.none { it.title == "Old done" })
    }

    @Test
    fun build_capsAssignmentFeedAtFive() {
        val now = date(2026, Calendar.DECEMBER, 21, 12, 0)
        val assignments = (1..6).map { index ->
            home(
                "C$index",
                assignment(
                    title = "Task $index",
                    due = "22 Dec 2026 11:55 PM",
                    url = "https://aums/task$index",
                ),
            )
        }
        val feed = HomeFeedBuilder.build(
            now = now,
            attendance = null,
            marks = null,
            grades = null,
            assignments = assignments,
            seenAt = emptyMap(),
        )
        assertEquals(5, feed.assignments.size)
    }

    @Test
    fun build_overview_countsDraftsAndOverdueDraftsAsPending() {
        val now = date(2026, Calendar.DECEMBER, 21, 12, 0)
        val report = attendanceReport(
            listOf(
                course("26AIE111", held = 40.0, attended = 28.0), // 70%, danger
                course("26MAT201", held = 40.0, attended = 38.0), // 95%, safe
                course("26CSL201", held = 40.0, attended = 36.0), // 90%, safe
            ),
        )
        val assignments = listOf(
            home(
                "A",
                assignment("Overdue draft", due = "10 Dec 2026 11:55 PM", status = "Draft - In progress"),
            ),
            home(
                "B",
                assignment("Undated draft", due = "", status = "Draft - In progress"),
            ),
            home(
                "C",
                assignment("Future pending", due = "25 Dec 2026 11:55 PM"),
            ),
            home(
                "D",
                assignment("Overdue pending", due = "15 Dec 2026 11:55 PM"),
            ),
            home(
                "E",
                assignment("Submitted", due = "25 Dec 2026 11:55 PM", status = "Submitted"),
            ),
        )

        val feed = HomeFeedBuilder.build(
            now = now,
            attendance = report,
            marks = null,
            grades = null,
            assignments = assignments,
            seenAt = emptyMap(),
        )

        val overview = feed.overview!!
        assertEquals(3, overview.courseCount)
        assertEquals(1, overview.atRiskCount)
        assertEquals(3, overview.pendingAssignments)
        val attendance = feed.attendance!!
        assertEquals(102.0, attendance.attendedClasses!!, 0.01)
        assertEquals(120.0, attendance.heldClasses!!, 0.01)
        assertEquals(18.0, attendance.absentClasses!!, 0.01)
    }

    @Test
    fun build_summarizesMarksAndGradesWithinSevenDays() {
        val now = date(2026, Calendar.DECEMBER, 21, 12, 0)
        val grades = GradesReport(
            semesterId = "590",
            semesterLabel = "Semester 5",
            status = "Result Published.",
            entries = listOf(
                GradeEntry("1", "26AIE111", "Artificial Intelligence", "2026-2027", "Theory", "A+"),
                GradeEntry("1", "26MAT201", "Mathematics III", "2026-2027", "Theory", "O"),
            ),
            fetchedAt = now,
        )
        val marks = MarksReport(
            semesterId = "590",
            semesterLabel = "Semester 5",
            courses = listOf(MarksCourse("26AIE111"), MarksCourse("26MAT201")),
            components = listOf(
                MarksComponent(
                    examName = "Quiz 1",
                    academicPeriod = "2026-2027",
                    examType = "Regular",
                    cells = listOf(
                        MarkCell("8.0", 8.0, MarkCellStatus.SCORE),
                        MarkCell("6.0", 6.0, MarkCellStatus.SCORE),
                    ),
                ),
                MarksComponent(
                    examName = "Midterm",
                    academicPeriod = "2026-2027",
                    examType = "Regular",
                    cells = listOf(
                        MarkCell("NP", null, MarkCellStatus.NOT_PUBLISHED),
                        MarkCell("18.0", 18.0, MarkCellStatus.SCORE),
                    ),
                ),
            ),
            fetchedAt = now,
        )
        val seenAt = mapOf(
            "grade:590:26AIE111:A+" to now - 2 * 24 * 3_600_000L,
            "grade:590:26MAT201:O" to now - 10 * 24 * 3_600_000L,
            "marks:590:Quiz 1:2026-2027:26AIE111:8.0" to now - 24 * 3_600_000L,
        )

        val feed = HomeFeedBuilder.build(
            now = now,
            attendance = null,
            marks = marks,
            grades = grades,
            assignments = emptyList(),
            seenAt = seenAt,
        )

        val items = feed.assignments + feed.updates

        val gradeSummary = items.filterIsInstance<HomeFeedItem.GradesSummary>().single()
        assertEquals(listOf("26AIE111"), gradeSummary.courseCodes)
        assertEquals(1, gradeSummary.courseCount)
        assertEquals("Semester 5", gradeSummary.semesterLabel)
        assertFalse(gradeSummary.isNew)
        assertEquals(now - 2 * 24 * 3_600_000L, gradeSummary.eventAt)

        val marksSummary = items.filterIsInstance<HomeFeedItem.MarksSummary>().single()
        assertEquals(listOf("26AIE111", "26MAT201"), marksSummary.courseCodes)
        assertEquals(2, marksSummary.courseCount)
        assertEquals("Semester 5", marksSummary.semesterLabel)
        assertTrue(marksSummary.isNew)
        assertEquals(now, marksSummary.eventAt)
    }

    @Test
    fun build_hidesMarksAndGradesSummariesOlderThanSevenDays() {
        val now = date(2026, Calendar.DECEMBER, 21, 12, 0)
        val old = now - 9 * 24 * 3_600_000L
        val grades = GradesReport(
            semesterId = "590",
            semesterLabel = "Semester 5",
            status = "Result Published.",
            entries = listOf(
                GradeEntry("1", "26AIE111", "Artificial Intelligence", "2026-2027", "Theory", "A+"),
            ),
            fetchedAt = now,
        )
        val marks = MarksReport(
            semesterId = "590",
            semesterLabel = "Semester 5",
            courses = listOf(MarksCourse("26AIE111")),
            components = listOf(
                MarksComponent(
                    examName = "Midterm",
                    academicPeriod = "2026-2027",
                    examType = "Regular",
                    cells = listOf(MarkCell("18.0", 18.0, MarkCellStatus.SCORE)),
                ),
            ),
            fetchedAt = now,
        )
        val seenAt = mapOf(
            "grade:590:26AIE111:A+" to old,
            "marks:590:Midterm:2026-2027:26AIE111:18.0" to old,
        )

        val feed = HomeFeedBuilder.build(
            now = now,
            attendance = null,
            marks = marks,
            grades = grades,
            assignments = emptyList(),
            seenAt = seenAt,
        )

        val items = feed.assignments + feed.updates
        assertTrue(items.none { it is HomeFeedItem.MarksSummary })
        assertTrue(items.none { it is HomeFeedItem.GradesSummary })
    }

    @Test
    fun updatedLabel_handlesRelativeAndFallback() {
        val now = date(2026, Calendar.DECEMBER, 21, 12, 0)
        assertEquals("Not synced yet", HomeFeedBuilder.updatedLabel(now, null))
        assertEquals("Updated just now", HomeFeedBuilder.updatedLabel(now, now - 20_000))
        assertEquals("Updated 2 min ago", HomeFeedBuilder.updatedLabel(now, now - 2 * 60_000))
        assertEquals("Updated 3 hrs ago", HomeFeedBuilder.updatedLabel(now, now - 3 * 3_600_000))
    }

    @Test
    fun build_addsOverviewCountersAndUpcomingAssignments() {
        val now = date(2026, Calendar.DECEMBER, 21, 12, 0)
        val report = attendanceReport(
            listOf(
                course("26AIE111", held = 40.0, attended = 28.0), // 70%, danger
                course("26MAT201", held = 40.0, attended = 38.0), // 95%, safe
            ),
        )
        val assignments = listOf(
            home(
                "26AIE111",
                assignment(
                    title = "Assignment 3",
                    due = "25 Dec 2026 11:55 PM",
                    open = "1 Dec 2026 10:00 AM",
                ),
            ),
            home(
                "26CSL201",
                assignment(
                    title = "Lab Record",
                    due = "30 Dec 2026 11:55 PM",
                    open = "1 Dec 2026 10:00 AM",
                ),
            ),
        )

        val feed = HomeFeedBuilder.build(
            now = now,
            attendance = report,
            marks = null,
            grades = null,
            assignments = assignments,
            seenAt = emptyMap(),
        )

        val overview = feed.overview!!
        assertEquals(2, overview.courseCount)
        assertEquals(1, overview.atRiskCount)
        assertEquals(2, overview.pendingAssignments)
        val attendance = feed.attendance!!
        assertEquals(66.0, attendance.attendedClasses!!, 0.01)
        assertEquals(80.0, attendance.heldClasses!!, 0.01)
        assertEquals(14.0, attendance.absentClasses!!, 0.01)

        assertEquals(
            listOf("Assignment 3", "Lab Record"),
            feed.assignments.map { it.title },
        )
    }

    @Test
    fun build_handlesRealPortalCommaDatesForPendingAssignments() {
        val now = date(2026, Calendar.DECEMBER, 23, 10, 30)
        val assignments = listOf(
            home(
                "26AIE115",
                assignment(
                    title = "Lab Exercise 3 - CSS Basics",
                    status = "Not Started",
                    open = "23 Dec, 2026 10:10 AM",
                    due = "4 Jan, 2027 10:10 AM",
                ),
            ),
            home(
                "26AIE111",
                assignment(
                    title = "Lab 3.0",
                    status = "Submitted 22 Dec, 2026 11:46 AM",
                    open = "22 Dec, 2026 8:50 AM",
                    due = "22 Dec, 2026 11:50 AM",
                ),
                submittedAt = date(2026, Calendar.DECEMBER, 22, 11, 46),
            ),
        )
        val feed = HomeFeedBuilder.build(
            now = now,
            attendance = null,
            marks = null,
            grades = null,
            assignments = assignments,
            seenAt = emptyMap(),
        )
        assertEquals(1, feed.overview!!.pendingAssignments)
        assertEquals(
            listOf("Lab Exercise 3 - CSS Basics", "Lab 3.0"),
            feed.assignments.map { it.title },
        )
        val submitted = feed.assignments
            .single { it.status == HomeAssignmentStatus.SUBMITTED }
        assertEquals("Lab 3.0", submitted.title)
        assertEquals("22 hrs ago", submitted.timeLabel)
    }

    @Test
    fun build_overviewUsesSiteCourseCountForCurrentSemester() {
        val now = date(2026, Calendar.DECEMBER, 21, 12, 0)
        val report = attendanceReport(
            listOf(
                course("26AIE111", held = 40.0, attended = 38.0),
                course("26MAT201", held = 40.0, attended = 38.0),
            ),
        )
        val feed = HomeFeedBuilder.build(
            now = now,
            attendance = report,
            marks = null,
            grades = null,
            assignments = emptyList(),
            seenAt = emptyMap(),
            siteCourseCount = 7,
        )
        assertEquals(7, feed.overview!!.courseCount)
    }

    @Test
    fun greetingFor_matchesTimeOfDay() {
        assertEquals("Good morning", HomeFeedBuilder.greetingFor(9))
        assertEquals("Good afternoon", HomeFeedBuilder.greetingFor(14))
        assertEquals("Good evening", HomeFeedBuilder.greetingFor(20))
    }

    @Test
    fun build_groupsAssignmentsTogetherDraftsFirstAndKeepsUpdatesSeparate() {
        val now = date(2026, Calendar.DECEMBER, 23, 10, 30)
        val assignments = listOf(
            home(
                "26AIE115",
                assignment(
                    title = "Draft task",
                    status = "Draft - In progress",
                    open = "23 Dec, 2026 10:10 AM",
                    due = "4 Jan, 2027 10:10 AM",
                ),
            ),
            home(
                "26AIE115",
                assignment(
                    title = "Pending task",
                    status = "Not Started",
                    open = "23 Dec, 2026 10:10 AM",
                    due = "4 Jan, 2027 10:10 AM",
                ),
            ),
            home(
                "26AIE111",
                assignment(
                    title = "Done task",
                    status = "Submitted",
                    open = "22 Dec, 2026 8:50 AM",
                    due = "22 Dec, 2026 11:50 AM",
                ),
                submittedAt = date(2026, Calendar.DECEMBER, 22, 11, 46),
            ),
        )
        val grades = GradesReport(
            semesterId = "590",
            semesterLabel = "Semester 2",
            status = "Result Published.",
            entries = listOf(
                GradeEntry("1", "26AIE111", "AI", "2026-2027", "Theory", "A+"),
            ),
            fetchedAt = now,
        )
        val feed = HomeFeedBuilder.build(
            now = now,
            attendance = null,
            marks = null,
            grades = grades,
            assignments = assignments,
            seenAt = emptyMap(),
        )
        assertEquals(
            listOf("Draft task", "Pending task", "Done task"),
            feed.assignments.map { it.title },
        )
        assertEquals(1, feed.updates.size)
        assertTrue(feed.updates.single() is HomeFeedItem.GradesSummary)
    }
}
