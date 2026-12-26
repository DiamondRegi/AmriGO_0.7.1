package dev.aums.blink.data.sites

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** A run of assignment instruction text: plain text or a detected web link. */
sealed interface InstructionSegment {
    data class PlainText(val text: String) : InstructionSegment
    data class WebLink(val text: String, val url: String) : InstructionSegment
}

/**
 * Finds web links written as plain text inside assignment instructions (for
 * example `https://forms.gle/...`, `http://...`, or `www.example.com`) so the
 * UI can render them as clickable links instead of plain text.
 *
 * Only http(s) URLs and `www.` links are recognized; other schemes such as
 * `javascript:` or `mailto:` stay plain text. Trailing sentence punctuation
 * and unmatched closing brackets are left out of the link. `www.` links are
 * normalised to `https://` when opened.
 */
object InstructionLinkDetector {
    private val urlCandidate = Regex(
        """(?i)(?<![\p{L}\p{N}_@])(?:https?://|www\.)[^\s<>"'`]+""",
    )
    private val trailingPunctuation = setOf(
        '.', ',', ';', ':', '!', '?', '\'', '"', '*', '_',
    )

    fun split(text: String): List<InstructionSegment> {
        if (text.isEmpty()) return emptyList()
        val segments = mutableListOf<InstructionSegment>()
        var cursor = 0
        for (match in urlCandidate.findAll(text)) {
            val start = match.range.first
            if (start < cursor) continue
            val trimmed = trimTrailingPunctuation(match.value)
            val url = linkUrlFor(trimmed) ?: continue
            if (start > cursor) {
                segments += InstructionSegment.PlainText(text.substring(cursor, start))
            }
            segments += InstructionSegment.WebLink(text = trimmed, url = url)
            cursor = start + trimmed.length
        }
        if (cursor < text.length) {
            segments += InstructionSegment.PlainText(text.substring(cursor))
        }
        return segments
    }

    private fun linkUrlFor(candidate: String): String? {
        if (candidate.isEmpty()) return null
        val withScheme = if (candidate.startsWith("www.", ignoreCase = true)) {
            "https://$candidate"
        } else {
            candidate
        }
        val parsed = withScheme.toHttpUrlOrNull() ?: return null
        if (parsed.host.isBlank() || !parsed.host.contains('.')) return null
        return withScheme
    }

    private fun trimTrailingPunctuation(candidate: String): String {
        var end = candidate.length
        while (end > 0) {
            val ch = candidate[end - 1]
            val drop = when {
                ch in trailingPunctuation -> true
                ch == ')' -> countBefore(candidate, end, ')') > countBefore(candidate, end, '(')
                ch == ']' -> countBefore(candidate, end, ']') > countBefore(candidate, end, '[')
                ch == '}' -> countBefore(candidate, end, '}') > countBefore(candidate, end, '{')
                else -> false
            }
            if (!drop) break
            end--
        }
        return candidate.substring(0, end)
    }

    private fun countBefore(text: String, end: Int, target: Char): Int {
        var count = 0
        for (index in 0 until end) {
            if (text[index] == target) count++
        }
        return count
    }
}
