package dev.aums.blink.data.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class StudentPhotoParserTest {

    @Test
    fun `parses person token when photo is available`() {
        val html = """
            <html><body>
              <img src="/images/abs.jpg" name="studimage" id="viewphoto">
              <script>
                function viewStudentPhoto() {
                  var myVar = "ABC123DEF456"
                  var photoVar = "Y"
                  if(photoVar=="Y") {
                    document.getElementById("viewphoto").src =
                      "../../FileUploadServlet?action=UMS-SRMHR_SHOW_PERSON_PHOTO&personId="+myVar;
                  }
                }
              </script>
            </body></html>
        """.trimIndent()

        assertEquals(
            StudentPhotoPage.Available("ABC123DEF456"),
            StudentPhotoParser.parse(html),
        )
    }

    @Test
    fun `reports no photo when portal flag is not Y`() {
        val html = """
            <script>
              function viewStudentPhoto() {
                var myVar = "ABC123DEF456"
                var photoVar = "N"
                document.getElementById("viewphoto").visible=false;
              }
            </script>
        """.trimIndent()

        assertEquals(StudentPhotoPage.NoPhoto, StudentPhotoParser.parse(html))
    }

    @Test
    fun `unavailable when dashboard markup lacks the photo script`() {
        val html = "<html><body><img src=\"/images/user_icon.jpg\"></body></html>"

        assertEquals(StudentPhotoPage.Unavailable, StudentPhotoParser.parse(html))
    }

    @Test
    fun `unavailable when photo is flagged but token is missing`() {
        val html = """
            <script>
              function viewStudentPhoto() {
                var photoVar = "Y"
              }
            </script>
        """.trimIndent()

        assertEquals(StudentPhotoPage.Unavailable, StudentPhotoParser.parse(html))
    }
}
