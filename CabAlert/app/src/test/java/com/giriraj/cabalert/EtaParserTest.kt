package com.giriraj.cabalert

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EtaParserTest {
    @Test fun parsesCabArrivingPhrase() {
        assertEquals(5, EtaParser.findMinutes("Your cab is arriving in 5 minutes"))
    }

    @Test fun parsesExplicitEtaLabel() {
        assertEquals(4, EtaParser.findMinutes("ETA: 4 mins"))
    }

    @Test fun parsesAwayPhraseWithTransportContext() {
        assertEquals(5, EtaParser.findMinutes("Vehicle 5 minutes away"))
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

    @Test fun ignoresUnrelatedDurationEvenWhenCabAppearsElsewhere() {\n        assertNull(EtaParser.findMinutes("Cab is assigned to this route. Your mandatory training starts in 5 minutes"))\n    }\n\n    @Test fun acceptsZeroMinutes() {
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
