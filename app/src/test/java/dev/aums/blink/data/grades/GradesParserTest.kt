package dev.aums.blink.data.grades

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GradesParserTest {

    private val publishedHtml = """
        <html><body>
        <form name="gradeForm" method="POST">
          <table>
            <tr><td>
              <select name="htmlPageTopContainer_selectStep">
                <option value="0">Select</option>
                <option value="590" SELECTED>1</option>
                <option value="591">2</option>
              </select>
            </td></tr>
            <tr><td>
              <div data-transform="none" id="Grades">
                <TABLE WIDTH="75%" BORDER="1">
                  <TR CLASS="">
                    <TD><SPAN CLASS="rowBG1"><b>Sem</b></SPAN></TD>
                    <TD><SPAN CLASS="rowBG1"><b>Course Code</b></SPAN></TD>
                    <TD><SPAN CLASS="rowBG1"><b>Course Name<b></SPAN></TD>
                    <TD><SPAN CLASS="rowBG1"><b>Academic Term Period<b></SPAN></TD>
                    <TD><SPAN CLASS="rowBG1"><b>Type<b></SPAN></TD>
                    <TD><SPAN CLASS="rowBG1"><b>Grade</b></SPAN></TD>
                  </TR>
                  <TR CLASS="">
                    <TD><SPAN CLASS="rowBG1">1</SPAN></TD>
                    <TD><SPAN CLASS="rowBG1">26AIE113</SPAN></TD>
                    <TD><SPAN CLASS="rowBG1">Introduction to Artificial Intelligence</SPAN></TD>
                    <TD><SPAN CLASS="rowBG1">2026-2027</SPAN></TD>
                    <TD><SPAN CLASS="rowBG1">Theory</SPAN></TD>
                    <TD><SPAN CLASS="rowBG1">A+</SPAN></TD>
                  </TR>
                  <TR CLASS="">
                    <TD><SPAN CLASS="rowBG1">1</SPAN></TD>
                    <TD><SPAN CLASS="rowBG1">26AIE111</SPAN></TD>
                    <TD><SPAN CLASS="rowBG1">Programming&nbsp;Fundamentals</SPAN></TD>
                    <TD><SPAN CLASS="rowBG1">2026-2027</SPAN></TD>
                    <TD><SPAN CLASS="rowBG1">Lab</SPAN></TD>
                    <TD><SPAN CLASS="rowBG1">RA</SPAN></TD>
                  </TR>
                  <TR CLASS="">
                    <TD><SPAN CLASS="rowBG1">1</SPAN></TD>
                    <TD><SPAN CLASS="rowBG1"></SPAN></TD>
                    <TD><SPAN CLASS="rowBG1"></SPAN></TD>
                    <TD><SPAN CLASS="rowBG1"></SPAN></TD>
                    <TD><SPAN CLASS="rowBG1"></SPAN></TD>
                    <TD><SPAN CLASS="rowBG1"></SPAN></TD>
                  </TR>
                </TABLE>
              </div>
            </td></tr>
          </table>
          <INPUT TYPE="HIDDEN" name="htmlPageTopContainer_status" value="Result Published.">
        </form>
        </body></html>
    """.trimIndent()

    private val notPublishedHtml = """
        <html><body>
        <form name="gradeForm" method="POST">
          <select name="htmlPageTopContainer_selectStep">
            <option value="590">1</option>
          </select>
          <div data-transform="none" id="Grades">
            <TABLE WIDTH="75%" HEIGHT="0" BORDER="1">
              <TR CLASS="">
                <TD><SPAN CLASS="rowBG1"><b>Sem</b></SPAN></TD>
                <TD><SPAN CLASS="rowBG1"><b>Course Code</b></SPAN></TD>
                <TD><SPAN CLASS="rowBG1"><b>Course Name<b></SPAN></TD>
                <TD><SPAN CLASS="rowBG1"><b>Academic Term Period<b></SPAN></TD>
                <TD><SPAN CLASS="rowBG1"><b>Type<b></SPAN></TD>
                <TD><SPAN CLASS="rowBG1"><b>Grade</b></SPAN></TD>
              </TR>
            </TABLE>
          </div>
          <INPUT TYPE="HIDDEN" name="htmlPageTopContainer_status" value="Result Not Published.">
        </form>
        </body></html>
    """.trimIndent()

    @Test
    fun parseReport_parsesPublishedGradesTable() {
        val report = GradesParser.parseReport(
            html = publishedHtml,
            semesterId = "590",
            semesterLabel = "Semester 1",
            fetchedAt = 1_700_000_000_000L,
        )
        assertNotNull(report)
        report!!
        assertEquals("590", report.semesterId)
        assertEquals("Semester 1", report.semesterLabel)
        assertEquals("Result Published.", report.status)
        assertEquals(1_700_000_000_000L, report.fetchedAt)
        assertEquals(2, report.entries.size)

        val first = report.entries[0]
        assertEquals("1", first.semester)
        assertEquals("26AIE113", first.courseCode)
        assertEquals("Introduction to Artificial Intelligence", first.courseName)
        assertEquals("2026-2027", first.academicTermPeriod)
        assertEquals("Theory", first.type)
        assertEquals("A+", first.grade)

        val second = report.entries[1]
        assertEquals("26AIE111", second.courseCode)
        assertEquals("Programming Fundamentals", second.courseName)
        assertEquals("RA", second.grade)
    }

    @Test
    fun parseReport_returnsEmptyReportWhenResultNotPublished() {
        val report = GradesParser.parseReport(
            html = notPublishedHtml,
            semesterId = "590",
            semesterLabel = "Semester 1",
            fetchedAt = 42L,
        )
        assertNotNull(report)
        report!!
        assertEquals("Result Not Published.", report.status)
        assertEquals(emptyList<GradeEntry>(), report.entries)
        assertEquals(42L, report.fetchedAt)
    }

    @Test
    fun parseReport_treatsPageTextNotPublishedAsEmptyReport() {
        val html = """
            <html><body>
            <form name="gradeForm">
              <select name="htmlPageTopContainer_selectStep"><option value="591">2</option></select>
              <div id="Grades"></div>
              <input type="hidden" name="htmlPageTopContainer_status" value="">
            </form>
            <p>Result Not Published.</p>
            </body></html>
        """.trimIndent()

        val report = GradesParser.parseReport(html, "591", "Semester 2", 7L)
        assertNotNull(report)
        assertEquals(emptyList<GradeEntry>(), report!!.entries)
    }


    @Test
    fun parseReport_readsOfficialCgpaAndSgpaAndSkipsSummaryRow() {
        val html = """
            <html><body>
            <form name="gradeForm" method="POST">
              <p>Current CGPA : 8.75</p>
              <select name="htmlPageTopContainer_selectStep">
                <option value="590" SELECTED>1</option>
              </select>
              <div id="Grades">
                <table>
                  <tr>
                    <td>Sem</td><td>Course Code</td><td>Course Name</td>
                    <td>Academic Term Period</td><td>Type</td><td>Grade</td>
                  </tr>
                  <tr>
                    <td>1</td><td>26AIE101</td><td>Intro to AI</td>
                    <td>2026-2027</td><td>Theory</td><td>O</td>
                  </tr>
                  <tr>
                    <td></td><td></td><td></td><td></td><td>SGPA</td><td>8.42</td>
                  </tr>
                </table>
              </div>
              <input type="hidden" name="htmlPageTopContainer_status" value="Result Published.">
            </form>
            </body></html>
        """.trimIndent()

        val report = GradesParser.parseReport(html, "590", "Semester 1", 99L)!!
        assertEquals(1, report.entries.size)
        assertEquals("26AIE101", report.entries.single().courseCode)
        assertEquals(8.75, report.officialCgpa!!, 0.0001)
        assertEquals(8.42, report.officialSgpa!!, 0.0001)
    }

    @Test
    fun parseReport_treatsZeroCgpaAndBlankSgpaAsUnavailable() {
        val html = """
            <html><body>
            <form name="gradeForm" method="POST">
              <p>Current CGPA : 0.00</p>
              <select name="htmlPageTopContainer_selectStep">
                <option value="590" SELECTED>1</option>
              </select>
              <div id="Grades">
                <table>
                  <tr>
                    <td>Sem</td><td>Course Code</td><td>Course Name</td>
                    <td>Academic Term Period</td><td>Type</td><td>Grade</td>
                  </tr>
                  <tr>
                    <td>1</td><td>26AIE101</td><td>Intro to AI</td>
                    <td>2026-2027</td><td>Theory</td><td>A+</td>
                  </tr>
                  <tr>
                    <td></td><td></td><td></td><td></td><td>SGPA</td><td></td>
                  </tr>
                </table>
              </div>
              <input type="hidden" name="htmlPageTopContainer_status" value="Result Published.">
            </form>
            </body></html>
        """.trimIndent()

        val report = GradesParser.parseReport(html, "590", "Semester 1", 99L)!!
        assertNull(report.officialCgpa)
        assertNull(report.officialSgpa)
        assertEquals(1, report.entries.size)
    }

    @Test
    fun parseReport_publishedWithoutSummaryLeavesOfficialFieldsNull() {
        val report = GradesParser.parseReport(
            html = publishedHtml,
            semesterId = "590",
            semesterLabel = "Semester 1",
            fetchedAt = 1_700_000_000_000L,
        )!!
        assertNull(report.officialCgpa)
        assertNull(report.officialSgpa)
    }

    @Test
    fun parseReport_returnsNullWhenPortalMarkupChanges() {
        assertNull(
            GradesParser.parseReport(
                html = "<html><body>Maintenance</body></html>",
                semesterId = "590",
                semesterLabel = "Semester 1",
                fetchedAt = 1L,
            ),
        )
        assertNull(
            GradesParser.parseReport(
                html = """
                    <html><body>
                    <form name="gradeForm">
                      <select name="htmlPageTopContainer_selectStep">
                        <option value="590">1</option>
                      </select>
                      <div id="Grades"><table><tr><td>Something else</td></tr></table></div>
                      <input type="hidden" name="htmlPageTopContainer_status" value="Result Published.">
                    </form>
                    </body></html>
                """.trimIndent(),
                semesterId = "590",
                semesterLabel = "Semester 1",
                fetchedAt = 1L,
            ),
        )
    }
}
