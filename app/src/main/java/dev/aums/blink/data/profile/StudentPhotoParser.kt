package dev.aums.blink.data.profile

/**
 * Result of reading the student-photo wiring from the portal home page.
 *
 * AUMS embeds a small `viewStudentPhoto()` script in the dashboard with a
 * per-person token (`myVar`) and a `photoVar` flag. When `photoVar` is `Y`
 * the header image is pointed at the FileUploadServlet photo action.
 */
sealed interface StudentPhotoPage {
    data class Available(val personId: String) : StudentPhotoPage
    data object NoPhoto : StudentPhotoPage
    data object Unavailable : StudentPhotoPage
}

object StudentPhotoParser {

    private const val ANCHOR = "viewStudentPhoto"
    private const val WINDOW = 1500

    private val photoFlag = Regex("""photoVar\s*=\s*["']([^"']*)["']""")
    private val personToken = Regex("""myVar\s*=\s*["']([^"']+)["']""")

    fun parse(html: String): StudentPhotoPage {
        val anchor = html.indexOf(ANCHOR)
        if (anchor < 0) return StudentPhotoPage.Unavailable
        val window = html.substring(anchor, minOf(html.length, anchor + WINDOW))

        val flag = photoFlag.find(window)?.groupValues?.getOrNull(1)
        val token = personToken.find(window)?.groupValues?.getOrNull(1)?.trim()

        return when {
            flag.equals("Y", ignoreCase = true) && !token.isNullOrEmpty() ->
                StudentPhotoPage.Available(token)

            flag != null && !flag.equals("Y", ignoreCase = true) -> StudentPhotoPage.NoPhoto
            else -> StudentPhotoPage.Unavailable
        }
    }
}
