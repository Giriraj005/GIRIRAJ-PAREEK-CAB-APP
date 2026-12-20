package com.giriraj.cabalert

/**
 * Selects only the most urgent newly reached stage. Earlier stages are considered
 * passed when a screen is first observed below them, preventing a burst of alerts.
 */
object AlertStageEvaluator {
    val stagesMinutes = listOf(15, 5, 3, 1)

    fun nextStage(etaMinutes: Int, sentStages: Set<Int>): Int? {
        if (etaMinutes < 0) return null
        val candidate = stagesMinutes.lastOrNull { etaMinutes <= it && it !in sentStages } ?: return null
        return candidate
    }

    fun stagesToMarkSent(stage: Int): Set<Int> {
        val index = stagesMinutes.indexOf(stage)
        if (index < 0) return emptySet()
        return stagesMinutes.take(index + 1).toSet()
    }
}
