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
    fun build_emitsDueAndReleasedAssignmentsWithNewFlags() {
        val now = date(2026, Calendar.DECEMBER, 21, 12, 0)
        val assignments = listOf(
            HomeAssignment(
                siteId = "s1",
                courseCode = "26AIE111",
                assignment = assignment(
                    title = "Assignment 3",
                    due = "21 Dec 2026 11:55 PM",
                    open = "15 Dec 2026 10:00 AM",
                ),
            ),
            HomeAssignment(
                siteId = "s2",
                courseCode = "26CSL201",
                assignment = assignment(
                    title = "Lab Record",
                    due = "30 Dec 2026 11:55 PM",
                    open = "20 Dec 2026 9:00 AM",
                ),
            ),
            HomeAssignment(
                siteId = "s3",
                courseCode = "26MAT201",
                assignment = assignment(
                    title = "Already done",
                    due = "21 Dec 2026 11:55 PM",
                    status = "Submitted",
                ),
            ),
        )

        val feed = HomeFeedBuilder.build(
            now = now,
            attendance = null,
            marks = null,
            grades = null,
            assignments = assignments,
            seenKeys = setOf("release:https://aums/Lab Record"),
        )

        val today = feed.today
        assertEquals(1, today.size)
        val due = today.single() as HomeFeedItem.AssignmentDue
        assertEquals("Assignment 3", due.title)
        assertEquals("Due today · 11:55 PM", due.dueLabel)
        assertTrue(due.isNew)

        val earlier = feed.earlier
        assertEquals(1, earlier.size)
        val released = earlier.single() as HomeFeedItem.AssignmentReleased
        assertEquals("Lab Record", released.title)
        assertEquals("26CSL201", released.courseCode)
        assertFalse(released.isNew)
    }

    @Test
    fun build_emitsGradesAndLatestMarksComponent() {
        val now = date(2026, Calendar.DECEMBER, 21, 12, 0)
        val reportTime = date(2026, Calendar.DECEMBER, 21, 9, 0)
        val grades = GradesReport(
            semesterId = "590",
            semesterLabel = "Semester 5",
            status = "Result Published.",
            entries = listOf(
                GradeEntry("1", "26AIE111", "Artificial Intelligence", "2026-2027", "Theory", "A+"),
            ),
            fetchedAt = reportTime,
        )
        val marks = MarksReport(
            semesterId = "590",
            semesterLabel = "Semester 5",
            courses = listOf(MarksCourse("26MAT201")),
            components = listOf(
                MarksComponent(
                    examName = "Quiz 1",
                    academicPeriod = "2026-2027",
                    examType = "Regular",
                    cells = listOf(MarkCell("4.0", 4.0, MarkCellStatus.SCORE)),
                ),
                MarksComponent(
                    examName = "Midterm",
                    academicPeriod = "2026-2027",
                    examType = "Regular",
                    cells = listOf(MarkCell("18.0", 18.0, MarkCellStatus.SCORE)),
                ),
            ),
            fetchedAt = reportTime,
        )

        val feed = HomeFeedBuilder.build(
            now = now,
            attendance = null,
            marks = marks,
            grades = grades,
            assignments = emptyList(),
            seenKeys = emptySet(),
            courseNames = mapOf("26MAT201" to "Mathematics III"),
        )

        val items = feed.today
        val grade = items.filterIsInstance<HomeFeedItem.GradePublished>().single()
        assertEquals("A+", grade.grade)
        assertEquals("Artificial Intelligence", grade.courseName)
        assertEquals("Semester 5", grade.semesterLabel)
        assertTrue(grade.isNew)

        val marksItem = items.filterIsInstance<HomeFeedItem.MarksPublished>().single()
        assertEquals("Midterm", marksItem.componentLabel)
        assertEquals("Semester 5", marksItem.semesterLabel)
        assertEquals("Mathematics III", marksItem.courseName)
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
        val grades = GradesReport(
            semesterId = "590",
            semesterLabel = "Semester 5",
            status = "Result Published.",
            entries = listOf(
                GradeEntry("1", "26AIE111", "Artificial Intelligence", "2026-2027", "Theory", "O"),
                GradeEntry("1", "26MAT201", "Mathematics III", "2026-2027", "Theory", "A"),
            ),
            fetchedAt = now,
        )
        val assignments = listOf(
            HomeAssignment(
                siteId = "s1",
                courseCode = "26AIE111",
                assignment = assignment(
                    title = "Assignment 3",
                    due = "25 Dec 2026 11:55 PM",
                    open = "1 Dec 2026 10:00 AM",
                ),
            ),
            HomeAssignment(
                siteId = "s2",
                courseCode = "26CSL201",
                assignment = assignment(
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
            grades = grades,
            assignments = assignments,
            seenKeys = emptySet(),
        )

        val overview = feed.overview!!
        assertEquals(2, overview.courseCount)
        assertEquals(1, overview.atRiskCount)
        assertEquals(2, overview.pendingAssignments)
        assertEquals("9.00", overview.expectedSgpa?.formatted)
        assertEquals(2, overview.expectedSgpa?.gradedCount)
        assertEquals(66.0, feed.attendance!!.attendedClasses!!, 0.01)
        assertEquals(80.0, feed.attendance!!.heldClasses!!, 0.01)
        assertEquals(14.0, feed.attendance!!.absentClasses!!, 0.01)

        assertEquals(listOf("Assignment 3"), feed.today.filterIsInstance<HomeFeedItem.AssignmentDue>().map { it.title })
        assertEquals(listOf("Lab Record"), feed.upcoming.map { it.title })
    }

    @Test
    fun build_emitsNewestMarkPerCourseAcrossComponents() {
        val now = date(2026, Calendar.DECEMBER, 21, 12, 0)
        val reportTime = date(2026, Calendar.DECEMBER, 21, 9, 0)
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
            fetchedAt = reportTime,
        )

        val feed = HomeFeedBuilder.build(
            now = now,
            attendance = null,
            marks = marks,
            grades = null,
            assignments = emptyList(),
            seenKeys = emptySet(),
        )

        val marksItems = feed.today.filterIsInstance<HomeFeedItem.MarksPublished>()
        assertEquals(2, marksItems.size)
        assertEquals("Quiz 1", marksItems[0].componentLabel)
        assertEquals("Midterm", marksItems[1].componentLabel)
        assertEquals("Semester 5", marksItems[0].semesterLabel)
    }

    @Test
    fun greetingFor_matchesTimeOfDay() {
        assertEquals("Good morning", HomeFeedBuilder.greetingFor(9))
        assertEquals("Good afternoon", HomeFeedBuilder.greetingFor(14))
        assertEquals("Good evening", HomeFeedBuilder.greetingFor(20))
    }
}
