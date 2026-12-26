package dev.aums.blink.data.sites

import java.util.Locale

/**
 * Pure rules for the extra information shown on each course card in the Sites
 * list: whether the course has an incomplete assignment (yellow dot) and the
 * human-readable course name looked up from the Attendance/Grades caches.
 */
object SiteListInfo {

    /**
     * An assignment counts as incomplete until the portal reports it as
     * submitted: "Not Started", "Draft - In progress", "Returned", etc. A blank
     * status is treated as unknown and never lights the indicator.
     */
    fun isIncomplete(status: String): Boolean {
        val trimmed = status.trim()
        return trimmed.isNotEmpty() && !trimmed.startsWith("Submitted", ignoreCase = true)
    }

    /** Site ids that contain at least one assignment that is not yet submitted. */
    fun incompleteSiteIds(assignments: List<Pair<String, String>>): Set<String> =
        assignments.asSequence()
            .filter { (siteId, status) -> siteId.isNotBlank() && isIncomplete(status) }
            .map { (siteId, _) -> siteId }
            .toSet()

    fun normalizeCourseCode(code: String): String = code.trim().uppercase(Locale.ROOT)

    /**
     * Builds a course-code -> course-name lookup from cached Attendance
     * (preferred, as it holds the current semester) and Grades rows.
     */
    fun mergeCourseNames(
        attendance: List<Pair<String, String>>,
        grades: List<Pair<String, String>>,
    ): Map<String, String> {
        val names = linkedMapOf<String, String>()
        for ((code, name) in grades) {
            val key = normalizeCourseCode(code)
            val clean = name.trim()
            if (key.isEmpty() || clean.isEmpty()) continue
            names.putIfAbsent(key, clean)
        }
        for ((code, name) in attendance) {
            val key = normalizeCourseCode(code)
            val clean = name.trim()
            if (key.isEmpty() || clean.isEmpty()) continue
            names[key] = clean
        }
        return names
    }

    /**
     * Name for a site's course code, or null when it is unknown or identical to
     * the code itself (nothing useful to show under the code).
     */
    fun courseNameFor(code: String?, names: Map<String, String>): String? {
        val trimmedCode = code?.trim().orEmpty()
        if (trimmedCode.isEmpty()) return null
        val name = names[normalizeCourseCode(trimmedCode)]?.trim().orEmpty()
        if (name.isEmpty() || name.equals(trimmedCode, ignoreCase = true)) return null
        return name
    }
}
