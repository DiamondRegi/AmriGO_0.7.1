package dev.aums.blink.data.attendance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceParserTest {

    private val semestersHtml = """
        <html><body>
        <form>
          <select name="htmlPageTopContainer_selectSem">
            <option value="0">Select</option>
            <option value="590">Semester 1</option>
            <option value="591">Semester 2</option>
            <option value="857" selected>Semester 9</option>
          </select>
        </form>
        </body></html>
    """.trimIndent()

    private val summaryHtml = """
        <html><body>
        <table class="attendance">
          <thead>
            <tr>
              <th>Course Code</th>
              <th>Course Name</th>
              <th>Type</th>
              <th>Academic Period</th>
              <th>Exam Type</th>
              <th>No of Classes</th>
              <th>Class Attended</th>
              <th>%</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td>22MAT101</td>
              <td>Calculus &amp; Linear Algebra</td>
              <td>Theory</td>
              <td>2025-26</td>
              <td>Regular</td>
              <td>20.0</td>
              <td>17.0</td>
              <td>85.00</td>
            </tr>
            <tr>
              <td></td>
              <td>Total</td>
              <td></td>
              <td></td>
              <td></td>
              <td></td>
              <td></td>
              <td>85.00</td>
            </tr>
            <tr>
              <td>22PHY102</td>
              <td>Physics Lab</td>
              <td>Practical/Clinical</td>
              <td>2025-26</td>
              <td>Regular</td>
              <td>10</td>
              <td>10</td>
              <td>100%</td>
            </tr>
            <tr>
              <td>Total</td>
              <td></td>
              <td></td>
              <td></td>
              <td></td>
              <td></td>
              <td></td>
              <td>100.00</td>
            </tr>
            <tr>
              <td>22CSE103</td>
              <td>Programming</td>
              <td>Theory</td>
              <td>2025-26</td>
              <td>Regular</td>
              <td>12</td>
              <td>8</td>
              <td></td>
            </tr>
          </tbody>
        </table>
        </body></html>
    """.trimIndent()

    @Test
    fun parseSemesters_extractsOptionsAndSelectedId() {
        val page = AttendanceParser.parseSemesters(semestersHtml)
        assertNotNull(page)
        assertEquals(listOf("590", "591", "857"), page!!.options.map { it.id })
        assertEquals(
            listOf("Semester 1", "Semester 2", "Semester 9"),
            page.options.map { it.label },
        )
        assertEquals("857", page.selectedId)
    }

    @Test
    fun parseSemesters_fallsBackToHiddenSelectedValue() {
        val html = """
            <html><body>
            <form>
              <select name="htmlPageTopContainer_selectSem">
                <option value="0">Select</option>
                <option value="590">Semester 1</option>
                <option value="591">Semester 2</option>
              </select>
              <input type="hidden" name="htmlPageTopContainer_selectSem" value="591" />
            </form>
            </body></html>
        """.trimIndent()

        val page = AttendanceParser.parseSemesters(html)
        assertNotNull(page)
        assertEquals("591", page!!.selectedId)
    }

    @Test
    fun parseSemesters_returnsNullWhenPortalMarkupChanges() {
        assertNull(AttendanceParser.parseSemesters("<html><body>Maintenance</body></html>"))
        assertNull(
            AttendanceParser.parseSemesters(
                "<html><body><select name=\"other\"><option value=\"1\">One</option></select></body></html>",
            ),
        )
    }

    private val portalNestedSummaryHtml = """
        <html><body>
        <table>
          <tr><td>Comprehensive Attendance Report</td></tr>
          <tr><td colspan="2">
            <table>
              <tr>
                <td>Semester:
                  <select name="htmlPageTopContainer_selectSem">
                    <option value="0">Select</option>
                    <option value="590" selected>1</option>
                  </select>
                  Course:
                  <select name="htmlPageTopContainer_selectCourse">
                    <option value="73555">22ADM101:Foundations of Indian Heritage</option>
                  </select>
                </td>
              </tr>
              <tr><td colspan="8">
                <div>
                  <table border="1">
                    <tr>
                      <td><span><b>Course Code</b></span></td>
                      <td><span><b>Course Name</b></span></td>
                      <td><span><b>Type</b></span></td>
                      <td><span><b>Academic Period</b></span></td>
                      <td><span><b>Exam Type</b></span></td>
                      <td><span><b>No of Classes</b></span></td>
                      <td><span><b>Class Attended</b></span></td>
                      <td><span><b>%</b></span></td>
                    </tr>
                    <tr>
                      <td><span>22ADM101</span></td>
                      <td><span>Foundations of Indian Heritage</span></td>
                      <td><span>Theory</span></td>
                      <td><span>2026-2027</span></td>
                      <td><span>Regular</span></td>
                      <td><span>15</span></td>
                      <td><span>15.0</span></td>
                      <td><span>100.0</span></td>
                    </tr>
                    <tr>
                      <td><span>&nbsp;</span></td>
                      <td><span>&nbsp;</span></td>
                      <td><span>Total</span></td>
                      <td><span>&nbsp;</span></td>
                      <td><span>&nbsp;</span></td>
                      <td></td>
                      <td></td>
                      <td><span>100.0</span></td>
                    </tr>
                    <tr>
                      <td><span>22AVP103</span></td>
                      <td><span>Mastery Over Mind</span></td>
                      <td><span>Practical/Clinical</span></td>
                      <td><span>2026-2027</span></td>
                      <td><span>Regular</span></td>
                      <td><span>7</span></td>
                      <td><span>6.0</span></td>
                      <td><span>85.71</span></td>
                    </tr>
                    <tr>
                      <td><span>&nbsp;</span></td>
                      <td><span>&nbsp;</span></td>
                      <td><span>Total</span></td>
                      <td><span>&nbsp;</span></td>
                      <td><span>&nbsp;</span></td>
                      <td></td>
                      <td></td>
                      <td><span>85.71</span></td>
                    </tr>
                  </table>
                </div>
              </td></tr>
            </table>
          </td></tr>
        </table>
        </body></html>
    """.trimIndent()

    @Test
    fun parseSemesters_normalizesNumericPortalLabels() {
        val html = """
            <html><body>
            <select name="htmlPageTopContainer_selectSem" id="htmlPageTopContainer_selectSem">
              <option value="0">Select</option>
              <option value="590" selected>1</option>
              <option value="857">9</option>
            </select>
            </body></html>
        """.trimIndent()

        val page = AttendanceParser.parseSemesters(html)
        assertNotNull(page)
        assertEquals(listOf("Semester 1", "Semester 9"), page!!.options.map { it.label })
        assertEquals("590", page.selectedId)
    }

    @Test
    fun parseReport_handlesPortalLayoutTablesWrappingTheSummaryTable() {
        val report = AttendanceParser.parseReport(
            html = portalNestedSummaryHtml,
            semesterId = "590",
            semesterLabel = "Semester 1",
            fetchedAt = 42L,
        )
        assertNotNull(report)
        assertEquals(2, report!!.courses.size)
        assertEquals("22ADM101", report.courses[0].code)
        assertEquals("Foundations of Indian Heritage", report.courses[0].name)
        assertEquals(15.0, report.courses[0].classesHeld!!, 0.001)
        assertEquals(15.0, report.courses[0].classesAttended!!, 0.001)
        assertEquals("Practical/Clinical", report.courses[1].type)
        assertEquals(7.0, report.courses[1].classesHeld!!, 0.001)
        assertEquals(6.0, report.courses[1].classesAttended!!, 0.001)
        // 21 attended / 22 held = 95.4545...%
        assertEquals(95.454545, report.overallPercentage!!, 0.001)
    }

    @Test
    fun parseReport_readsStudentProfileFromSummaryHeader() {
        val html = """
            <html><body>
            <table>
              <tr><td>Comprehensive Attendance Report</td></tr>
              <tr><td>
                <table>
                  <tr>
                    <td>Roll&nbsp;No:</td>
                    <td>AM.SC.U4AIE00001</td>
                    <td>Name:</td>
                    <td>Sample Student</td>
                    <td>Academic&nbsp;Program&nbsp;&amp;&nbsp;Branch:</td>
                    <td>B.Tech2026
                      AIE</td>
                  </tr>
                  <tr><td>
                    <table>
                      <tr>
                        <td>Course Code</td><td>Course Name</td><td>Type</td>
                        <td>Academic Period</td><td>Exam Type</td>
                        <td>No of Classes</td><td>Class Attended</td><td>%</td>
                      </tr>
                      <tr>
                        <td>22ADM101</td><td>Foundations of Indian Heritage</td>
                        <td>Theory</td><td>2026-2027</td><td>Regular</td>
                        <td>10</td><td>9.0</td><td>90.0</td>
                      </tr>
                    </table>
                  </td></tr>
                </table>
              </td></tr>
            </table>
            </body></html>
        """.trimIndent()

        val report = AttendanceParser.parseReport(html, "590", "Semester 1", 7L)
        assertNotNull(report)
        val profile = report!!.studentProfile
        assertNotNull(profile)
        assertEquals("Sample Student", profile!!.name)
        assertEquals("AM.SC.U4AIE00001", profile.rollNumber)
        assertEquals("B.Tech2026 AIE", profile.programBranch)
        assertEquals(1, report.courses.size)
    }

    @Test
    fun parseStudentProfile_returnsNullWhenHeaderIsMissing() {
        assertNull(AttendanceParser.parseStudentProfile(summaryHtml))
        assertNull(AttendanceParser.parseStudentProfile("<html><body></body></html>"))
    }

    @Test
    fun parseReport_extractsCoursesSkipsTotalsAndComputesWeightedOverall() {
        val report = AttendanceParser.parseReport(
            html = summaryHtml,
            semesterId = "591",
            semesterLabel = "Semester 2",
            fetchedAt = 1_700_000_000_000L,
        )
        assertNotNull(report)
        assertEquals(3, report!!.courses.size)
        assertEquals(1_700_000_000_000L, report.fetchedAt)
        assertEquals("Semester 2", report.semesterLabel)

        val math = report.courses[0]
        assertEquals("22MAT101", math.code)
        assertEquals("Calculus & Linear Algebra", math.name)
        assertEquals("Theory", math.type)
        assertEquals(20.0, math.classesHeld!!, 0.001)
        assertEquals(17.0, math.classesAttended!!, 0.001)
        assertEquals(85.0, math.percentage!!, 0.001)

        val lab = report.courses[1]
        assertEquals("Practical/Clinical", lab.type)
        assertEquals(100.0, lab.percentage!!, 0.001)

        val programming = report.courses[2]
        assertEquals(66.666667, programming.percentage!!, 0.001)

        // (17 + 10 + 8) / (20 + 10 + 12) = 35 / 42 = 83.333...%
        assertEquals(83.333333, report.overallPercentage!!, 0.001)
    }

    @Test
    fun parseReport_emptySummaryTableIsValidEmptyReport() {
        val html = """
            <html><body>
            <table>
              <tr>
                <th>Course Code</th><th>Course Name</th><th>Type</th>
                <th>Academic Period</th><th>Exam Type</th>
                <th>No of Classes</th><th>Class Attended</th><th>%</th>
              </tr>
            </table>
            </body></html>
        """.trimIndent()

        val report = AttendanceParser.parseReport(html, "590", "Semester 1", 42L)
        assertNotNull(report)
        assertTrue(report!!.courses.isEmpty())
        assertNull(report.overallPercentage)
    }

    @Test
    fun parseReport_returnsNullWhenSummaryMarkupChanges() {
        assertNull(
            AttendanceParser.parseReport(
                html = "<html><body><table><tr><td>No table here</td></tr></table></body></html>",
                semesterId = "590",
                semesterLabel = "Semester 1",
                fetchedAt = 1L,
            ),
        )
    }

    @Test
    fun attendanceEndpoints_buildsExpectedFormFields() {
        val body = AttendanceEndpoints.formBody(AttendanceEndpoints.ACTION_SHOW_SUMMARY, "857")
        val fields = buildMap {
            for (index in 0 until body.size) {
                put(body.name(index), body.value(index))
            }
        }
        assertEquals("1", fields[AttendanceEndpoints.FIELD_PAGE_REF_INDEX])
        assertEquals(
            "UMS-ATD_SHOW_ATDSUMMARY_SCREEN",
            fields[AttendanceEndpoints.FIELD_ACTION],
        )
        assertEquals("857", fields[AttendanceEndpoints.FIELD_SEMESTER])
        assertEquals("0", fields[AttendanceEndpoints.FIELD_COURSE])
        assertEquals("0", fields[AttendanceEndpoints.FIELD_TYPE])
        assertEquals("", fields[AttendanceEndpoints.FIELD_STATUS])
        assertEquals("I", fields[AttendanceEndpoints.FIELD_NOTIFY])
        assertEquals("aumsam.amrita.edu", AttendanceEndpoints.pageUrl.host)
    }
}
