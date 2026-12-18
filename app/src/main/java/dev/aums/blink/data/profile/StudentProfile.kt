package dev.aums.blink.data.profile

/**
 * Student identity shown in Settings, read from the portal's attendance page.
 * Cached per account alongside attendance so Settings works offline too.
 */
data class StudentProfile(
    val name: String,
    val rollNumber: String,
    val programBranch: String = "",
)
