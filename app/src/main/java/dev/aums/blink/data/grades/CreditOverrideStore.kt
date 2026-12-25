package dev.aums.blink.data.grades

import android.content.Context
import java.util.Locale

/**
 * Per-account, per-semester, per-course credit overrides for the weighted SGPA
 * estimate, stored in private SharedPreferences. Catalog defaults and unknown
 * courses' 3-credit assumption need no entry; removing an override restores
 * the catalog/assumed value.
 */
class CreditOverrideStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getOverrides(accountKey: String, semesterId: String): Map<String, Int> {
        val prefix = prefixFor(accountKey, semesterId)
        return prefs.all.entries.mapNotNull { (key, value) ->
            if (!key.startsWith(prefix)) return@mapNotNull null
            val code = key.substring(prefix.length)
            val credits = (value as? Int) ?: return@mapNotNull null
            if (code.isEmpty()) return@mapNotNull null
            code to credits.coerceIn(
                GradeCalculator.MIN_OVERRIDE_CREDITS,
                GradeCalculator.MAX_OVERRIDE_CREDITS,
            )
        }.toMap()
    }

    /**
     * Stores [credits] for [code], or clears it when null or when it equals a
     * known catalog credit. Unknown codes keep an explicit entry even at 3 so
     * the student's confirmation clears the assumed-credit prompt.
     */
    fun setOverride(
        accountKey: String,
        semesterId: String,
        code: String,
        credits: Int?,
    ) {
        val normalized = CurriculumCredits.normalizeCode(code)
        if (normalized.isEmpty()) return
        val key = keyFor(accountKey, semesterId, normalized)
        val catalog = CurriculumCredits.creditFor(normalized)
        val editor = prefs.edit()
        if (credits == null || (catalog != null && credits == catalog)) {
            editor.remove(key)
        } else {
            editor.putInt(
                key,
                credits.coerceIn(
                    GradeCalculator.MIN_OVERRIDE_CREDITS,
                    GradeCalculator.MAX_OVERRIDE_CREDITS,
                ),
            )
        }
        editor.apply()
    }

    fun clearOverrides(accountKey: String, semesterId: String) {
        val prefix = prefixFor(accountKey, semesterId)
        val editor = prefs.edit()
        prefs.all.keys
            .filter { key -> key.startsWith(prefix) }
            .forEach { key -> editor.remove(key) }
        editor.apply()
    }

    internal fun keyFor(
        accountKey: String,
        semesterId: String,
        code: String,
    ): String = prefixFor(accountKey, semesterId) + CurriculumCredits.normalizeCode(code)

    internal fun prefixFor(accountKey: String, semesterId: String): String {
        val account = accountKey.trim().lowercase(Locale.US)
        return "$account|${semesterId.trim()}|"
    }

    private companion object {
        const val PREFS_NAME = "credit_overrides"
    }
}
