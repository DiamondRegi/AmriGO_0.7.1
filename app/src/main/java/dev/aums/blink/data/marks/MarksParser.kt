package dev.aums.blink.data.marks

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * HTML parsing for the legacy AUMS View Published Marks page.
 *
 * The portal renders the mark matrix inside layout tables, so rows containing
 * nested tables are ignored and only leaf rows with separate column cells are
 * treated as the header or an exam component. Parsing stays independent from
 * networking so every shape can be unit tested.
 */
object MarksParser {

    private val whitespace = Regex("\\s+")
    private val semesterText = Regex("semester|sem\\s*\\d", RegexOption.IGNORE_CASE)
    private val nonCourseHeaders = setOf("total", "grade", "result", "credits")

    fun parseSemesters(html: String): MarksSemesterPage? {
        val document = Jsoup.parse(html)
        val select = document.selectFirst("select[name=htmlPageTopContainer_selectStep]")
            ?: document.select("select[name*=selectStep], select[id*=selectStep]").firstOrNull()
            ?: document.select("select").firstOrNull { candidate ->
                candidate.select("option").any { option ->
                    semesterText.containsMatchIn(normalize(option.text()))
                }
            }
            ?: return null

        val options = select.select("option").mapNotNull { option ->
            val id = option.attr("value").trim()
            if (id.isEmpty() || id == "0") return@mapNotNull null
            MarksSemesterOption(id = id, label = semesterLabel(option.text(), id))
        }

        val selected = select.selectFirst("option[selected]")?.attr("value")?.trim()
            ?.takeIf { value -> value.isNotEmpty() && value != "0" }
            ?: document.selectFirst("input[name=htmlPageTopContainer_selectStep]")
                ?.attr("value")?.trim()
                ?.takeIf { value -> value.isNotEmpty() && value != "0" }

        return MarksSemesterPage(
            options = options,
            selectedId = selected?.takeIf { id -> options.any { it.id == id } },
        )
    }

    fun parseReport(
        html: String,
        semesterId: String,
        semesterLabel: String,
        fetchedAt: Long,
    ): MarksReport? {
        val document = Jsoup.parse(html)
        val allRows = document.select("tr")

        val headerRow = allRows.firstOrNull { row ->
            row.selectFirst("table") == null && headerFor(cellsOf(row)) != null
        } ?: run {
            if (!isNoDataPage(document)) return null
            return MarksReport(
                semesterId = semesterId,
                semesterLabel = semesterLabel,
                courses = emptyList(),
                components = emptyList(),
                fetchedAt = fetchedAt,
            )
        }

        val header = headerFor(cellsOf(headerRow)) ?: return null
        val table = headerRow.closest("table") ?: return null
        val tableRows = table.select("tr").filter { row -> row.closest("table") == table }
        val headerIndex = tableRows.indexOf(headerRow)
        val courseCodes = header.courseIndexes.map { index ->
            cellsOf(headerRow).getOrElse(index) { "" }
        }

        val components = mutableListOf<MarksComponent>()
        for (row in tableRows.drop(headerIndex + 1)) {
            if (row.selectFirst("table") != null) continue
            val cells = cellsOf(row)
            if (cells.size <= maxOf(header.exam, header.period, header.type)) continue
            if (headerFor(cells) != null) continue

            val examName = cells.getOrElse(header.exam) { "" }
            val academicPeriod = cells.getOrElse(header.period) { "" }
            val examType = cells.getOrElse(header.type) { "" }
            if (examName.isBlank() && academicPeriod.isBlank() && examType.isBlank()) continue
            if (examName.equals("Total", ignoreCase = true)) continue

            val values = header.courseIndexes.map { index ->
                parseCell(cells.getOrElse(index) { "" })
            }

            components += MarksComponent(
                examName = examName,
                academicPeriod = academicPeriod,
                examType = examType,
                cells = values,
            )
        }

        return MarksReport(
            semesterId = semesterId,
            semesterLabel = semesterLabel,
            courses = courseCodes.map { code -> MarksCourse(code = code) },
            components = components,
            fetchedAt = fetchedAt,
        )
    }

    private data class Header(
        val exam: Int,
        val period: Int,
        val type: Int,
        val courseIndexes: List<Int>,
    )

    private fun headerFor(cells: List<String>): Header? {
        if (cells.size < 4) return null
        val lower = cells.map { it.lowercase() }

        fun find(vararg terms: String): Int? {
            val exact = lower.indexOfFirst { cell -> terms.any { term -> cell == term } }
            if (exact >= 0) return exact
            return lower.indexOfFirst { cell ->
                cell.length <= 30 && terms.any { term -> cell.contains(term) }
            }.takeIf { it >= 0 }
        }

        val exam = find("exam name", "exam") ?: return null
        val period = find("academic period", "period") ?: return null
        val type = find("exam type") ?: return null
        if (setOf(exam, period, type).size != 3) return null

        val valueStart = maxOf(exam, period, type) + 1
        val courseIndexes = (valueStart until cells.size).filter { index ->
            val label = lower[index]
            label.isNotBlank() && label !in nonCourseHeaders
        }
        if (courseIndexes.isEmpty()) return null

        return Header(
            exam = exam,
            period = period,
            type = type,
            courseIndexes = courseIndexes,
        )
    }

    /**
     * Semesters without published marks return the page shell with an empty
     * marks table and a hidden status such as `Result Not Published.` (the
     * portal also uses wording like "No Records Found" in some pages). That is
     * a valid empty report, not a markup change.
     */
    private fun isNoDataPage(document: Document): Boolean {
        val status = document.selectFirst("input[name=htmlPageTopContainer_status]")
            ?.attr("value")
            .orEmpty()
        val statusLower = status.lowercase()
        if (statusLower.contains("not published") ||
            statusLower.contains("no record") ||
            statusLower.contains("no data") ||
            statusLower.contains("not found")
        ) {
            return true
        }

        val hasMarksSemesterSelect =
            document.selectFirst("select[name=htmlPageTopContainer_selectStep]") != null
        val marksContainer = document.selectFirst("#marks")
        if (hasMarksSemesterSelect && marksContainer != null && status.isNotBlank()) {
            return true
        }

        val pageText = normalize(document.body()?.text().orEmpty()).lowercase()
        return pageText.contains("result not published") ||
            pageText.contains("no records found") ||
            pageText.contains("no data found")
    }

    private fun parseCell(raw: String): MarkCell {
        val text = normalize(raw)
        if (text.isEmpty()) {
            return MarkCell(display = "", value = null, status = MarkCellStatus.EMPTY)
        }
        if (text.equals("NP", ignoreCase = true) ||
            text.contains("not published", ignoreCase = true)
        ) {
            return MarkCell(display = text, value = null, status = MarkCellStatus.NOT_PUBLISHED)
        }

        val numeric = text.replace(",", "")
            .replace("%", "")
            .trim()
            .toDoubleOrNull()
        return if (numeric != null) {
            MarkCell(display = text, value = numeric, status = MarkCellStatus.SCORE)
        } else {
            MarkCell(display = text, value = null, status = MarkCellStatus.OTHER)
        }
    }

    private fun cellsOf(row: Element): List<String> =
        row.children()
            .filter { child -> child.tagName() == "td" || child.tagName() == "th" }
            .map { child -> normalize(child.text()) }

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
