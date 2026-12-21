package dev.aums.blink.data.profile

import java.util.Locale

/**
 * Formats the portal's "Academic Program & Branch" value for display.
 *
 * The portal packs the programme, admission year, and branch into one string
 * such as `B-Tech2026 AIE`. On screen we drop the year, normalise the
 * programme name (`B.Tech`), and split the remaining parts with a middle dot:
 * `B.Tech · AIE`.
 */
object ProgramBranchFormatter {

    private val yearRegex = Regex("""(?:19|20)\d{2}""")
    private val separatorRegex = Regex("""[\s·]+""")

    private val programmePatterns = listOf(
        Regex("""(?i)\bb[\s.-]?tech\b""") to "B.Tech",
        Regex("""(?i)\bm[\s.-]?tech\b""") to "M.Tech",
        Regex("""(?i)\bb[\s.-]?sc\b""") to "B.Sc",
        Regex("""(?i)\bm[\s.-]?sc\b""") to "M.Sc",
        Regex("""(?i)\bb[\s.-]?com\b""") to "B.Com",
        Regex("""(?i)\bm[\s.-]?com\b""") to "M.Com",
        Regex("""(?i)\bb[\s.-]?ca\b""") to "BCA",
        Regex("""(?i)\bm[\s.-]?ca\b""") to "MCA",
        Regex("""(?i)\bb[\s.-]?ba\b""") to "BBA",
        Regex("""(?i)\bm[\s.-]?ba\b""") to "MBA",
        Regex("""(?i)\bb[\s.-]?ed\b""") to "B.Ed",
    )

    fun format(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        var text = yearRegex.replace(trimmed, " ")
        programmePatterns.forEach { (pattern, replacement) ->
            text = pattern.replace(text, replacement)
        }
        val tokens = text
            .split(separatorRegex)
            .map { token -> token.trim().trim('.', '-', ',') }
            .filter { token -> token.isNotEmpty() }
            .map { token -> token.replaceFirstChar { it.uppercase(Locale.US) } }
        return tokens.distinct().joinToString(" · ")
    }
}
