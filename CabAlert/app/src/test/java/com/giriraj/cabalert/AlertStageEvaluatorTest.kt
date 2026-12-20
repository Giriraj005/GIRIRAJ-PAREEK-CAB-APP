package com.giriraj.cabalert

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlertStageEvaluatorTest {
    @Test fun sendsFifteenMinuteStageFirst() {
        assertEquals(15, AlertStageEvaluator.nextStage(14, emptySet()))
    }

    @Test fun skipsMissedStagesAndSendsMostUrgentDueStage() {
        assertEquals(5, AlertStageEvaluator.nextStage(4, emptySet()))
        assertEquals(setOf(15, 5), AlertStageEvaluator.stagesToMarkSent(5))
    }

    @Test fun sendsThreeAndOneMinuteFollowUps() {
        assertEquals(3, AlertStageEvaluator.nextStage(2, setOf(15, 5)))
        assertEquals(1, AlertStageEvaluator.nextStage(1, setOf(15, 5, 3)))
    }

    @Test fun doesNotRepeatAlreadySentStage() {
        assertNull(AlertStageEvaluator.nextStage(4, setOf(15, 5)))
        assertNull(AlertStageEvaluator.nextStage(20, emptySet()))
    }
}
