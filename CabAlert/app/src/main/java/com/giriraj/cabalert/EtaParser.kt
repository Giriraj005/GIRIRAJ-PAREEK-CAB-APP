package com.giriraj.cabalert

/**
 * Extracts a likely cab-arrival ETA from visible employee-app text.
 * Generic duration phrases are accepted only when transport/arrival context exists.
 */
object EtaParser {
    private val patterns = listOf(
        Regex("""\b(?:cab|vehicle|driver|pickup)?\s*(?:arriving|arrives|reaching|reaches)\s+in\s+(\d{1,2})\s*(?:mins?|minutes?)\b""", RegexOption.IGNORE_CASE),
        Regex("""\beta\s*[:：-]?\s*(\d{1,2})\s*(?:mins?|minutes?)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(\d{1,2})\s*(?:mins?|minutes?)\s*(?:away|remaining)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bin\s+(\d{1,2})\s*(?:mins?|minutes?)\b""", RegexOption.IGNORE_CASE)
    )

    private val arrivalContext = listOf("eta", "cab", "vehicle", "driver", "pickup", "arriv", "approach")

    fun findMinutes(screenText: String?): Int? {
        val text = screenText?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
        if (text.isEmpty()) return null
        val hasArrivalContext = arrivalContext.any(text::contains)
        for ((index, pattern) in patterns.withIndex()) {
            if (index >= 2 && !hasArrivalContext) continue
            val match = pattern.find(text) ?: continue
            val minutes = match.groupValues.getOrNull(1)?.toIntOrNull() ?: continue
            if (minutes in 0..180) return minutes
        }
        return null
    }
}
