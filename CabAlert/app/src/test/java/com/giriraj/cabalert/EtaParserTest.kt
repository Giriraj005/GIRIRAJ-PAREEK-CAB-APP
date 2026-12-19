package com.giriraj.cabalert

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.Instant

class EtaParserTest {
    private val utc = ZoneId.of("UTC")
    private fun at(value: String) = Instant.parse(value).toEpochMilli()

    @Test fun parsesCabArrivingPhrase() {
        assertEquals(5, EtaParser.findMinutes("Your cab is arriving in 5 minutes"))
    }

    @Test fun parsesExplicitEtaLabel() {
        assertEquals(4, EtaParser.findMinutes("ETA: 4 mins"))
    }

    @Test fun parsesAwayPhraseWithTransportContext() {
        assertEquals(5, EtaParser.findMinutes("Vehicle 5 minutes away"))
    }

    @Test fun parsesClockEtaInTwelveHourFormat() {
        assertEquals(10, EtaParser.findMinutes("Cab ETA 8:30 AM", at("2026-12-20T08:20:00Z"), utc))
    }

    @Test fun parsesClockEtaInTwentyFourHourFormat() {
        assertEquals(10, EtaParser.findMinutes("ETA: 08:30", at("2026-12-20T08:20:00Z"), utc))
    }

    @Test fun parsesAfternoonClockEta() {
        assertEquals(20, EtaParser.findMinutes("Vehicle arrival 8:15 PM", at("2026-12-20T19:55:00Z"), utc))
    }

    @Test fun parsesNoonCorrectly() {
        assertEquals(10, EtaParser.findMinutes("Cab ETA 12:00 PM", at("2026-12-20T11:50:00Z"), utc))
    }

    @Test fun parsesClockEtaUsingSuppliedLocalTimeZone() {
        val india = ZoneId.of("Asia/Kolkata")
        assertEquals(10, EtaParser.findMinutes("Cab ETA 8:30 AM", at("2026-12-20T02:50:00Z"), india))
    }

    @Test fun ignoresInvalidClockValues() {
        assertNull(EtaParser.findMinutes("Cab ETA 25:70", at("2026-12-20T08:20:00Z"), utc))
    }

    @Test fun ignoresOldSameDayClockEta() {
        assertNull(EtaParser.findMinutes("Cab ETA 8:00 AM", at("2026-12-20T10:00:00Z"), utc))
    }

    @Test fun ignoresClockEtaBeyondThreeHours() {
        assertNull(EtaParser.findMinutes("Cab ETA 12:00 PM", at("2026-12-20T08:20:00Z"), utc))
    }


    @Test fun handlesMidnightRollover() {
        assertEquals(10, EtaParser.findMinutes("Cab ETA 12:05 AM", at("2026-12-20T23:55:00Z"), utc))
    }

    @Test fun treatsRecentlyPassedArrivalTimeAsDueNow() {
        assertEquals(0, EtaParser.findMinutes("Cab ETA 8:10 AM", at("2026-12-20T08:20:00Z"), utc))
    }

    @Test fun ignoresUnrelatedClockTime() {
        assertNull(EtaParser.findMinutes("Your shift starts at 8:30 AM", at("2026-12-20T08:20:00Z"), utc))
    }

    @Test fun ignoresScheduledPickupTimeWithoutArrivalMeaning() {
        assertNull(EtaParser.findMinutes("Pickup time: 08:30", at("2026-12-20T08:20:00Z"), utc))
    }

    @Test fun ignoresUnrelatedClockTimeNearCabAssignment() {
        assertNull(EtaParser.findMinutes("Cab assigned to route. Shift starts at 8:30 AM", at("2026-12-20T08:20:00Z"), utc))
    }

    @Test fun parsesExplicitPickupEta() {
        assertEquals(10, EtaParser.findMinutes("Pickup ETA: 08:30", at("2026-12-20T08:20:00Z"), utc))
    }


    @Test fun parsesGenericInPhraseOnlyWithArrivalContext() {
        assertEquals(10, EtaParser.findMinutes("Pickup expected in 10 minutes"))
        assertNull(EtaParser.findMinutes("Your shift starts in 10 minutes"))
    }

    @Test fun ignoresUnrelatedDuration() {
        assertNull(EtaParser.findMinutes("Break ends in 5 minutes"))
    }

    @Test fun parsesOneMinuteArrival() {
        assertEquals(1, EtaParser.findMinutes("Cab arrives in 1 min"))
    }

    @Test fun ignoresUnrelatedDurationEvenWhenCabAppearsElsewhere() {
        assertNull(EtaParser.findMinutes("Cab is assigned to this route. Your mandatory training starts in 5 minutes"))
    }

    @Test fun acceptsZeroMinutes() {
        assertEquals(0, EtaParser.findMinutes("ETA: 0 minutes"))
    }

    @Test fun rejectsValuesOutsideSupportedRange() {
        assertNull(EtaParser.findMinutes("ETA: 181 minutes"))
    }

    @Test fun handlesNullAndBlankText() {
        assertNull(EtaParser.findMinutes(null))
        assertNull(EtaParser.findMinutes("   "))
    }
}
