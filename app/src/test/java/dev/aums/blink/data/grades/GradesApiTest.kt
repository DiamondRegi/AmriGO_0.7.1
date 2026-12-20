package dev.aums.blink.data.grades

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GradesApiTest {

    private val publishedHtml = """
        <html><body>
        <form name="gradeForm">
          <select name="htmlPageTopContainer_selectStep">
            <option value="590" selected>1</option>
          </select>
          <div id="Grades">
            <table>
              <tr>
                <td>Sem</td><td>Course Code</td><td>Course Name</td>
                <td>Academic Term Period</td><td>Type</td><td>Grade</td>
              </tr>
              <tr>
                <td>1</td><td>26AIE113</td><td>Artificial Intelligence</td>
                <td>2026-2027</td><td>Theory</td><td>A+</td>
              </tr>
            </table>
          </div>
          <input type="hidden" name="htmlPageTopContainer_status" value="Result Published.">
        </form>
        </body></html>
    """.trimIndent()

    @Test
    fun fetchReport_getsInitPageBeforePostingSemester() = runBlocking {
        val methods = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                methods += "${request.method} ${request.url.encodedPath}"
                val html = if (request.method == "GET") {
                    "<html><body>View Grades</body></html>"
                } else {
                    publishedHtml
                }
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(html.toResponseBody("text/html".toMediaType()))
                    .build()
            }
            .build()

        val result = GradesApi(httpClientProvider = { client })
            .fetchReport(semesterId = "590", semesterLabel = "Semester 1")

        assertTrue(result is GradesApiResult.Success)
        val report = (result as GradesApiResult.Success).value
        assertEquals(1, report.entries.size)
        assertEquals("A+", report.entries.single().grade)
        assertEquals(
            listOf(
                "GET ${GradesEndpoints.pageUrl.encodedPath}",
                "POST ${GradesEndpoints.pageUrl.encodedPath}",
            ),
            methods,
        )
    }

    @Test
    fun fetchReport_mapsPortalErrorPageToUnknown() = runBlocking {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                val responseRequest = if (request.method == "POST") {
                    request.newBuilder()
                        .url(
                            request.url.newBuilder()
                                .encodedPath("/aums/Jsp/Core_Common/ErrorPageDisplay.jsp")
                                .build(),
                        )
                        .build()
                } else {
                    request
                }
                Response.Builder()
                    .request(responseRequest)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        "<html><body><b>Specified row (-1) is out of range.</b></body></html>"
                            .toResponseBody("text/html".toMediaType()),
                    )
                    .build()
            }
            .build()

        val result = GradesApi(httpClientProvider = { client })
            .fetchReport(semesterId = "590", semesterLabel = "Semester 1")

        assertTrue(result is GradesApiResult.Failure)
        assertEquals(GradesError.UNKNOWN, (result as GradesApiResult.Failure).error)
    }
}
