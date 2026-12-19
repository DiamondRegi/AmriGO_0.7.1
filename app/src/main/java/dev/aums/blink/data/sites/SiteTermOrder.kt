package dev.aums.blink.data.sites

/**
 * Orders site term groups newest-first, with the newer semester of an
 * academic year first: For example, "2026-2027 Even Semester" appears before
 * "2026-2027 Odd Semester", and 2026-2027 terms appear before 2025-2026 ones.
 * Unrecognised titles keep their existing relative order (the sort is stable).
 */
object SiteTermOrder {

    private val year = Regex("""(\d{4})""")
    private val semesterRank = mapOf(
        "summer" to 0,
        "even" to 1,
        "odd" to 2,
    )

    fun order(terms: List<SiteTerm>): List<SiteTerm> =
        terms.sortedWith(
            compareByDescending<SiteTerm> { term -> startYear(term.title) }
                .thenBy { term -> rank(term.title) },
        )

    private fun startYear(title: String): Int =
        year.find(title)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: Int.MIN_VALUE

    private fun rank(title: String): Int {
        val lower = title.lowercase()
        return semesterRank.entries.firstOrNull { (label, _) -> lower.contains(label) }?.value
            ?: Int.MAX_VALUE
    }
}
