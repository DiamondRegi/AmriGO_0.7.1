package dev.aums.blink.data.sites

/**
 * Resolves which site term (semester) is shown in the Sites list. Keeps the
 * student's selection while it still exists in the loaded terms and falls
 * back to the newest term (terms are ordered newest-first by [SiteTermOrder]).
 */
object SiteTermSelection {

    fun resolve(terms: List<SiteTerm>, selectedTitle: String?): String? =
        selectedTitle?.takeIf { title -> terms.any { it.title == title } }
            ?: terms.firstOrNull()?.title

    fun termContaining(terms: List<SiteTerm>, siteId: String): SiteTerm? =
        terms.firstOrNull { term -> term.sites.any { site -> site.id == siteId } }

    private const val MAX_SEMESTER = 12

    /**
     * Compact chip labels for the semester selector.
     *
     * When the current semester number is known (Attendance's latest published
     * label, e.g. "Semester 2"), terms are numbered relative to it by academic
     * year + odd/even position, so older years stay distinct:
     * "2026-2027 Even Semester" -> "Semester 2" for a Semester 2 student.
     * Terms that fall outside a valid semester range (or when the current
     * semester is unknown) fall back to a short year label such as
     * "2025-26 Even" instead of inventing a misleading number.
     */
    fun chipLabels(terms: List<SiteTerm>, currentSemesterLabel: String?): Map<String, String> {
        val currentNumber = parseSemesterNumber(currentSemesterLabel)
        if (currentNumber == null || currentNumber !in 1..MAX_SEMESTER) {
            return terms.associate { it.title to shortLabel(it.title) }
        }
        val wantedEven = currentNumber % 2 == 0
        val anchor = terms.firstOrNull { termParity(it.title) == wantedEven }
            ?: terms.firstOrNull()
        val anchorRank = anchor?.let { termRank(it.title) }
        return terms.associate { term ->
            val rank = termRank(term.title)
            val number = if (rank != null && anchorRank != null) {
                currentNumber - (anchorRank - rank)
            } else {
                null
            }
            term.title to if (number != null && number in 1..MAX_SEMESTER) {
                "Semester $number"
            } else {
                shortLabel(term.title)
            }
        }
    }

    fun parseSemesterNumber(label: String?): Int? =
        label?.let { Regex("""(\d+)""").find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }

    private fun termParity(title: String): Boolean? {
        val lower = title.lowercase()
        return when {
            lower.contains("even") -> true
            lower.contains("odd") -> false
            else -> null
        }
    }

    /** Chronological rank: within an academic year Odd precedes Even. */
    private fun termRank(title: String): Int? {
        val year = Regex("""(\d{4})""").find(title)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: return null
        val even = termParity(title) ?: return null
        return year * 2 + if (even) 1 else 0
    }

    private fun shortLabel(title: String): String {
        val years = Regex("""(\d{4})\s*[-–]\s*(\d{2,4})""").find(title)
        val lower = title.lowercase()
        val parity = when {
            lower.contains("even") -> "Even"
            lower.contains("odd") -> "Odd"
            lower.contains("summer") -> "Summer"
            else -> null
        }
        if (years == null || parity == null) return title
        val start = years.groupValues[1]
        val endRaw = years.groupValues[2]
        val end = if (endRaw.length == 2) endRaw else endRaw.takeLast(2)
        return "$start-$end $parity"
    }
}
