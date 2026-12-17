package dev.aums.blink.data.marks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarksParserTest {

    private val semestersHtml = """
        <html><body>
        <form>
          <select name="htmlPageTopContainer_selectStep" id="htmlPageTopContainer_selectStep">
            <option value="0">Select</option>
            <option value="590">1</option>
            <option value="591" selected>2</option>
          </select>
        </form>
        </body></html>
    """.trimIndent()

    private val nestedReportHtml = """
        <html><body>
        <table>
          <tr><td>View Published Marks</td></tr>
          <tr><td>
            <table>
              <tr><td>
                <select name="htmlPageTopContainer_selectStep">
                  <option value="590" selected>1</option>
                  <option value="591">2</option>
                </select>
              </td></tr>
              <tr><td colspan="6">
                <div>
                  <table border="1">
                    <tr>
                      <td><span><b>Exam Name</b></span></td>
                      <td><span><b>Academic Period</b></span></td>
                      <td><span><b>Exam Type</b></span></td>
                      <td><span><b>22ADM101</b></span></td>
                      <td><span><b>22AVP103</b></span></td>
                      <td><span><b>26MAT110</b></span></td>
                    </tr>
                    <tr>
                      <td><span>Assignment</span></td>
                      <td><span>2026-2027</span></td>
                      <td><span>Regular</span></td>
                      <td><span>10.0</span></td>
                      <td><span>NP</span></td>
                      <td><span>&nbsp;</span></td>
                    </tr>
                    <tr>
                      <td><span>Class test I</span></td>
                      <td><span>2026-2027</span></td>
                      <td><span>Regular</span></td>
                      <td><span>8.5</span></td>
                      <td><span>9</span></td>
                      <td><span>7.0</span></td>
                    </tr>
                    <tr>
                      <td><span>Midterm evaluation</span></td>
                      <td><span>2026-2027</span></td>
                      <td><span>Regular</span></td>
                      <td><span>NP</span></td>
                      <td><span>NP</span></td>
                      <td><span>18.0</span></td>
                    </tr>
                    <tr>
                      <td><span>Attendance</span></td>
                      <td><span>2026-2027</span></td>
                      <td><span>Regular</span></td>
                      <td><span>AB</span></td>
                      <td><span>9.0</span></td>
                      <td><span>10.0</span></td>
                    </tr>
                  </table>
                </div>
                <div>NP: Not Published</div>
              </td></tr>
            </table>
          </td></tr>
        </table>
        </body></html>
    """.trimIndent()

    @Test
    fun parseSemesters_extractsOptionsNormalizesLabelsAndSelectedId() {
        val page = MarksParser.parseSemesters(semestersHtml)
        assertNotNull(page)
        assertEquals(listOf("590", "591"), page!!.options.map { it.id })
        assertEquals(listOf("Semester 1", "Semester 2"), page.options.map { it.label })
        assertEquals("591", page.selectedId)
    }

    @Test
    fun parseSemesters_returnsNullWhenPortalMarkupChanges() {
        assertNull(MarksParser.parseSemesters("<html><body>Maintenance</body></html>"))
        assertNull(
            MarksParser.parseSemesters(
                "<html><body><select name=\"other\"><option value=\"1\">One</option></select></body></html>",
            ),
        )
    }

    @Test
    fun parseReport_parsesNestedMatrixWithScoresBlankAndNotPublished() {
        val report = MarksParser.parseReport(
            html = nestedReportHtml,
            semesterId = "590",
            semesterLabel = "Semester 1",
            fetchedAt = 1_700_000_000_000L,
        )
        assertNotNull(report)
        assertEquals(1_700_000_000_000L, report!!.fetchedAt)
        assertEquals(listOf("22ADM101", "22AVP103", "26MAT110"), report.courses.map { it.code })
        assertEquals(4, report.components.size)

        val assignment = report.components[0]
        assertEquals("Assignment", assignment.examName)
        assertEquals("2026-2027", assignment.academicPeriod)
        assertEquals("Regular", assignment.examType)
        assertEquals(MarkCellStatus.SCORE, assignment.cells[0].status)
        assertEquals(10.0, assignment.cells[0].value!!, 0.001)
        assertEquals("10.0", assignment.cells[0].display)
        assertEquals(MarkCellStatus.NOT_PUBLISHED, assignment.cells[1].status)
        assertEquals("NP", assignment.cells[1].display)
        assertEquals(MarkCellStatus.EMPTY, assignment.cells[2].status)
        assertNull(assignment.cells[2].value)

        val classTest = report.components[1]
        assertEquals(8.5, classTest.cells[0].value!!, 0.001)
        assertEquals(9.0, classTest.cells[1].value!!, 0.001)
        assertEquals(7.0, classTest.cells[2].value!!, 0.001)

        val midterm = report.components[2]
        assertEquals(MarkCellStatus.NOT_PUBLISHED, midterm.cells[0].status)
        assertEquals(MarkCellStatus.NOT_PUBLISHED, midterm.cells[1].status)
        assertEquals(18.0, midterm.cells[2].value!!, 0.001)

        val attendance = report.components[3]
        assertEquals(MarkCellStatus.OTHER, attendance.cells[0].status)
        assertEquals("AB", attendance.cells[0].display)
        assertNull(attendance.cells[0].value)
    }

    @Test
    fun parseReport_headerWithNoMarkRowsIsValidEmptyReport() {
        val html = """
            <html><body>
            <table>
              <tr>
                <td>Exam Name</td><td>Academic Period</td><td>Exam Type</td>
                <td>22ADM101</td><td>22AVP103</td>
              </tr>
            </table>
            <div>NP: Not Published</div>
            </body></html>
        """.trimIndent()

        val report = MarksParser.parseReport(html, "591", "Semester 2", 42L)
        assertNotNull(report)
        assertEquals(listOf("22ADM101", "22AVP103"), report!!.courses.map { it.code })
        assertTrue(report.components.isEmpty())
    }

    @Test
    fun parseReport_noPublishedMarksPageIsValidEmptyReport() {
        val html = """
            <html><body>
            <form>
              <select name="htmlPageTopContainer_selectStep">
                <option value="590">1</option>
                <option value="591" selected>2</option>
              </select>
              <div id="marks"><table border="0"></table></div>
              <input type="hidden" name="htmlPageTopContainer_status" value="Result Not Published." />
            </form>
            </body></html>
        """.trimIndent()

        val report = MarksParser.parseReport(html, "591", "Semester 2", 99L)
        assertNotNull(report)
        assertTrue(report!!.courses.isEmpty())
        assertTrue(report.components.isEmpty())
        assertEquals("Semester 2", report.semesterLabel)
        assertEquals(99L, report.fetchedAt)
    }

    @Test
    fun parseReport_returnsNullWhenMarkupChanges() {
        assertNull(
            MarksParser.parseReport(
                html = "<html><body><table><tr><td>No matrix here</td></tr></table></body></html>",
                semesterId = "590",
                semesterLabel = "Semester 1",
                fetchedAt = 1L,
            ),
        )
    }

    @Test
    fun marksEndpoints_buildsExpectedFormFields() {
        val body = MarksEndpoints.formBody("590")
        val fields = buildMap {
            for (index in 0 until body.size) {
                put(body.name(index), body.value(index))
            }
        }
        assertEquals("1", fields[MarksEndpoints.FIELD_PAGE_REF_INDEX])
        assertEquals(
            "UMS-EVAL_STUDMARKVIEW_SELSEM_SCREEN",
            fields[MarksEndpoints.FIELD_ACTION],
        )
        assertEquals("590", fields[MarksEndpoints.FIELD_SEMESTER])
        assertEquals("", fields[MarksEndpoints.FIELD_STATUS])
        assertEquals("I", fields[MarksEndpoints.FIELD_NOTIFY])
        assertEquals("aumsam.amrita.edu", MarksEndpoints.pageUrl.host)
    }
}
