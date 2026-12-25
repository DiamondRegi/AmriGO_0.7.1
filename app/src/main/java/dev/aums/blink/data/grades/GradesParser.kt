package dev.aums.blink.data.grades

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * HTML parsing for the legacy AUMS View Grades page.
 *
 * The grade table lives inside `<div id="Grades">` and carries one row per
 * course with columns Sem | Course Code | Course Name | Academic Term Period |
 * Type | Grade. Portal layout tables wrap this content, so parsing looks for
 * the leaf header row and the rows belonging to its own table.
 */
object GradesParser {

    private val whitespace = Regex("\\s+")

    fun parseReport(
        html: String,
        semesterId: String,
        semesterLabel: String,
        fetchedAt: Long,
    ): GradesReport? {
        val document = Jsoup.parse(html)
        val gradesContainer = document.selectFirst("#Grades")
        val isGradesPage = gradesContainer != null ||
            document.selectFirst("form[name=gradeForm]") != null ||
            document.selectFirst("select[name=htmlPageTopContainer_selectStep]") != null
        if (!isGradesPage) return null

        val status = normalize(
            document.selectFirst("input[name=htmlPageTopContainer_status]")
                ?.attr("value")
                .orEmpty(),
        )
        val pageSaysNoData = isNoDataStatus(status) ||
            normalize(document.body()?.text().orEmpty()).contains("result not published", ignoreCase = true)

        val container = gradesContainer
        val officialCgpa = parseOfficialCgpa(document)
        if (container == null) {
            return if (pageSaysNoData) {
                emptyReport(
                    semesterId = semesterId,
                    semesterLabel = semesterLabel,
                    status = status,
                    fetchedAt = fetchedAt,
                    officialCgpa = officialCgpa,
                )
            } else {
                null
            }
        }

        val headerRow = container.select("tr").firstOrNull { row ->
            row.selectFirst("table") == null && headerFor(cellsOf(row)) != null
        }
        if (headerRow == null) {
            val containerSaysNoData = isNoDataText(container.text())
            return if (pageSaysNoData || containerSaysNoData) {
                emptyReport(
                    semesterId = semesterId,
                    semesterLabel = semesterLabel,
                    status = status,
                    fetchedAt = fetchedAt,
                    officialCgpa = officialCgpa,
                )
            } else {
                null
            }
        }

        val header = headerFor(cellsOf(headerRow)) ?: return null
        val table = headerRow.closest("table") ?: return null
        val tableRows = table.select("tr").filter { row -> row.closest("table") == table }
        val headerIndex = tableRows.indexOf(headerRow)

        val entries = mutableListOf<GradeEntry>()
        var officialSgpa: Double? = null
        for (row in tableRows.drop(headerIndex + 1)) {
            if (row.selectFirst("table") != null) continue
            val cells = cellsOf(row)
            if (cells.isEmpty()) continue

            val type = cells.getOrElse(header.type) { "" }
            if (type.trim().equals("SGPA", ignoreCase = true)) {
                val gradeCell = cells.getOrElse(header.grade) { "" }
                officialSgpa = parseNumber(gradeCell)
                    ?: cells.asSequence().mapNotNull(::parseNumber).firstOrNull()
                continue
            }

            val entry = GradeEntry(
                semester = cells.getOrElse(header.sem) { "" },
                courseCode = cells.getOrElse(header.code) { "" },
                courseName = cells.getOrElse(header.name) { "" },
                academicTermPeriod = cells.getOrElse(header.period) { "" },
                type = type,
                grade = cells.getOrElse(header.grade) { "" },
            )
            if (headerFor(cells) != null) continue
            if (entry.courseCode.isBlank() && entry.courseName.isBlank() && entry.grade.isBlank()) continue
            entries += entry
        }

        return GradesReport(
            semesterId = semesterId,
            semesterLabel = semesterLabel,
            status = status,
            entries = entries,
            fetchedAt = fetchedAt,
            officialCgpa = officialCgpa,
            officialSgpa = officialSgpa,
        )
    }

    private data class Header(
        val sem: Int,
        val code: Int,
        val name: Int,
        val period: Int,
        val type: Int,
        val grade: Int,
    )

    private fun headerFor(cells: List<String>): Header? {
        if (cells.size < 2) return null
        val lower = cells.map { cell -> cell.lowercase() }

        fun find(vararg terms: String): Int? {
            val exact = lower.indexOfFirst { cell -> terms.any { term -> cell == term } }
            if (exact >= 0) return exact
            return lower.indexOfFirst { cell ->
                cell.length <= 40 && terms.any { term -> cell.contains(term) }
            }.takeIf { it >= 0 }
        }

        val grade = find("grade") ?: return null
        val code = find("course code") ?: return null
        val name = find("course name") ?: return null
        val period = find("academic term period", "academic period") ?: return null
        val type = find("type") ?: return null
        val sem = find("sem", "semester") ?: return null

        return Header(
            sem = sem,
            code = code,
            name = name,
            period = period,
            type = type,
            grade = grade,
        )
    }

    private fun emptyReport(
        semesterId: String,
        semesterLabel: String,
        status: String,
        fetchedAt: Long,
        officialCgpa: Double?,
    ): GradesReport = GradesReport(
        semesterId = semesterId,
        semesterLabel = semesterLabel,
        status = status,
        entries = emptyList(),
        fetchedAt = fetchedAt,
        officialCgpa = officialCgpa,
    )

    private val numberPattern = Regex("""^\d+(?:\.\d+)?$|^\.\d+$""")

    private fun parseNumber(raw: String): Double? {
        val value = raw.trim()
        if (value.isEmpty() || !numberPattern.matches(value)) return null
        return value.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    /** AUMS prints `Current CGPA : 9.14` (or `0.0` when unpublished). */
    private fun parseOfficialCgpa(document: Document): Double? {
        val text = normalize(document.body()?.text().orEmpty())
        val match = Regex("""Current\s+CGPA\s*:\s*([0-9]+(?:\.[0-9]+)?)""", RegexOption.IGNORE_CASE)
            .find(text)
            ?: return null
        val value = match.groupValues.getOrNull(1)?.toDoubleOrNull() ?: return null
        return value.takeIf { it > 0.0 && it.isFinite() }
    }

    private fun isNoDataStatus(status: String): Boolean {
        val lower = status.lowercase()
        return lower.contains("not published") ||
            lower.contains("no record") ||
            lower.contains("no data") ||
            lower.contains("not found")
    }

    private fun isNoDataText(text: String): Boolean {
        val lower = normalize(text).lowercase()
        return lower.contains("result not published") ||
            lower.contains("no records found") ||
            lower.contains("no data found") ||
            lower.contains("no grades")
    }

    private fun cellsOf(row: Element): List<String> =
        row.children()
            .filter { child -> child.tagName() == "td" || child.tagName() == "th" }
            .map { child -> normalize(child.text()) }

    private fun normalize(raw: String): String =
        raw.replace('\u00A0', ' ')
            .replace(whitespace, " ")
            .trim()
}
