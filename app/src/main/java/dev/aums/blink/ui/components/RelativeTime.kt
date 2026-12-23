package dev.aums.blink.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Relative "Updated …" labels shared by Home and Attendance so both screens
 * describe freshness the same way ("Updated just now", "Updated 2 min ago").
 */
object RelativeTime {

    private const val PATTERN_DAY = "d MMM"

    fun updatedLabel(now: Long, timestamp: Long): String =
        "Updated ${elapsedLabel(now, timestamp)}"

    /** Bare relative label ("2 days ago") for feed summaries. */
    fun elapsedLabel(now: Long, timestamp: Long): String {
        val diff = (now - timestamp).coerceAtLeast(0)
        val minutes = diff / 60_000
        return when {
            minutes < 1 -> "just now"
            minutes < 60 -> "$minutes min ago"
            minutes < 24 * 60 -> {
                val hours = minutes / 60
                "$hours ${if (hours == 1L) "hr" else "hrs"} ago"
            }

            minutes < 7 * 24 * 60 -> {
                val days = minutes / (24 * 60)
                "$days ${if (days == 1L) "day" else "days"} ago"
            }

            else -> SimpleDateFormat(PATTERN_DAY, Locale.US).format(Date(timestamp))
        }
    }
}
