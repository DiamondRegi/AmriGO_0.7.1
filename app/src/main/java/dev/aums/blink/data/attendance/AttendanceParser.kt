package dev.aums.blink.data.attendance

import dev.aums.blink.data.profile.StudentProfile
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * HTML parsing for the legacy AUMS attendance page.
 *
 * The portal is undocumented JSP markup, so the parser keys off select names
 * and the documented summary-table column labels instead of brittle row
 * positions. It stays separate from networking so every shape can be tested.
 */
object AttendanceParser {

    private val whitespace = Regex("\\s+")
    private val semesterText = Regex("semester|sem\\s*\\d", RegexOption.IGNORE_CASE)

    fun parseSemesters(html: String): AttendanceSemesterPage? {
        val document = Jsoup.parse(html)
        val select = document.selectFirst("select[name=htmlPageTopContainer_selectSem]")
            ?: document.select("select[name*=selectSem], select[id*=selectSem]").firstOrNull()
            ?: document.select("select").firstOrNull { candidate ->
                candidate.select("option").any { option ->
                    semesterText.containsMatchIn(normalize(option.text()))
                }
            }
            ?: return null

        val options = select.select("option").mapNotNull { option ->
            val id = option.attr("value").trim()
            if (id.isEmpty() || id == "0") return@mapNotNull null
            AttendanceSemesterOption(id = id, label = semesterLabel(option.text(), id))
        }

        val selected = select.selectFirst("option[selected]")?.attr("value")?.trim()
            ?.takeIf { value -> value.isNotEmpty() && value != "0" }
            ?: document.selectFirst("input[name=htmlPageTopContainer_selectSem]")
                ?.attr("value")?.trim()
                ?.takeIf { value -> value.isNotEmpty() && value != "0" }

        return AttendanceSemesterPage(
            options = options,
            selectedId = selected?.takeIf { id -> options.any { it.id == id } },
        )
    }

    fun parseReport(
        html: String,
        semesterId: String,
        semesterLabel: String,
        fetchedAt: Long,
    ): AttendanceReport? {
        val document = Jsoup.parse(html)
        val allRows = document.select("tr")

        // Layout tables wrap the real summary table inside a single cell of an
        // outer row. Jsoup's text extraction on that cell concatenates every
        // header label, which used to look like a header row with one cell and
        // hide every course row. Only leaf rows (no nested table) with distinct
        // column cells can be the summary header or a course row.
        val headerRow = allRows.firstOrNull { row ->
            row.selectFirst("table") == null && columnsFor(cellsOf(row)) != null
        } ?: return null

        val columns = columnsFor(cellsOf(headerRow)) ?: return null
        val table = headerRow.closest("table") ?: return null
        val tableRows = table.select("tr").filter { row -> row.closest("table") == table }
        val headerIndex = tableRows.indexOf(headerRow)

        val courses = mutableListOf<AttendanceCourse>()
        for (row in tableRows.drop(headerIndex + 1)) {
            if (row.selectFirst("table") != null) continue
            val cells = cellsOf(row)
            if (cells.isEmpty() || columnsFor(cells) != null) continue
            if (isTotalRow(cells)) continue

            val code = cells.getOrElse(columns.code) { "" }
            val name = cells.getOrElse(columns.name) { "" }
            if (code.isBlank() && name.isBlank()) continue

            val held = parseNumber(cells.getOrElse(columns.held) { "" })
            val attended = parseNumber(cells.getOrElse(columns.attended) { "" })
            val percentage = columns.percentage
                ?.let { cells.getOrNull(it) }
                ?.let(::parseNumber)
                ?: if (held != null && held > 0.0 && attended != null) {
                    (attended / held) * 100.0
                } else {
                    null
                }

            courses += AttendanceCourse(
                code = code,
                name = name,
                type = columns.type?.let { cells.getOrNull(it) }.orEmpty(),
                academicPeriod = columns.period?.let { cells.getOrNull(it) }.orEmpty(),
                examType = columns.examType?.let { cells.getOrNull(it) }.orEmpty(),
                classesHeld = held,
                classesAttended = attended,
                percentage = percentage,
            )
        }

        return AttendanceReport(
            semesterId = semesterId,
            semesterLabel = semesterLabel,
            courses = courses,
            overallPercentage = weightedOverallPercentage(courses),
            fetchedAt = fetchedAt,
            studentProfile = parseStudentProfile(document),
        )
    }

