package com.giriraj.cabalert

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Extracts a likely cab-arrival ETA from visible employee-app text.
 * Supports both relative durations and clock-style arrival times exposed by Routematic.
 */
object EtaParser {
    private val clockPattern = Regex(
        """\b(?:eta|arrival(?:\s+time)?|arriving|reaching|cab\s+(?:eta|arrival|arriving|arrives|reaches)|vehicle\s+(?:eta|arrival|arriving|arrives|reaches)|pickup\s+(?:eta|arrival))\b[\s\S]{0,25}?(\d{1,2}):(\d{2})\s*(am|pm)?\b""",
        RegexOption.IGNORE_CASE
    )

    private val patterns = listOf(
        Regex("""\b(?:cab|vehicle|driver|pickup)?\s*(?:arriving|arrives|reaching|reaches)\s+in\s+(\d{1,2})\s*(?:mins?|minutes?)\b""", RegexOption.IGNORE_CASE),
        Regex("""\beta\s*[:：-]?\s*(\d{1,2})\s*(?:mins?|minutes?)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:cab|vehicle|driver|pickup|arrival|approach|eta)\b[\s\S]{0,40}\b(\d{1,2})\s*(?:mins?|minutes?)\s*(?:away|remaining)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:cab|vehicle|driver|pickup|arrival|approach|eta)\b[\s\S]{0,40}\bin\s+(\d{1,2})\s*(?:mins?|minutes?)\b""", RegexOption.IGNORE_CASE)
    )

    fun findMinutes(
        screenText: String?,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int? {
        val text = screenText?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (text.isEmpty()) return null

        clockPattern.find(text)?.let { match ->
            val rawHour = match.groupValues[1].toIntOrNull() ?: return@let
            val minute = match.groupValues[2].toIntOrNull() ?: return@let
            val meridiem = match.groupValues[3].uppercase(Locale.ROOT)
            if (minute !in 0..59) return@let

            val hour = when (meridiem) {
                "AM" -> if (rawHour in 1..12) rawHour % 12 else return@let
                "PM" -> if (rawHour in 1..12) (rawHour % 12) + 12 else return@let
                else -> if (rawHour in 0..23) rawHour else return@let
            }
            val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalTime()
            val target = java.time.LocalTime.of(hour, minute)
            var minutesUntil = ChronoUnit.MINUTES.between(now, target)
            if (minutesUntil < -30) {
                // A clock ETA shortly after midnight belongs to the following day.
                if (minutesUntil <= -720) minutesUntil += 24 * 60 else return null
            }
            return minutesUntil.coerceIn(0, 180).toInt().takeIf { minutesUntil <= 180 }
        }

        for (pattern in patterns) {
            val match = pattern.find(text) ?: continue
            val minutes = match.groupValues.getOrNull(1)?.toIntOrNull() ?: continue
            if (minutes in 0..180) return minutes
        }
        return null
    }
}
