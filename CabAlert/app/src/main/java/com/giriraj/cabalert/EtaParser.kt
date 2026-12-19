package com.giriraj.cabalert

/**
 * Extracts a likely cab-arrival ETA from visible employee-app text.
 * Generic durations are accepted only when a transport term is close to the ETA phrase.
 */
object EtaParser {
    private val patterns = listOf(
        Regex("""\\b(?:cab|vehicle|driver|pickup)?\\s*(?:arriving|arrives|reaching|reaches)\\s+in\\s+(\\d{1,2})\\s*(?:mins?|minutes?)\\b""", RegexOption.IGNORE_CASE),
        Regex("""\\beta\\s*[:：-]?\\s*(\\d{1,2})\\s*(?:mins?|minutes?)\\b""", RegexOption.IGNORE_CASE),
        Regex("""\\b(?:cab|vehicle|driver|pickup|arrival|approach|eta)\\b[\\s\\S]{0,60}\\b(\\d{1,2})\\s*(?:mins?|minutes?)\\s*(?:away|remaining)\\b""", RegexOption.IGNORE_CASE),
        Regex("""\\b(?:cab|vehicle|driver|pickup|arrival|approach|eta)\\b[\\s\\S]{0,60}\\bin\\s+(\\d{1,2})\\s*(?:mins?|minutes?)\\b""", RegexOption.IGNORE_CASE)
    )

    fun findMinutes(screenText: String?): Int? {
        val text = screenText?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
        if (text.isEmpty()) return null
        for (pattern in patterns) {
            val match = pattern.find(text) ?: continue
            val minutes = match.groupValues.getOrNull(1)?.toIntOrNull() ?: continue
            if (minutes in 0..180) return minutes
        }
        return null
    }
}