    /**
     * Reads the student identity header (`Roll No:`, `Name:`, `Academic
     * Program & Branch:`) from the attendance summary page. The portal wraps
     * this row in layout tables and separates each label and value into
     * sibling cells, so only leaf rows with normalized labels are used.
     */
    fun parseStudentProfile(html: String): StudentProfile? =
        parseStudentProfile(Jsoup.parse(html))

    private fun parseStudentProfile(document: Document): StudentProfile? {
        for (row in document.select("tr")) {
            if (row.selectFirst("table") != null) continue
            val cells = cellsOf(row)
            if (cells.size < 2) continue

            var rollNumber: String? = null
            var name: String? = null
            var programBranch: String? = null
            var index = 0
            while (index < cells.size) {
                val label = cells[index].trimEnd(':').trim().lowercase()
                val value = cells.getOrNull(index + 1)?.takeIf { it.isNotBlank() }
                when {
                    label.startsWith("roll no") && value != null -> {
                        rollNumber = value
                        index += 2
                    }

                    label == "name" && value != null -> {
                        name = value
                        index += 2
                    }

                    label.startsWith("academic program") && value != null -> {
                        programBranch = value
                        index += 2
                    }

                    else -> index += 1
                }
            }

            if (!name.isNullOrBlank() && !rollNumber.isNullOrBlank()) {
                return StudentProfile(
                    name = name,
                    rollNumber = rollNumber,
                    programBranch = programBranch.orEmpty(),
                )
            }
        }
        return null
    }

    private data class Columns(
        val code: Int,
        val name: Int,
        val type: Int?,
        val period: Int?,
        val examType: Int?,
        val held: Int,
        val attended: Int,
        val percentage: Int?,
    )

    private fun columnsFor(cells: List<String>): Columns? {
        if (cells.size < 4) return null
        val lower = cells.map { it.lowercase() }

        fun find(vararg terms: String): Int? {
            val exact = lower.indexOfFirst { cell -> terms.any { term -> cell == term } }
            if (exact >= 0) return exact
            return lower.indexOfFirst { cell ->
                // Guard against a layout cell whose concatenated text happens
                // to contain several column labels.
                cell.length <= 30 && terms.any { term -> cell.contains(term) }
            }.takeIf { it >= 0 }
        }

        val code = find("course code", "course  code", "code")
        val name = find("course name", "course")
        val held = find(
            "no of classes",
            "no. of classes",
            "no. of class",
            "classes held",
            "total classes",
            "hours",
        )
        val attended = find("class attended", "classes attended", "attended")
        if (code == null || name == null || held == null || attended == null) return null
        if (setOf(code, name, held, attended).size != 4) return null

        val percentage = find("percentage", "%")
        val examType = find("exam type")
        val type = lower.indexOfFirst { cell ->
            cell == "type" ||
                (cell.length <= 30 && cell.contains("type") && !cell.contains("exam"))
        }.takeIf { it >= 0 }
        val period = find("academic period", "period")

        return Columns(
            code = code,
            name = name,
            type = type,
            period = period,
            examType = examType,
            held = held,
            attended = attended,
            percentage = percentage,
        )
    }

    private fun cellsOf(row: Element): List<String> =
        row.children()
            .filter { child -> child.tagName() == "td" || child.tagName() == "th" }
            .map { child -> normalize(child.text()) }

    private fun isTotalRow(cells: List<String>): Boolean =
        cells.any { cell -> cell.equals("Total", ignoreCase = true) }

    private fun parseNumber(raw: String): Double? {
        val cleaned = raw.replace(",", "")
            .replace("%", "")
            .trim()
        if (cleaned.isEmpty() || cleaned == "-" || cleaned == "--" || cleaned.equals("NP", true)) {
            return null
        }
        return cleaned.toDoubleOrNull()
    }

    private fun normalize(raw: String): String =
        raw.replace('\u00A0', ' ')
            .replace(whitespace, " ")
            .trim()

    private fun semesterLabel(raw: String, id: String): String {
        val label = normalize(raw)
        return when {
            label.isEmpty() -> "Semester $id"
            label.all(Char::isDigit) -> "Semester $label"
            else -> label
        }
    }
}
